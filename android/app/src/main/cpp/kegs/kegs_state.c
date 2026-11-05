// See kegs_state.h.
//
// The file (little-endian, as the phone and the PC both are):
//
//   "KEGSSAVE"  u32 format  char kegs_version[8]
//   u32 rom_version  u32 rom_crc  u32 ram_size  u32 sections  u32 body_crc
//   then each section: char tag[4]  u32 version  u32 size  u32 packed_size
//                      and packed_size bytes of zlib holding size bytes.
//
// body_crc is the CRC-32 of everything after the header: zlib checks
// each section's data, this the section headers too (a damaged tag would
// otherwise pass as a newer app's section and be skipped).
//
// A section is a list of fields (KEGS globals), stored one after another
// as they are in memory. Its version changes whenever its fields do; a
// load refuses a section of another version. A section the file doesn't
// have keeps the fresh machine's values (an older save); one this code
// doesn't know is skipped (a newer app's).
//
// Times are saved as they are. KEGS stamps everything with one cycle
// counter (g_cur_dfcyc): the events, the VBL, each disk's last read. All of
// it comes back together, so it stays consistent with no conversion.

#include <errno.h>
#include <stdarg.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include <zlib.h>
#include "defc.h"
#include "sound.h"
#include "scc.h"
#include "kegs_state.h"

#define FORMAT 2
#define MAGIC "KEGSSAVE"
#define ROM_BYTES (256 * 1024)      // g_rom_fc_ff_ptr (engine_c.c), zeroed before a ROM is read
#define SLOW_RAM_BYTES (128 * 1024) // banks E0 and E1
#define MAX_FIELDS 48
#define MAX_SECTIONS 16
// sim65816.c's MAX_EVENTS. KEGS can't queue more, so a save can't hold more.
#define MAX_SAVED_EVENTS 64

extern const char g_kegs_version_str[];
extern int g_rom_version;
extern byte *g_rom_fc_ff_ptr;
extern byte *g_memory_ptr;
extern byte *g_slow_memory_ptr;
extern word32 g_mem_size_total;

// ---- what's saved ----

typedef struct {
    void *addr;
    word32 size;
} Field;

#define FIELD(var) { &(var), (word32)sizeof(var) }

// A section's fields function ends with this: copies its list out, and
// won't compile if the list is longer than MAX_FIELDS.
#define RETURN_FIELDS(out, all) do { \
        _Static_assert(sizeof(all) / sizeof((all)[0]) <= MAX_FIELDS, "raise MAX_FIELDS"); \
        memcpy((out), (all), sizeof(all)); \
        return (int)(sizeof(all) / sizeof((all)[0])); \
    } while (0)

typedef struct {
    char tag[5];
    word32 version;
    int (*fields)(Field *out);   // its fields, where they are now
    void (*before_save)(void);   // puts state that isn't plain globals into fields
    void (*after_load)(void);    // rebuilds what KEGS derives from the fields
} Section;

// cpu: the 65816's registers, and whether it's stopped (WAI, STP) or an
// interrupt is waiting. engine.fplus_ptr isn't saved: run_a2_one_vbl
// picks it each time round its loop from the speed switches.

extern Engine_reg engine;
extern int g_wait_pending;
extern int g_stp_pending;
extern int g_irq_pending;

static int cpu_fields(Field *f) {
    Field all[] = {
        FIELD(engine.dfcyc), FIELD(engine.kpc), FIELD(engine.acc), FIELD(engine.xreg),
        FIELD(engine.yreg), FIELD(engine.stack), FIELD(engine.dbank), FIELD(engine.direct),
        FIELD(engine.psr), FIELD(g_wait_pending), FIELD(g_stp_pending), FIELD(g_irq_pending),
    };
    RETURN_FIELDS(f, all);
}

// time: the cycle counter, the frame counter (ADB key repeat, the clock
// chip and the disks time things in frames), the event queue (VBL, scan
// lines, sound, serial, Mockingboard), and the counters behind the 1 s and
// 1/4 s interrupts. The queue is a linked list: saved as an array.

extern dword64 g_cur_dfcyc;
extern word32 g_vbl_count;
extern dword64 g_last_vbl_dfcyc;
extern dword64 g_dfcyc_scan_int;
extern int g_scan_int_events;
extern int g_25sec_cntr;
extern int g_1sec_cntr;
extern Event g_event_start;
extern Event g_event_free;

typedef struct {
    dword64 dfcyc;
    word32 type;
    word32 unused;              // keeps the file free of padding garbage
} SavedEvent;

static word32 s_num_events;
static SavedEvent s_events[MAX_SAVED_EVENTS];

static int time_fields(Field *f) {
    Field all[] = {
        FIELD(g_cur_dfcyc), FIELD(g_vbl_count), FIELD(g_last_vbl_dfcyc), FIELD(g_dfcyc_scan_int),
        FIELD(g_scan_int_events), FIELD(g_25sec_cntr), FIELD(g_1sec_cntr),
        FIELD(s_num_events), FIELD(s_events),
    };
    RETURN_FIELDS(f, all);
}

static void time_before_save(void) {
    memset(s_events, 0, sizeof s_events);
    s_num_events = 0;
    for (Event *e = g_event_start.next; e && s_num_events < MAX_SAVED_EVENTS; e = e->next) {
        s_events[s_num_events].dfcyc = e->dfcyc;
        s_events[s_num_events].type = (word32)e->type;
        s_num_events++;
    }
}

static void time_after_load(void) {
    // Hand the fresh machine's events back to KEGS's free list, then add
    // the saved ones (each after the clock: KEGS refuses one in the past).
    while (g_event_start.next) {
        Event *e = g_event_start.next;
        g_event_start.next = e->next;
        e->next = g_event_free.next;
        g_event_free.next = e;
    }
    for (word32 i = 0; i < s_num_events && i < MAX_SAVED_EVENTS; i++) {
        add_event_entry(s_events[i].dfcyc, (int)s_events[i].type);
    }
}

// ram: banks 00 up to the RAM size (with the expansion card), and E0/E1.
// The ROM isn't saved: the header names it, and the machine has it.

static int ram_fields(Field *f) {
    f[0] = (Field){ g_memory_ptr, g_mem_size_total };
    f[1] = (Field){ g_slow_memory_ptr, SLOW_RAM_BYTES };
    return 2;
}

// soft: the $C0xx switches and registers, KEGS's own list
// (moremem.c's g_emustate_intlist) and the rest it keeps in moremem.c.
// The memory map (page_info_rd_wr, 1 MB of pointers) is rebuilt from
// them, as reset does.

extern word32 g_c023_val, g_c029_val_some, g_c02b_val, g_c02d_int_crom, g_c033_data,
    g_c034_val, g_c035_shadow_reg, g_c036_val_speed, g_c041_val, g_c046_val,
    g_c05x_annuncs, g_c068_statereg, g_c06c_latched_cyc, g_c06d_val, g_c06f_val,
    g_zipgs_unlock, g_zipgs_reg_c059, g_zipgs_reg_c05a, g_zipgs_reg_c05b, g_zipgs_reg_c05c;
extern int g_em_emubyte_cnt;

static int soft_fields(Field *f) {
    Field all[] = {
        FIELD(g_c023_val), FIELD(g_c029_val_some), FIELD(g_c02b_val), FIELD(g_c02d_int_crom),
        FIELD(g_c033_data), FIELD(g_c034_val), FIELD(g_c035_shadow_reg),
        FIELD(g_c036_val_speed), FIELD(g_c041_val), FIELD(g_c046_val), FIELD(g_c05x_annuncs),
        FIELD(g_c068_statereg), FIELD(g_c06c_latched_cyc), FIELD(g_c06d_val), FIELD(g_c06f_val),
        FIELD(g_zipgs_unlock), FIELD(g_zipgs_reg_c059), FIELD(g_zipgs_reg_c05a),
        FIELD(g_zipgs_reg_c05b), FIELD(g_zipgs_reg_c05c), FIELD(g_em_emubyte_cnt),
    };
    RETURN_FIELDS(f, all);
}

static void soft_after_load(void) {
    setup_pageinfo();
}

// video: the display mode and the flash timer. The rest of video.c is
// what it has drawn and what it remembers drawing; after a load all of
// it is thrown away, as KEGS does starting up and leaving its menu.

extern int g_cur_a2_stat;
extern int g_flash_count;
extern int g_vbl_border_color;
extern word32 g_full_refresh_needed;
extern word32 g_slow_mem_changed[SLOW_MEM_CH_SIZE];
extern word32 g_a2_filt_stat[200];
extern word32 g_saved_line_palettes[2][200][8];
extern word32 g_superhires_scan_save[2][256];
extern byte g_cur_border_colors[270];

static int video_fields(Field *f) {
    Field all[] = { FIELD(g_cur_a2_stat), FIELD(g_flash_count), FIELD(g_vbl_border_color) };
    RETURN_FIELDS(f, all);
}

static void video_after_load(void) {
    change_display_mode(g_cur_dfcyc);           // the frame starts in the saved mode
    memset(g_slow_mem_changed, 0xff, sizeof g_slow_mem_changed);  // as video_init
    memset(g_a2_filt_stat, 0xff, sizeof g_a2_filt_stat);
    memset(g_saved_line_palettes, 0xff, sizeof g_saved_line_palettes);
    memset(g_superhires_scan_save, 0xff, sizeof g_superhires_scan_save);
    memset(g_cur_border_colors, 0xff, sizeof g_cur_border_colors);
    video_force_reparse();                      // as cfg_set_config_panel
    g_full_refresh_needed = (word32)-1;
}

// adb: the ADB microcontroller (keyboard and mouse): its modes, RAM, a
// command half sent, the data waiting, keys typed and not yet read, and
// the mouse (position, button, the moves queued). Not saved: which keys
// are held now (g_key_down, g_virtual_key_up, g_c025_val's modifiers),
// the paste buffer, and the host pointer: those are the phone's, and a
// key saved held would stay down after the load.

extern word32 g_adb_repeat_delay, g_adb_repeat_rate, g_adb_repeat_info, g_adb_char_set,
    g_adb_layout_lang, g_adb_interrupt_byte, g_adb_cmd, g_adb_cmd_data[16], g_adb_data[16],
    g_c027_val, g_adb_mode, g_adb_repeat_vbl;
extern int g_adb_state, g_adb_cmd_len, g_adb_cmd_so_far, g_adb_data_pending;
extern byte adb_memory[256];
extern int g_mouse_a2_x, g_mouse_a2_y, g_mouse_a2_button, g_mouse_fifo_pos, g_mouse_raw_x,
    g_mouse_raw_y, g_adb_mouse_valid_data, g_adb_mouse_coord;
extern int g_kbd_read_no_update, g_kbd_chars_buffered, g_kbd_buf[8];
extern int g_kbd_dev_addr, g_mouse_dev_addr, g_kbd_ctl_addr, g_mouse_ctl_addr;
extern int g_kbd_reg0_pos, g_kbd_reg0_data[16], g_kbd_reg3_16bit;

// adb.c's Mouse_fifo, ADB_MOUSE_FIFO of them (KEGS 1.38 is vendored).
typedef struct { dword64 dfcyc; int x, y, buttons; } AdbMouseFifo;
extern AdbMouseFifo g_mouse_fifo[8];

static int adb_fields(Field *f) {
    Field all[] = {
        FIELD(g_adb_repeat_delay), FIELD(g_adb_repeat_rate), FIELD(g_adb_repeat_info),
        FIELD(g_adb_char_set), FIELD(g_adb_layout_lang), FIELD(g_adb_interrupt_byte),
        FIELD(g_adb_state), FIELD(g_adb_cmd), FIELD(g_adb_cmd_len), FIELD(g_adb_cmd_so_far),
        FIELD(g_adb_cmd_data), FIELD(g_adb_data), FIELD(g_adb_data_pending), FIELD(g_c027_val),
        FIELD(adb_memory), FIELD(g_adb_mode), FIELD(g_mouse_a2_x), FIELD(g_mouse_a2_y),
        FIELD(g_mouse_a2_button), FIELD(g_mouse_fifo_pos), FIELD(g_mouse_fifo),
        FIELD(g_mouse_raw_x), FIELD(g_mouse_raw_y), FIELD(g_adb_mouse_valid_data),
        FIELD(g_adb_mouse_coord), FIELD(g_kbd_read_no_update), FIELD(g_kbd_chars_buffered),
        FIELD(g_kbd_buf), FIELD(g_adb_repeat_vbl), FIELD(g_kbd_dev_addr),
        FIELD(g_mouse_dev_addr), FIELD(g_kbd_ctl_addr), FIELD(g_mouse_ctl_addr),
        FIELD(g_kbd_reg0_pos), FIELD(g_kbd_reg0_data), FIELD(g_kbd_reg3_16bit),
    };
    RETURN_FIELDS(f, all);
}

// clk: the clock chip, part way through a read or write ($C033/$C034 are
// in soft). Not the time: after a load the IIgs reads the time now, as a
// real one would after being off. Battery RAM isn't saved either: it's
// the machine's settings (startup slot, slot 4, ...), which the app keeps.

extern int g_clk_mode, g_clk_read, g_clk_reg1;

static int clk_fields(Field *f) {
    Field all[] = { FIELD(g_clk_mode), FIELD(g_clk_read), FIELD(g_clk_reg1) };
    RETURN_FIELDS(f, all);
}

// iwm: the disk controller (its switches, the motor and its timer, a write
// under way) and each 3.5" and 5.25" drive's head: the track it's on,
// where on the track, the stepper phases, when it last read. Not the
// disks: the app flushes them and keeps copies, and the load starts a
// machine with those copies in the same drives, so KEGS has made the same
// tracks from them. The slot 7 drives have no head to put back.

extern Iwm g_iwm;
extern int g_iwm_motor_on, g_fast_disk_emul, g_slow_525_emul_wr, g_cnt_enable2_handshake,
    g_config_iwm_vbl_count;
extern dword64 g_dfcyc_end_emul_wr, g_iwm_last_phase_dfcyc;
extern word32 g_iwm_dynapro_last_vbl_count;

#define NUM_HEADS 4             // drive525[0..1], drive35[0..1]
#define NO_TRACK 0xffffffffu

typedef struct {
    dword64 dfcyc_last_read;
    dword64 dfcyc_last_phases;
    word32 cur_frac_track;
    word32 cur_fbit_pos;
    word32 qtr_track;           // cur_trk_ptr as an index in trks, or NO_TRACK
    word32 track_bits;          // that track's length, to check it's the same disk
    word32 num_tracks;
    int32_t last_phases;
} SavedHead;

static SavedHead s_heads[NUM_HEADS];

static Disk *head_disk(int i) {
    return (i < 2) ? &g_iwm.drive525[i] : &g_iwm.drive35[i - 2];
}

static int iwm_fields(Field *f) {
    Field all[] = {
        FIELD(g_iwm.dfcyc_last_fastemul_read), FIELD(g_iwm.state),
        FIELD(g_iwm.motor_off_vbl_count), FIELD(g_iwm.forced_sync_bit),
        FIELD(g_iwm.last_rd_bit), FIELD(g_iwm.write_val), FIELD(g_iwm.wr_last_bit),
        FIELD(g_iwm.wr_qtr_track), FIELD(g_iwm.wr_num_bits), FIELD(g_iwm.wr_prior_num_bits),
        FIELD(g_iwm.wr_delta), FIELD(g_iwm.num_active_writes), FIELD(g_iwm_motor_on),
        FIELD(g_fast_disk_emul), FIELD(g_slow_525_emul_wr), FIELD(g_dfcyc_end_emul_wr),
        FIELD(g_cnt_enable2_handshake), FIELD(g_config_iwm_vbl_count),
        FIELD(g_iwm_last_phase_dfcyc), FIELD(g_iwm_dynapro_last_vbl_count), FIELD(s_heads),
    };
    RETURN_FIELDS(f, all);
}

static void iwm_before_save(void) {
    memset(s_heads, 0, sizeof s_heads);
    for (int i = 0; i < NUM_HEADS; i++) {
        const Disk *d = head_disk(i);
        SavedHead *h = &s_heads[i];
        h->dfcyc_last_read = d->dfcyc_last_read;
        h->dfcyc_last_phases = d->dfcyc_last_phases;
        h->cur_frac_track = d->cur_frac_track;
        h->cur_fbit_pos = d->cur_fbit_pos;
        h->qtr_track = d->cur_trk_ptr ? (word32)(d->cur_trk_ptr - d->trks) : NO_TRACK;
        h->track_bits = d->cur_track_bits;
        h->num_tracks = (word32)d->num_tracks;
        h->last_phases = d->last_phases;
    }
}

static void iwm_after_load(void) {
    for (int i = 0; i < NUM_HEADS; i++) {
        Disk *d = head_disk(i);
        const SavedHead *h = &s_heads[i];
        // Another disk (or none) than at the save: its head stays where
        // the fresh machine has it; the program sees a disk swapped.
        if ((word32)d->num_tracks != h->num_tracks) continue;
        if (h->qtr_track != NO_TRACK) {
            if (h->qtr_track >= 160 || d->trks[h->qtr_track].track_bits != h->track_bits) continue;
            iwm_move_to_qtr_track(d, h->qtr_track);
        }
        d->dfcyc_last_read = h->dfcyc_last_read;
        d->dfcyc_last_phases = h->dfcyc_last_phases;
        d->cur_frac_track = h->cur_frac_track;
        d->cur_fbit_pos = h->cur_fbit_pos;
        d->last_phases = h->last_phases;
    }
}

// sound: the Ensoniq (its registers, oscillators and 64 KB of RAM), the
// Mockingboard (both 6522s and AY-8913s, and its timer), the speaker, and
// where the sound has got to (g_last_sound_play_dsamp, a sample count from
// g_cur_dfcyc, saved with it). Also the samples KEGS has made and holds
// until it has 1/60 s to hand over (g_queued_samps, or a count of silent
// ones): without them a load drops a few ms. Not saved: the output rate
// and the volume tables, the phone's.

extern byte doc_ram[0x10000 + 16];
extern word32 g_doc_sound_ctl, g_doc_saved_val, doc_reg_e0, g_c03ef_doc_ptr, g_last_mock_vbl_count;
extern int g_doc_num_osc_en, g_doc_vol, g_doc_saved_ctl, g_num_osc_interrupting;
extern double g_drecip_osc_en_plus_2, g_last_sound_play_dsamp, g_doc_dsamps_extra;
extern Doc_reg g_doc_regs[32];
extern Mockingboard g_mockingboard;
extern dword64 g_mockingboard_last_int_dusec, g_mockingboard_event_int_dusec,
    g_c030_dsamp_last_toggle;
extern int g_c030_state, g_c030_val, g_engine_doc_int;
extern int g_queued_samps, g_queued_nonsamps, g_sound_shm_pos;
extern word32 *g_sound_shm_addr;

#define MAX_HELD_SAMPLES 4096   // KEGS hands over at 1/60 s: 800 at 48 kHz

static int32_t s_held_count, s_held_silent;
static word32 s_held[MAX_HELD_SAMPLES];

static int sound_fields(Field *f) {
    Field all[] = {
        FIELD(doc_ram), FIELD(g_doc_sound_ctl), FIELD(g_doc_saved_val), FIELD(doc_reg_e0),
        FIELD(g_c03ef_doc_ptr), FIELD(g_doc_num_osc_en), FIELD(g_drecip_osc_en_plus_2),
        FIELD(g_doc_vol), FIELD(g_doc_saved_ctl), FIELD(g_num_osc_interrupting),
        FIELD(g_doc_regs), FIELD(g_engine_doc_int), FIELD(g_mockingboard),
        FIELD(g_mockingboard_last_int_dusec), FIELD(g_mockingboard_event_int_dusec),
        FIELD(g_last_mock_vbl_count), FIELD(g_c030_state), FIELD(g_c030_val),
        FIELD(g_c030_dsamp_last_toggle), FIELD(g_last_sound_play_dsamp),
        FIELD(g_doc_dsamps_extra), FIELD(s_held_count), FIELD(s_held_silent), FIELD(s_held),
    };
    RETURN_FIELDS(f, all);
}

// The held samples end at g_sound_shm_pos in KEGS's ring.
static void sound_before_save(void) {
    memset(s_held, 0, sizeof s_held);
    s_held_count = 0;
    s_held_silent = g_queued_nonsamps;
    if (!g_sound_shm_addr) return;
    int n = g_queued_samps < MAX_HELD_SAMPLES ? g_queued_samps : MAX_HELD_SAMPLES;
    int pos = g_sound_shm_pos - n;
    if (pos < 0) pos += SOUND_SHM_SAMP_SIZE;
    for (int i = 0; i < n; i++) s_held[i] = g_sound_shm_addr[(pos + i) % SOUND_SHM_SAMP_SIZE];
    s_held_count = n;
}

// The fresh machine's own held samples are dropped (the driver hasn't
// taken them: it reads from where they start), and the saved ones put
// there in their place.
static void sound_after_load(void) {
    g_queued_nonsamps = s_held_silent;
    if (!g_sound_shm_addr) {
        g_queued_samps = 0;
        return;
    }
    int n = s_held_count < 0 ? 0 : s_held_count > MAX_HELD_SAMPLES ? MAX_HELD_SAMPLES : s_held_count;
    int pos = g_sound_shm_pos - g_queued_samps;
    if (pos < 0) pos += SOUND_SHM_SAMP_SIZE;
    for (int i = 0; i < n; i++) g_sound_shm_addr[(pos + i) % SOUND_SHM_SAMP_SIZE] = s_held[i];
    g_sound_shm_pos = (pos + n) % SOUND_SHM_SAMP_SIZE;
    g_queued_samps = n;
}

// more: the serial chip (SCC), the slot 4 RAM card (KEGS's Slinky, 1 MB),
// and the paddles' timers. The SCC: each port's registers, the bytes in
// and out and its timing; not its connection (sockets, the modem's
// state): a phone has no serial port, and a socket can't be saved. The
// paddles' positions are the phone's (touch, a controller), as the keys.

extern Scc g_scc[2];
extern word32 g_slinky_addr;
extern byte g_slinky_ram[0x100000];
extern dword64 g_paddle_trig_dfcyc, g_paddle_dfcyc[4];

typedef struct {
    byte dcd, reg_ptr, br_is_zero, tx_buf_empty;
    word32 mode;
    byte reg[16];
    int32_t rx_queue_depth;
    byte rx_queue[4];
    int32_t in_rdptr, in_wrptr;
    byte in_buf[SCC_INBUF_SIZE];
    int32_t out_rdptr, out_wrptr;
    byte out_buf[SCC_OUTBUF_SIZE];
    int32_t wantint_rx, wantint_tx, wantint_zerocnt;
    double br_dcycs, tx_dcycs, rx_dcycs;
    int32_t br_event_pending, rx_event_pending, tx_event_pending;
    int32_t char_size, baud_rate;
    dword64 out_char_dfcyc;
} SavedScc;

static SavedScc s_scc[2];

// The fields both have, between [from] and [to] (SCC_COPY(to, from)).
#define SCC_COPY(to, from) do { \
        memcpy((to).reg, (from).reg, sizeof (to).reg); \
        memcpy((to).rx_queue, (from).rx_queue, sizeof (to).rx_queue); \
        memcpy((to).in_buf, (from).in_buf, sizeof (to).in_buf); \
        memcpy((to).out_buf, (from).out_buf, sizeof (to).out_buf); \
        (to).dcd = (from).dcd; (to).reg_ptr = (from).reg_ptr; \
        (to).br_is_zero = (from).br_is_zero; (to).tx_buf_empty = (from).tx_buf_empty; \
        (to).mode = (from).mode; (to).rx_queue_depth = (from).rx_queue_depth; \
        (to).in_rdptr = (from).in_rdptr; (to).in_wrptr = (from).in_wrptr; \
        (to).out_rdptr = (from).out_rdptr; (to).out_wrptr = (from).out_wrptr; \
        (to).wantint_rx = (from).wantint_rx; (to).wantint_tx = (from).wantint_tx; \
        (to).wantint_zerocnt = (from).wantint_zerocnt; (to).br_dcycs = (from).br_dcycs; \
        (to).tx_dcycs = (from).tx_dcycs; (to).rx_dcycs = (from).rx_dcycs; \
        (to).br_event_pending = (from).br_event_pending; \
        (to).rx_event_pending = (from).rx_event_pending; \
        (to).tx_event_pending = (from).tx_event_pending; \
        (to).char_size = (from).char_size; (to).baud_rate = (from).baud_rate; \
        (to).out_char_dfcyc = (from).out_char_dfcyc; \
    } while (0)

static int more_fields(Field *f) {
    Field all[] = {
        FIELD(s_scc), FIELD(g_slinky_addr), FIELD(g_slinky_ram), FIELD(g_paddle_trig_dfcyc),
        FIELD(g_paddle_dfcyc),
    };
    RETURN_FIELDS(f, all);
}

static void more_before_save(void) {
    memset(s_scc, 0, sizeof s_scc);
    for (int i = 0; i < 2; i++) SCC_COPY(s_scc[i], g_scc[i]);
}

static void more_after_load(void) {
    for (int i = 0; i < 2; i++) {
        SCC_COPY(g_scc[i], s_scc[i]);
        // KEGS's ring indexes: keep them in its buffers whatever the file says.
        g_scc[i].in_rdptr &= SCC_INBUF_SIZE - 1;
        g_scc[i].in_wrptr &= SCC_INBUF_SIZE - 1;
        g_scc[i].out_rdptr &= SCC_OUTBUF_SIZE - 1;
        g_scc[i].out_wrptr &= SCC_OUTBUF_SIZE - 1;
        if (g_scc[i].rx_queue_depth < 0 || g_scc[i].rx_queue_depth > 4) g_scc[i].rx_queue_depth = 0;
    }
}

// In the order a load applies them: the clock before what's timed by it,
// the RAM and switches before the memory map and the picture built from
// them.
static const Section s_sections[] = {
    { "cpu ", 1, cpu_fields, NULL, NULL },
    { "time", 1, time_fields, time_before_save, time_after_load },
    { "ram ", 1, ram_fields, NULL, NULL },
    { "soft", 1, soft_fields, NULL, soft_after_load },
    { "vid ", 1, video_fields, NULL, video_after_load },
    { "adb ", 1, adb_fields, NULL, NULL },
    { "clk ", 1, clk_fields, NULL, NULL },
    { "iwm ", 1, iwm_fields, iwm_before_save, iwm_after_load },
    { "snd ", 1, sound_fields, sound_before_save, sound_after_load },
    { "more", 1, more_fields, more_before_save, more_after_load },
};
#define NUM_SECTIONS ((int)(sizeof s_sections / sizeof s_sections[0]))

// ---- errors ----

static char s_error[256];

static int fail(const char *fmt, ...) {
    va_list ap;
    va_start(ap, fmt);
    vsnprintf(s_error, sizeof s_error, fmt, ap);
    va_end(ap);
    return -1;
}

const char *kegs_state_error(void) {
    return s_error;
}

// ---- the file ----

typedef struct {
    char magic[8];
    word32 format;
    char kegs_version[8];
    word32 rom_version;
    word32 rom_crc;
    word32 ram_size;
    word32 sections;
    word32 body_crc;
} Header;

typedef struct {
    char tag[4];
    word32 version;
    word32 size;
    word32 packed_size;
} SectionHeader;

static Header header_now(void) {
    Header h;
    memset(&h, 0, sizeof h);
    memcpy(h.magic, MAGIC, sizeof h.magic);
    h.format = FORMAT;
    strncpy(h.kegs_version, g_kegs_version_str, sizeof h.kegs_version - 1);
    h.rom_version = (word32)g_rom_version;
    h.rom_crc = (word32)crc32(0, g_rom_fc_ff_ptr, ROM_BYTES);
    h.ram_size = g_mem_size_total;
    h.sections = NUM_SECTIONS;
    return h;
}

static word32 fields_size(const Field *f, int n) {
    word32 size = 0;
    for (int i = 0; i < n; i++) size += f[i].size;
    return size;
}

typedef struct {
    byte *data;
    size_t len;
    size_t cap;
} Buf;

static int buf_reserve(Buf *b, size_t more) {
    if (b->len + more <= b->cap) return 0;
    size_t cap = b->cap ? b->cap : 64 * 1024;
    while (cap < b->len + more) cap *= 2;
    byte *data = realloc(b->data, cap);
    if (!data) return fail("Not enough memory to save the IIgs.");
    b->data = data;
    b->cap = cap;
    return 0;
}

static int buf_put(Buf *b, const void *p, size_t n) {
    if (buf_reserve(b, n)) return -1;
    memcpy(b->data + b->len, p, n);
    b->len += n;
    return 0;
}

// Deflates [s]'s fields straight from where they are onto [out], after
// its SectionHeader.
static int put_section(Buf *out, const Section *s) {
    Field f[MAX_FIELDS];
    int n = s->fields(f);
    SectionHeader sh;
    memcpy(sh.tag, s->tag, sizeof sh.tag);
    sh.version = s->version;
    sh.size = fields_size(f, n);

    z_stream z;
    memset(&z, 0, sizeof z);
    if (deflateInit(&z, Z_BEST_SPEED) != Z_OK) return fail("Could not save the IIgs (zlib).");
    size_t bound = deflateBound(&z, sh.size);
    if (buf_reserve(out, sizeof sh + bound)) {
        deflateEnd(&z);
        return -1;
    }
    z.next_out = out->data + out->len + sizeof sh;
    z.avail_out = (uInt)bound;
    int ret = Z_OK;
    for (int i = 0; i < n && ret == Z_OK; i++) {
        z.next_in = f[i].addr;
        z.avail_in = f[i].size;
        ret = deflate(&z, (i == n - 1) ? Z_FINISH : Z_NO_FLUSH);
    }
    if (n == 0) ret = deflate(&z, Z_FINISH);
    sh.packed_size = (word32)z.total_out;
    deflateEnd(&z);
    if (ret != Z_STREAM_END) return fail("Could not save the IIgs (zlib %d).", ret);
    memcpy(out->data + out->len, &sh, sizeof sh);
    out->len += sizeof sh + sh.packed_size;
    return 0;
}

static int write_file(const char *path, const Buf *b) {
    char tmp[1024];
    if (snprintf(tmp, sizeof tmp, "%s.tmp", path) >= (int)sizeof tmp) {
        return fail("The save state's path is too long.");
    }
    FILE *f = fopen(tmp, "wb");
    if (!f) return fail("Could not write the save state: %s.", strerror(errno));
    int ok = fwrite(b->data, 1, b->len, f) == b->len && fflush(f) == 0 && fsync(fileno(f)) == 0;
    int err = errno;
    if (fclose(f) != 0 && ok) {
        ok = 0;
        err = errno;
    }
    if (ok && rename(tmp, path) != 0) {
        ok = 0;
        err = errno;
    }
    if (!ok) {
        unlink(tmp);
        return fail("Could not write the save state: %s.", strerror(err));
    }
    return 0;
}

int kegs_state_save(const char *path) {
    s_error[0] = 0;
    Buf out = { 0 };
    Header h = header_now();
    int ret = buf_put(&out, &h, sizeof h);
    for (int i = 0; i < NUM_SECTIONS && ret == 0; i++) {
        if (s_sections[i].before_save) s_sections[i].before_save();
        ret = put_section(&out, &s_sections[i]);
    }
    if (ret == 0) {
        Header *done = (Header *)out.data;
        done->body_crc = (word32)crc32(0, out.data + sizeof h, (uInt)(out.len - sizeof h));
        ret = write_file(path, &out);
    }
    free(out.data);
    return ret;
}

// A section from the file, unpacked and checked, not yet applied.
typedef struct {
    const Section *section;
    byte *data;
} Unpacked;

static const Section *section_for(const char tag[4]) {
    for (int i = 0; i < NUM_SECTIONS; i++) {
        if (!memcmp(s_sections[i].tag, tag, 4)) return &s_sections[i];
    }
    return NULL;
}

static int read_file(const char *path, byte **data, size_t *len) {
    FILE *f = fopen(path, "rb");
    if (!f) return fail("Could not open the save state: %s.", strerror(errno));
    long size = (fseek(f, 0, SEEK_END) == 0) ? ftell(f) : -1;
    byte *p = (size > 0) ? malloc((size_t)size) : NULL;
    int ok = p && fseek(f, 0, SEEK_SET) == 0 && fread(p, 1, (size_t)size, f) == (size_t)size;
    fclose(f);
    if (!ok) {
        free(p);
        return fail("Could not read the save state.");
    }
    *data = p;
    *len = (size_t)size;
    return 0;
}

static int check_header(const Header *h) {
    Header now = header_now();
    if (memcmp(h->magic, MAGIC, sizeof h->magic)) return fail("This isn't an Apple IIgs save state.");
    if (h->format != FORMAT || memcmp(h->kegs_version, now.kegs_version, sizeof now.kegs_version)) {
        return fail("This save state is from another version of the app.");
    }
    if (h->rom_version != now.rom_version) {
        return fail("This save state is from a IIgs with ROM %02d; this one has ROM %02d.",
                    h->rom_version, now.rom_version);
    }
    if (h->rom_crc != now.rom_crc) return fail("This save state is from a IIgs with another ROM.");
    if (h->ram_size != now.ram_size) {
        return fail("This save state is from a IIgs with %u KB of RAM; this one has %u KB.",
                    h->ram_size / 1024, now.ram_size / 1024);
    }
    if (h->sections > MAX_SECTIONS) return fail("The save state is damaged.");
    return 0;
}

// Unpacks the section at [p] (of [left] bytes) if it's one this code
// knows: *used is how far it reaches.
static int unpack_section(const byte *p, size_t left, Unpacked *u, size_t *used) {
    SectionHeader sh;
    if (left < sizeof sh) return fail("The save state is damaged.");
    memcpy(&sh, p, sizeof sh);
    if (sh.packed_size > left - sizeof sh) return fail("The save state is damaged.");
    *used = sizeof sh + sh.packed_size;
    u->section = section_for(sh.tag);
    u->data = NULL;
    if (!u->section) return 0;                  // a newer app's: not ours to load
    if (sh.version != u->section->version) {
        return fail("This save state is from another version of the app.");
    }
    Field f[MAX_FIELDS];
    if (sh.size != fields_size(f, u->section->fields(f))) return fail("The save state is damaged.");
    u->data = malloc(sh.size ? sh.size : 1);
    if (!u->data) return fail("Not enough memory to load the save state.");
    uLongf size = sh.size;
    // zlib checks its own checksum: a damaged section doesn't unpack.
    if (uncompress(u->data, &size, p + sizeof sh, sh.packed_size) != Z_OK || size != sh.size) {
        free(u->data);
        u->data = NULL;
        return fail("The save state is damaged.");
    }
    return 0;
}

static void apply(const Unpacked *u) {
    Field f[MAX_FIELDS];
    int n = u->section->fields(f);
    const byte *p = u->data;
    for (int i = 0; i < n; i++) {
        memcpy(f[i].addr, p, f[i].size);
        p += f[i].size;
    }
}

int kegs_state_load(const char *path) {
    s_error[0] = 0;
    byte *file;
    size_t len;
    if (read_file(path, &file, &len)) return -1;

    Header h;
    Unpacked found[MAX_SECTIONS];
    int count = 0;
    int ret = (len < sizeof h) ? fail("The save state is damaged.") : 0;
    if (ret == 0) {
        memcpy(&h, file, sizeof h);
        ret = check_header(&h);
    }
    if (ret == 0 && h.body_crc != (word32)crc32(0, file + sizeof h, (uInt)(len - sizeof h))) {
        ret = fail("The save state is damaged.");
    }
    size_t at = sizeof h;
    for (word32 i = 0; ret == 0 && i < h.sections; i++) {
        size_t used;
        ret = unpack_section(file + at, len - at, &found[count], &used);
        at += used;
        if (ret == 0 && found[count].section) count++;
    }
    if (ret == 0 && at != len) ret = fail("The save state is damaged.");
    free(file);

    // All of it is good: now the machine changes, in s_sections' order.
    if (ret == 0) {
        for (int s = 0; s < NUM_SECTIONS; s++) {
            for (int i = 0; i < count; i++) {
                if (found[i].section == &s_sections[s]) apply(&found[i]);
            }
        }
        for (int s = 0; s < NUM_SECTIONS; s++) {
            for (int i = 0; i < count; i++) {
                if (found[i].section == &s_sections[s] && s_sections[s].after_load) {
                    s_sections[s].after_load();
                }
            }
        }
    }
    for (int i = 0; i < count; i++) free(found[i].data);
    return ret;
}
