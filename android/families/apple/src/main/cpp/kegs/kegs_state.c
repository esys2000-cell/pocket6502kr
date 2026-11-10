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
// A load changes nothing until all of the file is good: it unpacks every
// section and checks its values (the counts and indexes KEGS uses as they
// are), then puts all the fields back, then lets each section rebuild what
// KEGS derives from them.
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
#include "kegs_globals.h"
#include "kegs_machine.h"
#include "kegs_state.h"

#define FORMAT 2
#define MAGIC "KEGSSAVE"
#define ROM_BYTES (256 * 1024)      // g_rom_fc_ff_ptr (engine_c.c), zeroed before a ROM is read
#define SLOW_RAM_BYTES (128 * 1024) // banks E0 and E1
#define MAX_FIELDS 64
#define MAX_SECTIONS 16

// ---- errors ----

static char s_error[256];

static int fail(const char *fmt, ...) {
    va_list ap;
    va_start(ap, fmt);
    vsnprintf(s_error, sizeof s_error, fmt, ap);
    va_end(ap);
    return -1;
}

static int damaged(void) {
    return fail("The save state is damaged.");
}

const char *kegs_state_error(void) {
    return s_error;
}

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

typedef struct Saved Saved;

typedef struct Section {
    char tag[5];
    word32 version;
    int (*fields)(Field *out);      // its fields, where they are now
    void (*before_save)(void);      // puts state that isn't plain globals into fields
    int (*check)(const Saved *s);   // refuses values KEGS would go wrong with (fail())
    void (*after_load)(void);       // rebuilds what KEGS derives from the fields
} Section;

// A section's values from a file: unpacked, not yet applied.
struct Saved {
    const Section *section;
    Field fields[MAX_FIELDS];
    int num_fields;
    byte *data;                     // the fields' values, one after another
};

// The file's value for [var] (4 bytes, in one of [s]'s fields), for a check.
// Won't compile for [var] of another size.
#define SAVED_INT(s, var) \
    ((void)sizeof(char[sizeof(var) == 4 ? 1 : -1]), saved_int((s), &(var)))

static int32_t saved_int(const Saved *s, const void *var) {
    const byte *at = s->data;
    for (int i = 0; i < s->num_fields; i++) {
        const byte *start = s->fields[i].addr;
        if ((const byte *)var >= start && (const byte *)var + 4 <= start + s->fields[i].size) {
            int32_t v;
            memcpy(&v, at + ((const byte *)var - start), sizeof v);
            return v;
        }
        at += s->fields[i].size;
    }
    abort();                        // not a field of the section: a bug here
}

// cpu: the 65816's registers, and whether it's stopped (WAI, STP) or an
// interrupt is waiting. engine.fplus_ptr isn't saved: run_a2_one_vbl
// picks it each time round its loop from the speed switches.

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

typedef struct {
    dword64 dfcyc;
    word32 type;
    word32 unused;              // keeps the file free of padding garbage
} SavedEvent;

static word32 s_num_events;
static SavedEvent s_events[KEGS_MAX_EVENTS];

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
    for (Event *e = g_event_start.next; e && s_num_events < KEGS_MAX_EVENTS; e = e->next) {
        s_events[s_num_events].dfcyc = e->dfcyc;
        s_events[s_num_events].type = (word32)e->type;
        s_num_events++;
    }
}

static int time_check(const Saved *s) {
    return (word32)SAVED_INT(s, s_num_events) > KEGS_MAX_EVENTS ? damaged() : 0;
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
    for (word32 i = 0; i < s_num_events; i++) {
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
// them, as reset does. $C02D says whether slot 4 is the Mockingboard; the
// battery RAM's Slot 4 setting is made to agree with it after a load
// (kegs_machine_mockingboard_from_slots), as the clk section explains.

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
    kegs_machine_mockingboard_from_slots();
}

// video: the display mode and the flash timer. The rest of video.c is
// what it has drawn and what it remembers drawing; after a load all of
// it is thrown away, as KEGS does starting up and leaving its menu.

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
// Except Slot 4: the saved machine has (or hasn't) a Mockingboard in its
// $C02D, so the setting follows that after a load (soft_after_load);
// otherwise SYS > AUDIO and the next power-on would disagree with the game.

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

// KEGS keeps up to one write per quarter track either side (wr_*[5]); a
// head is on one of its drive's tracks (a 5.25" or 3.5" drive has
// MAX_TRACKS of them, with a disk in or not).
static int iwm_check(const Saved *s) {
    word32 writes = (word32)SAVED_INT(s, g_iwm.num_active_writes);
    if (writes > sizeof g_iwm.wr_qtr_track / sizeof g_iwm.wr_qtr_track[0]) return damaged();
    for (int i = 0; i < NUM_HEADS; i++) {
        word32 track = (word32)SAVED_INT(s, s_heads[i].qtr_track);
        if (track != NO_TRACK && track >= MAX_TRACKS) return damaged();
    }
    return 0;
}

static void iwm_after_load(void) {
    for (int i = 0; i < NUM_HEADS; i++) {
        Disk *d = head_disk(i);
        const SavedHead *h = &s_heads[i];
        // Another disk (or none) than at the save: its head stays where
        // the fresh machine has it; the program sees a disk swapped.
        if ((word32)d->num_tracks != h->num_tracks) continue;
        if (h->qtr_track != NO_TRACK) {
            if (d->trks[h->qtr_track].track_bits != h->track_bits) continue;
            iwm_move_to_qtr_track(d, h->qtr_track);
        }
        d->dfcyc_last_read = h->dfcyc_last_read;
        d->dfcyc_last_phases = h->dfcyc_last_phases;
        d->cur_frac_track = h->cur_frac_track;
        d->cur_fbit_pos = h->cur_fbit_pos;
        d->last_phases = h->last_phases;
    }
}

// snd: the Ensoniq (its registers, oscillators and 64 KB of RAM), the
// Mockingboard (both 6522s and AY-8913s, and its timer), the speaker, and
// where the sound has got to (g_last_sound_play_dsamp, a sample count from
// g_cur_dfcyc, saved with it). Also the samples KEGS has made and not yet
// handed to the sound driver (it hands them over 1/60 s at a time):
// without them a load drops a few ms. Not saved: the output rate and the
// volume tables, the phone's.
//
// KEGS's driver protocol (sound.c sound_play): KEGS writes samples into
// the ring g_sound_shm_addr at g_sound_shm_pos and tells the driver
// (snddrv_send_sound) "the next n are sound" or "the next n are silence",
// in order. What it hasn't told yet is g_queued_samps of sound or
// g_queued_nonsamps of silence (never both: one is sent before the other
// starts), just before g_sound_shm_pos.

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

// Where in the ring the driver has been told up to: the samples KEGS
// holds start there.
static int sound_told_pos(void) {
    int pos = (g_sound_shm_pos - g_queued_samps - g_queued_nonsamps) % SOUND_SHM_SAMP_SIZE;
    return pos < 0 ? pos + SOUND_SHM_SAMP_SIZE : pos;
}

static void sound_before_save(void) {
    memset(s_held, 0, sizeof s_held);
    s_held_silent = g_queued_nonsamps;
    s_held_count = g_sound_shm_addr ? g_queued_samps : 0;
    if (s_held_count > MAX_HELD_SAMPLES) s_held_count = MAX_HELD_SAMPLES;   // KEGS holds 1/60 s
    int pos = sound_told_pos();
    for (int i = 0; i < s_held_count; i++) {
        s_held[i] = g_sound_shm_addr[(pos + i) % SOUND_SHM_SAMP_SIZE];
    }
}

static int sound_check(const Saved *s) {
    int32_t count = SAVED_INT(s, s_held_count), silent = SAVED_INT(s, s_held_silent);
    if (count < 0 || count > MAX_HELD_SAMPLES || silent < 0 || silent >= SOUND_SHM_SAMP_SIZE ||
        (count && silent)) {
        return damaged();
    }
    return 0;
}

// The fresh machine's held samples go (the driver hasn't been told of
// them); the saved ones take their place, from where the driver has been
// told up to.
static void sound_after_load(void) {
    int pos = sound_told_pos();
    if (!g_sound_shm_addr) s_held_count = 0;
    for (int i = 0; i < s_held_count; i++) {
        g_sound_shm_addr[(pos + i) % SOUND_SHM_SAMP_SIZE] = s_held[i];
    }
    g_sound_shm_pos = (pos + s_held_count + s_held_silent) % SOUND_SHM_SAMP_SIZE;
    g_queued_samps = s_held_count;
    g_queued_nonsamps = s_held_silent;
}

// scc: the serial chip, each port's registers, the bytes in and out and
// its timing. Not its connection (the first members of Scc: sockets, the
// modem's state): a phone has no serial port, and a socket can't be saved.

#define SCC_PORT(i) \
    FIELD(g_scc[i].dcd), FIELD(g_scc[i].reg_ptr), FIELD(g_scc[i].br_is_zero), \
    FIELD(g_scc[i].tx_buf_empty), FIELD(g_scc[i].mode), FIELD(g_scc[i].reg), \
    FIELD(g_scc[i].rx_queue_depth), FIELD(g_scc[i].rx_queue), FIELD(g_scc[i].in_rdptr), \
    FIELD(g_scc[i].in_wrptr), FIELD(g_scc[i].in_buf), FIELD(g_scc[i].out_rdptr), \
    FIELD(g_scc[i].out_wrptr), FIELD(g_scc[i].out_buf), FIELD(g_scc[i].wantint_rx), \
    FIELD(g_scc[i].wantint_tx), FIELD(g_scc[i].wantint_zerocnt), FIELD(g_scc[i].br_dcycs), \
    FIELD(g_scc[i].tx_dcycs), FIELD(g_scc[i].rx_dcycs), FIELD(g_scc[i].br_event_pending), \
    FIELD(g_scc[i].rx_event_pending), FIELD(g_scc[i].tx_event_pending), \
    FIELD(g_scc[i].char_size), FIELD(g_scc[i].baud_rate), FIELD(g_scc[i].out_char_dfcyc)

static int scc_fields(Field *f) {
    Field all[] = { SCC_PORT(0), SCC_PORT(1) };
    RETURN_FIELDS(f, all);
}

// KEGS indexes its buffers with these as they are.
static int scc_check(const Saved *s) {
    for (int i = 0; i < 2; i++) {
        const Scc *p = &g_scc[i];
        if ((word32)SAVED_INT(s, p->in_rdptr) >= SCC_INBUF_SIZE ||
            (word32)SAVED_INT(s, p->in_wrptr) >= SCC_INBUF_SIZE ||
            (word32)SAVED_INT(s, p->out_rdptr) >= SCC_OUTBUF_SIZE ||
            (word32)SAVED_INT(s, p->out_wrptr) >= SCC_OUTBUF_SIZE ||
            (word32)SAVED_INT(s, p->rx_queue_depth) > sizeof p->rx_queue) {
            return damaged();
        }
    }
    return 0;
}

// slnk: the slot 4 RAM card (KEGS's Slinky, 1 MB) and where it's at.

static int slinky_fields(Field *f) {
    Field all[] = { FIELD(g_slinky_addr), FIELD(g_slinky_ram) };
    RETURN_FIELDS(f, all);
}

// padl: the paddles' timers. Not their positions: those are the phone's
// (touch, a controller), as the keys are.

static int paddle_fields(Field *f) {
    Field all[] = { FIELD(g_paddle_trig_dfcyc), FIELD(g_paddle_dfcyc) };
    RETURN_FIELDS(f, all);
}

// In the order a load applies them: the clock before what's timed by it,
// the RAM and switches before the memory map and the picture built from
// them.
static const Section s_sections[] = {
    { "cpu ", 1, cpu_fields, NULL, NULL, NULL },
    { "time", 1, time_fields, time_before_save, time_check, time_after_load },
    { "ram ", 1, ram_fields, NULL, NULL, NULL },
    { "soft", 1, soft_fields, NULL, NULL, soft_after_load },
    { "vid ", 1, video_fields, NULL, NULL, video_after_load },
    { "adb ", 1, adb_fields, NULL, NULL, NULL },
    { "clk ", 1, clk_fields, NULL, NULL, NULL },
    { "iwm ", 1, iwm_fields, iwm_before_save, iwm_check, iwm_after_load },
    { "snd ", 1, sound_fields, sound_before_save, sound_check, sound_after_load },
    { "scc ", 1, scc_fields, NULL, scc_check, NULL },
    { "slnk", 1, slinky_fields, NULL, NULL, NULL },
    { "padl", 1, paddle_fields, NULL, NULL, NULL },
};
#define NUM_SECTIONS ((int)(sizeof s_sections / sizeof s_sections[0]))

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
    if (h->sections > MAX_SECTIONS) return damaged();
    return 0;
}

// Unpacks the section at [p] (of [left] bytes) if it's one this code
// knows (else u->section is NULL): *used is how far it reaches. All three
// outputs are set before anything can fail, so the caller may always read
// them (and free u->data).
static int unpack_section(const byte *p, size_t left, Saved *u, size_t *used) {
    *used = 0;
    u->section = NULL;
    u->data = NULL;
    SectionHeader sh;
    if (left < sizeof sh) return damaged();
    memcpy(&sh, p, sizeof sh);
    if (sh.packed_size > left - sizeof sh) return damaged();
    *used = sizeof sh + sh.packed_size;
    u->section = section_for(sh.tag);
    if (!u->section) return 0;                  // a newer app's: not ours to load
    if (sh.version != u->section->version) {
        return fail("This save state is from another version of the app.");
    }
    u->num_fields = u->section->fields(u->fields);
    if (sh.size != fields_size(u->fields, u->num_fields)) return damaged();
    u->data = malloc(sh.size ? sh.size : 1);
    if (!u->data) return fail("Not enough memory to load the save state.");
    uLongf size = sh.size;
    // zlib checks its own checksum: a damaged section doesn't unpack.
    if (uncompress(u->data, &size, p + sizeof sh, sh.packed_size) != Z_OK || size != sh.size) {
        free(u->data);
        u->data = NULL;
        return damaged();
    }
    return u->section->check ? u->section->check(u) : 0;
}

static void apply(const Saved *u) {
    const byte *p = u->data;
    for (int i = 0; i < u->num_fields; i++) {
        memcpy(u->fields[i].addr, p, u->fields[i].size);
        p += u->fields[i].size;
    }
}

int kegs_state_load(const char *path) {
    s_error[0] = 0;
    byte *file;
    size_t len;
    if (read_file(path, &file, &len)) return -1;

    // Each section this code knows, unpacked and checked, at its index in
    // s_sections; nothing changes until all of the file is good.
    Header h;
    Saved found[NUM_SECTIONS];
    memset(found, 0, sizeof found);
    int ret = (len < sizeof h) ? damaged() : 0;
    if (ret == 0) {
        memcpy(&h, file, sizeof h);
        ret = check_header(&h);
    }
    if (ret == 0 && h.body_crc != (word32)crc32(0, file + sizeof h, (uInt)(len - sizeof h))) {
        ret = damaged();
    }
    size_t at = sizeof h;
    for (word32 i = 0; ret == 0 && i < h.sections; i++) {
        Saved u;
        size_t used;
        ret = unpack_section(file + at, len - at, &u, &used);
        at += used;
        if (ret != 0) {
            free(u.data);
            break;
        }
        if (!u.section) continue;                           // a newer app's section
        Saved *slot = &found[u.section - s_sections];
        if (slot->section) {                                // the same section twice
            free(u.data);
            ret = damaged();
            break;
        }
        *slot = u;
    }
    if (ret == 0 && at != len) ret = damaged();
    free(file);

    if (ret == 0) {
        for (int s = 0; s < NUM_SECTIONS; s++) {
            if (found[s].section) apply(&found[s]);
        }
        for (int s = 0; s < NUM_SECTIONS; s++) {
            if (found[s].section && s_sections[s].after_load) s_sections[s].after_load();
        }
    }
    for (int s = 0; s < NUM_SECTIONS; s++) free(found[s].data);
    return ret;
}
