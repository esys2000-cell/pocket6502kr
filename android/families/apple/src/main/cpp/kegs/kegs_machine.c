// See kegs_machine.h.

#include <pthread.h>
#include <stdatomic.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include "kegs_globals.h"
#include "kegs_machine.h"

// ---- input queue ----
// The UI thread adds key events, the emulator thread takes them at the
// start of each frame. A press ends that frame's batch: the IIgs only sees
// a key if it is down for at least one frame, and a modifier must be down
// before the key it modifies is pressed.

#define QUEUE_SIZE 256
// Kept free for releases. A press (or wait) that would leave fewer free
// slots than this is dropped, so the release of every key already let in
// still fits and no key is left held in the IIgs. The most keys down at
// once: MAX_HELD touch keys (32), Shift, Ctrl, Command, Option, Caps Lock.
#define RELEASE_ROOM 40
#define EV_UP 0x100
#define EV_WAIT 0x200                // do nothing for one frame
static pthread_mutex_t s_lock = PTHREAD_MUTEX_INITIALIZER;
static short s_queue[QUEUE_SIZE];   // a2code | EV_UP, or EV_WAIT
static int s_head, s_tail;

static void push_ev(int ev) {
    pthread_mutex_lock(&s_lock);
    int used = (s_tail - s_head + QUEUE_SIZE) % QUEUE_SIZE;
    int free_slots = QUEUE_SIZE - 1 - used;
    int is_release = (ev & EV_UP) != 0;
    if (free_slots > (is_release ? 0 : RELEASE_ROOM)) {
        s_queue[s_tail] = (short)ev;
        s_tail = (s_tail + 1) % QUEUE_SIZE;
    }
    pthread_mutex_unlock(&s_lock);
}

// A sequence that lets go of everything it presses (a typed character,
// Ctrl-Reset): all of it goes in, or none, leaving RELEASE_ROOM free.
static void push_all(const int *evs, int n) {
    pthread_mutex_lock(&s_lock);
    int used = (s_tail - s_head + QUEUE_SIZE) % QUEUE_SIZE;
    int free_slots = QUEUE_SIZE - 1 - used;
    if (free_slots - n >= RELEASE_ROOM) {
        for (int i = 0; i < n; i++) {
            s_queue[s_tail] = (short)evs[i];
            s_tail = (s_tail + 1) % QUEUE_SIZE;
        }
    }
    pthread_mutex_unlock(&s_lock);
}

static int ev(int a2code, int is_up) {
    return (a2code & 0x7f) | (is_up ? EV_UP : 0);
}

static void push(int a2code, int is_up) {
    push_ev(ev(a2code, is_up));
}

static void apply_input(void) {
    pthread_mutex_lock(&s_lock);
    while (s_head != s_tail) {
        int ev = s_queue[s_head];
        s_head = (s_head + 1) % QUEUE_SIZE;
        if (ev & EV_WAIT) break;
        int is_up = (ev & EV_UP) != 0;
        adb_physical_key_update(&g_mainwin_kimage, ev & 0x7f, 0, is_up);
        if (!is_up) break;
    }
    pthread_mutex_unlock(&s_lock);
}

void kegs_machine_key(int a2code, int is_up) {
    if (a2code >= 0 && a2code <= 0x7f) push(a2code, is_up);
}

void kegs_machine_type(int ch) {
    int a2code = -1, shift = 0, ctrl = 0;
    if (ch == '\n') ch = '\r';
    for (int i = 0; i < 0x7f && a2code < 0; i++) {
        if (g_a2_key_to_ascii[i][0] != i) continue;
        if (g_a2_key_to_ascii[i][1] == ch) a2code = i;
        else if (g_a2_key_to_ascii[i][2] == ch) { a2code = i; shift = 1; }
    }
    if (a2code < 0 && ch >= 1 && ch <= 0x1f) {   // Ctrl-letter etc.
        for (int i = 0; i < 0x7f && a2code < 0; i++) {
            if (g_a2_key_to_ascii[i][3] == ch) { a2code = i; ctrl = 1; }
        }
    }
    if (a2code < 0) return;
    int evs[6], n = 0;
    if (shift) evs[n++] = ev(KEGS_A2_SHIFT, 0);
    if (ctrl) evs[n++] = ev(KEGS_A2_CTRL, 0);
    evs[n++] = ev(a2code, 0);
    evs[n++] = ev(a2code, 1);
    if (ctrl) evs[n++] = ev(KEGS_A2_CTRL, 1);
    if (shift) evs[n++] = ev(KEGS_A2_SHIFT, 1);
    push_all(evs, n);
}

// ---- paste ----
// KEGS's own paste buffer (adb.c, adb_paste_add_buf) hands the program one
// character at a time: the next only after the program takes the last one
// ($C010), as AppleWin's paste does. It holds 32 KB and a paste may be 64
// KB, so the text stays here and goes to KEGS a chunk at a time, each time
// KEGS's buffer has run dry. All under the caller's lock on the emulator
// (the JNI's s_emu_lock), like the frame that feeds it.

#define PASTE_CHUNK 4096
static unsigned char *s_paste;
static int s_paste_len, s_paste_pos;
// A paste runs (until the program takes its last character). Atomic: the
// key functions read it from any thread.
static atomic_bool s_paste_active;

static int paste_latched(void) {
    return g_kbd_chars_buffered > 0 && (g_kbd_buf[0] & 0x80);
}

static int paste_left(void) {
    return (s_paste_len - s_paste_pos) + (g_kbd_paste_wr_pos - g_kbd_paste_rd_pos) +
           (paste_latched() ? 1 : 0);
}

static void paste_end(void) {
    free(s_paste);
    s_paste = NULL;
    s_paste_len = s_paste_pos = 0;
    atomic_store(&s_paste_active, 0);
}

// Once a frame: top KEGS's buffer up; end the paste when the program has
// taken the last character.
static void paste_feed(void) {
    if (!atomic_load(&s_paste_active)) return;
    // KEGS resets its buffer to 0 once the program has taken all of it.
    if (s_paste_pos < s_paste_len && g_kbd_paste_wr_pos == 0) {
        int end = s_paste_pos + PASTE_CHUNK;
        if (end > s_paste_len) end = s_paste_len;
        while (s_paste_pos < end && adb_paste_add_buf(s_paste[s_paste_pos]) == 0) s_paste_pos++;
    }
    if (paste_left() <= 0) paste_end();
}

int kegs_machine_paste(const unsigned char *keys, int len) {
    kegs_machine_cancel_paste();
    if (len <= 0) return 0;
    s_paste = malloc((size_t)len);
    if (!s_paste) return -1;
    memcpy(s_paste, keys, (size_t)len);
    s_paste_len = len;
    s_paste_pos = 0;
    atomic_store(&s_paste_active, 1);
    paste_feed();
    return len;
}

void kegs_machine_cancel_paste(void) {
    if (!atomic_load(&s_paste_active)) return;
    // What KEGS has buffered goes too; a character already on offer stays.
    g_kbd_paste_rd_pos = 0;
    g_kbd_paste_wr_pos = 0;
    paste_end();
}

int kegs_machine_paste_remaining(void) {
    if (!atomic_load(&s_paste_active)) return -1;
    int left = paste_left();
    return left > 0 ? left : -1;
}

void kegs_machine_ctrl_reset(int reboot) {
    int evs[40], n = 0;
    evs[n++] = ev(KEGS_A2_CTRL, 0);
    if (reboot) evs[n++] = ev(KEGS_A2_COMMAND, 0);
    evs[n++] = ev(KEGS_A2_RESET, 0);
    evs[n++] = ev(KEGS_A2_RESET, 1);
    // The ROM's reset code looks at Open Apple after Reset is let go;
    // hold it for half a second, as a person would.
    if (reboot) {
        for (int i = 0; i < 30; i++) evs[n++] = EV_WAIT;
        evs[n++] = ev(KEGS_A2_COMMAND, 1);
    }
    evs[n++] = ev(KEGS_A2_CTRL, 1);
    push_all(evs, n);
}

// ---- frames and machines ----

void kegs_machine_started(void) {
    g_adb_swap_command_option = 0;
    // The joystick is the app's (kegs_machine_set_paddle_*), read through
    // KEGS's "native joystick 1" path: android_joystick_driver.c.
    g_joystick_native_type1 = 1;
    g_joystick_type = 2;
}

int kegs_machine_start(const char *cfg_path, const char *rom) {
    if (kegs_machine_write_start_config(cfg_path, NULL, 0, NULL, 0)) return 1;
    char *argv[] = { "kegs", "-cfg", (char *)cfg_path, "-g_cfg_rom_path", (char *)rom,
                     "-audio", "1", NULL };
    if (parse_argv(7, argv, 1)) return 2;
    g_status_enable = 0;
    video_set_red_mask(0x0000ff);
    video_set_green_mask(0x00ff00);
    video_set_blue_mask(0xff0000);
    video_set_alpha_mask(0xff000000);
    if (kegs_init(32, X_A2_WINDOW_WIDTH, X_A2_WINDOW_HEIGHT, 0)) return 3;
    // KEGS's own drivers (xdriver.c, windriver.c) do this after kegs_init:
    // the 16 Apple II colours from the masks above. Super hi-res has its
    // palette in IIgs memory, so GS/OS shows without it; text doesn't.
    video_set_palette();
    kegs_machine_started();
    return 0;
}

// ---- touchpad mouse ----

// Relative moves and button changes, in order. Each frame takes all moves
// up to and including one button change, so a click (down then up) always
// spans two frames and is never merged away.
#define PAD_QUEUE 256
typedef struct { int dx, dy, down, move; } PadEvent;
static PadEvent s_pad[PAD_QUEUE];
static int s_pad_head, s_pad_tail, s_pad_down, s_pad_last_down;
static pthread_mutex_t s_pad_lock = PTHREAD_MUTEX_INITIALIZER;
static volatile int s_pad_sync_wanted;

void kegs_machine_pad(int dx, int dy, int down) {
    pthread_mutex_lock(&s_pad_lock);
    int next = (s_pad_tail + 1) % PAD_QUEUE;
    int last = (s_pad_tail + PAD_QUEUE - 1) % PAD_QUEUE;
    int move = down == s_pad_last_down;
    if (move && s_pad_tail != s_pad_head && s_pad[last].move) {
        s_pad[last].dx += dx;          // another move: merge it
        s_pad[last].dy += dy;
    } else if (next != s_pad_head) {
        s_pad[s_pad_tail] = (PadEvent){ dx, dy, down, move };
        s_pad_tail = next;
        s_pad_last_down = down;
    }
    pthread_mutex_unlock(&s_pad_lock);
}

void kegs_machine_pad_sync(void) {
    pthread_mutex_lock(&s_pad_lock);
    s_pad_sync_wanted = 1;
    pthread_mutex_unlock(&s_pad_lock);
}

// Whether the GS/OS desktop is up (the Event Manager running), keeping a
// pointer on the screen. Without it (a game) the IIgs sees only moves.
static int desktop_running(void) {
    word32 tool_start = (g_slow_memory_ptr[0x103ca] << 16) |
                        (g_slow_memory_ptr[0x103c9] << 8) | g_slow_memory_ptr[0x103c8];
    if (tool_start < 0x20000 || tool_start >= g_mem_size_total - 28) return 0;
    return g_memory_ptr[tool_start + 6*4] | (g_memory_ptr[tool_start + 6*4 + 1] << 8);
}

// On the GS/OS desktop KEGS writes its own idea of the pointer position
// into the Event Manager on every mouse read, so the two must agree before
// a touchpad move, or the pointer jumps to KEGS's position (top-left after
// boot). Take the position from the Event Manager (the same $E1/0190-0193
// KEGS writes, see adb_read_c024) and make it KEGS's. Only while the mouse
// is idle: with moves still in KEGS's FIFO its position is in flux.
static void pad_sync(void) {
    if (!desktop_running()) return;
    if (g_mouse_fifo_pos != 0 || g_mouse_fifo[0].x != g_mouse_a2_x ||
        g_mouse_fifo[0].y != g_mouse_a2_y) return;   // still moving
    int x = (int16_t)(g_slow_memory_ptr[0x10190] | (g_slow_memory_ptr[0x10192] << 8));
    int y = (int16_t)(g_slow_memory_ptr[0x10191] | (g_slow_memory_ptr[0x10193] << 8));
    if (x == g_mouse_a2_x && y == g_mouse_a2_y) return;   // already agree
    int mode320 = g_num_lines_prev_superhires == 200 && g_num_lines_prev_superhires640 == 0 &&
                  (g_slow_memory_ptr[0x19d00] & 0x80) == 0;
    // KEGS halves the 640x400 position (x too in 320 mode); undo that.
    int rx = mode320 ? x * 2 : x, ry = y * 2;
    if (rx < 0 || rx > 639 || ry < 0 || ry > 399) return;   // not a sane position
    g_mouse_a2_x = g_mouse_fifo[0].x = x;
    g_mouse_a2_y = g_mouse_fifo[0].y = y;
    g_mouse_raw_x = rx;
    g_mouse_raw_y = ry;
}

static void pad_apply(void) {
    int dx = 0, dy = 0, down, have = 0, sync;
    pthread_mutex_lock(&s_pad_lock);
    sync = s_pad_sync_wanted;
    s_pad_sync_wanted = 0;
    pthread_mutex_unlock(&s_pad_lock);
    if (sync) pad_sync();
    pthread_mutex_lock(&s_pad_lock);
    down = s_pad_down;
    while (s_pad_head != s_pad_tail) {
        PadEvent ev = s_pad[s_pad_head];
        dx += ev.dx;
        dy += ev.dy;
        int changed = ev.down != down;
        down = ev.down;
        have = 1;
        s_pad_head = (s_pad_head + 1) % PAD_QUEUE;
        if (changed) break;
    }
    s_pad_down = down;
    pthread_mutex_unlock(&s_pad_lock);
    if (!have) return;
    if (desktop_running()) {
        // Keep the touchpad's position on the 640x400 screen, as GS/OS keeps
        // its pointer, so swiping past an edge doesn't build up distance the
        // pointer must undo. A game has no pointer to keep: every move counts.
        int x = g_mouse_raw_x + dx, y = g_mouse_raw_y + dy;
        x = x < 0 ? 0 : x > 639 ? 639 : x;
        y = y < 0 ? 0 : y > 399 ? 399 : y;
        dx = x - g_mouse_raw_x;
        dy = y - g_mouse_raw_y;
    }
    adb_update_mouse(&g_mainwin_kimage, dx, dy, down, 0x1000 | 1);
}

void kegs_machine_pad_frame(void) {
    pad_apply();
}

void kegs_machine_pointer(int *a2_x, int *a2_y, int *gsos_x, int *gsos_y) {
    *a2_x = g_mouse_a2_x;
    *a2_y = g_mouse_a2_y;
    *gsos_x = (int16_t)(g_slow_memory_ptr[0x10190] | (g_slow_memory_ptr[0x10192] << 8));
    *gsos_y = (int16_t)(g_slow_memory_ptr[0x10191] | (g_slow_memory_ptr[0x10193] << 8));
}

int kegs_machine_frame(void) {
    int ret = 0;
    apply_input();
    paste_feed();
    if (g_config_control_panel) {
        ret = cfg_control_panel_update();
        if (!g_config_control_panel) return 0;
    } else if (g_halt_sim) {
        ret = debugger_run_16ms();
    } else {
        ret = run_a2_one_vbl();
    }
    video_update();
    g_vbl_count++;
    return ret | g_a2_fatal_err;
}

void kegs_machine_frame_size(int border, int *w, int *h) {
    *w = border ? g_mainwin_kimage.a2_width : A2_WINDOW_WIDTH;
    *h = border ? g_mainwin_kimage.a2_height : A2_WINDOW_HEIGHT;
}

void kegs_machine_copy_frame(uint32_t *dst, int border) {
    const Kimage *k = &g_mainwin_kimage;
    int w, h;
    kegs_machine_frame_size(border, &w, &h);
    // Without the border, the frame starts where the screen does.
    const int left = border ? 0 : BASE_MARGIN_LEFT;
    const int top = border ? 0 : BASE_MARGIN_TOP;
    for (int y = 0; y < h; y++) {
        const word32 *src = k->wptr + (size_t)(y + top) * k->a2_width_full;
        uint32_t *out = dst + (size_t)y * w;
        // The 400 picture rows are 2 per Apple line; the top and bottom
        // borders are one colour across, so they stay as drawn. KEGS sets
        // a line's stat to -1 (super hi-res bit on) until it's drawn.
        int row = y + top - BASE_MARGIN_TOP;
        int apple_ii = row >= 0 && row < A2_WINDOW_HEIGHT &&
                       !(g_a2_filt_stat[row / 2] & ALL_STAT_SUPER_HIRES);
        // The left border widens by the shift (its own colour, src[0]);
        // the right one, 112 wide in these modes, loses as much.
        const int shift = apple_ii ? KEGS_APPLE_II_SHIFT : 0;
        for (int x = 0; x < w; x++) {
            int from = x + left - shift;
            out[x] = src[from > 0 ? from : 0] | 0xff000000u;
        }
    }
}

// What KEGS still has held: let go, through its own key and mouse paths
// (a modifier's bit in $C025 goes with its key). A reset leaves them.
static void let_go_of_everything(void) {
    for (int code = 0; code < 0x80; code++) {
        if (!(g_virtual_key_up[code >> 5] & (1u << (code & 31)))) {
            adb_physical_key_update(&g_mainwin_kimage, code, 0, 1);
        }
    }
    adb_update_mouse(&g_mainwin_kimage, 0, 0, 0, 0x1000 | 1);
}

void kegs_machine_new(const char *rom, const char *disk, int slot,
                      const char *disk2, int slot2) {
    pthread_mutex_lock(&s_lock);        // keys from the old machine: drop
    s_head = s_tail = 0;
    pthread_mutex_unlock(&s_lock);
    pthread_mutex_lock(&s_pad_lock);    // and touchpad moves
    s_pad_head = s_pad_tail = s_pad_down = s_pad_last_down = 0;
    pthread_mutex_unlock(&s_pad_lock);
    kegs_machine_cancel_paste();        // and the old machine's paste
    // The key-ups just dropped would have let go of what's still held.
    let_go_of_everything();

    do_reset();                         // motors off before ejecting
    kegs_machine_eject_all();

    // What KEGS's own menu does when the ROM changes: load it, allocate
    // fresh RAM, reset. Bank E0/E1 RAM is never reallocated: clear it.
    cfg_file_update_ptr(&g_cfg_rom_path, rom, 1);
    memset(g_slow_memory_ptr, 0, 128 * 1024);
    if (disk) insert_disk(slot, 0, disk, 0, 0, -1, 0);
    if (disk2) insert_disk(slot2, (disk && slot2 == slot) ? 1 : 0, disk2, 0, 0, -1, 0);
    do_reset();
    clear_halt();
    g_a2_fatal_err = 0;
}

// ---- disks ----

void kegs_machine_insert(int slot, int drive, const char *path) {
    kegs_machine_eject(slot, drive);
    insert_disk(slot, drive, path, 0, 0, -1, 0);
}

static Disk *disk_in(int slot, int drive) {
    if (slot < 5 || slot > 7 || drive < 0) return NULL;
    if (drive >= ((slot == 7) ? MAX_C7_DISKS : 2)) return NULL;
    Disk *dsk = iwm_get_dsk_from_slot_drive(slot, drive);
    return (dsk && (dsk->fd >= 0 || dsk->raw_data)) ? dsk : NULL;
}

int kegs_machine_has_disk(int slot, int drive) {
    return disk_in(slot, drive) != NULL;
}

KegsDriveLight kegs_machine_drive_light(int slot, int drive) {
    KegsDriveLight out = { 0, 0, -1, 0 };
    if ((slot != 5 && slot != 6) || drive < 0 || drive > 1) return out;
    Disk *dsk = (slot == 5) ? &g_iwm.drive35[drive] : &g_iwm.drive525[drive];
    // 5.25": quarter tracks, 2 bits under the 16-bit fraction; 3.5": the
    // side in the low bit (as KEGS's status line shows them).
    if (slot == 5) {
        out.track = (int)(dsk->cur_frac_track >> 17);
        out.side = (int)((dsk->cur_frac_track >> 16) & 1);
    } else {
        out.track = (int)(dsk->cur_frac_track >> 18);
    }
    word32 state = g_iwm.state;
    out.selected = iwm_get_dsk(state) == dsk;
    if (out.selected && (state & IWM_STATE_MOTOR_ON)) out.light = (state & IWM_STATE_Q7) ? 2 : 1;
    return out;
}

int kegs_machine_set_write_protect(int slot, int drive, int on) {
    Disk *dsk = disk_in(slot, drive);
    if (!dsk) return KEGS_WP_EMPTY_DRIVE;
    // 2: KEGS opened it read-only (a .nib, or a file it can't write): stays so.
    if (dsk->write_prot == 2) {
        if (on) return 0;
        return dsk->image_type == DSK_TYPE_NIB ? KEGS_WP_NIB_READ_ONLY : KEGS_WP_READ_ONLY_FILE;
    }
    dsk->write_prot = on ? 1 : 0;
    return 0;
}

int kegs_machine_write_protected(int slot, int drive) {
    Disk *dsk = disk_in(slot, drive);
    return dsk ? dsk->write_prot != 0 : 0;
}

// ---- battery RAM: startup slot, slot 4 ----
// The Control Panel keeps its slot settings in battery RAM: byte 0x20 + n
// is slot n (0 = built in, 1 = Your Card; checked for slot 4 by
// kegs_input_test), byte 0x28 the Startup Slot (0 = scan). The last 4
// bytes are a checksum over bytes 0-250; byte 251 is 0xff once the ROM has
// set battery RAM up (on a fresh one it does so in the first frame). The
// checksum is the one GSport added to its clock.c
// (clk_calculate_bram_checksum); KEGS 1.38 has none.

#define BRAM_SLOT4 0x24
#define BRAM_STARTUP_SLOT 0x28
#define BRAM_READY 251
#define BRAM_YOUR_CARD 1

static void bram_checksum(void) {
    int sum = 0;
    for (int i = 250; i >= 0; i--) {
        sum = (sum & 0xffff) << 1;
        sum = (sum & 0xffff) + g_bram_ptr[i] + ((int)g_bram_ptr[i + 1] << 8) + (sum >> 16);
    }
    sum &= 0xffff;
    sum += (sum ^ 0xaaaa) << 16;
    g_bram_ptr[252] = sum & 0xff;
    g_bram_ptr[253] = (sum >> 8) & 0xff;
    g_bram_ptr[254] = (sum >> 16) & 0xff;
    g_bram_ptr[255] = (sum >> 24) & 0xff;
}

static int bram_ready(void) {
    return g_bram_ptr[BRAM_READY] == 0xff;
}

// Writes battery RAM byte [at], with its checksum; KEGS saves it to config.kegs.
static void bram_set(int at, int val) {
    g_bram_ptr[at] = (byte)val;
    bram_checksum();
    g_config_kegs_update_needed = 1;
}

int kegs_machine_startup_slot(void) {
    return bram_ready() ? g_bram_ptr[BRAM_STARTUP_SLOT] : -1;
}

void kegs_machine_set_startup_slot(int slot) {
    if (slot < 0 || slot > 7) return;
    if (!bram_ready()) {
        // Fresh battery RAM: let the ROM set it up first (one frame).
        for (int i = 0; i < 4 && !bram_ready(); i++) kegs_machine_frame();
        if (!bram_ready()) return;
    } else if (g_bram_ptr[BRAM_STARTUP_SLOT] == slot) {
        return;
    }
    bram_set(BRAM_STARTUP_SLOT, slot);
    // Boot again with it: the ROM reads the startup slot at reset.
    do_reset();
    clear_halt();
    g_a2_fatal_err = 0;
}

int kegs_machine_mockingboard(void) {
    return bram_ready() ? g_bram_ptr[BRAM_SLOT4] == BRAM_YOUR_CARD : -1;
}

int kegs_machine_set_mockingboard(int on) {
    if (!bram_ready()) return -1;
    // Anything but Your Card is the built-in port (the mouse).
    if ((g_bram_ptr[BRAM_SLOT4] == BRAM_YOUR_CARD) != (on != 0)) bram_set(BRAM_SLOT4, on ? BRAM_YOUR_CARD : 0);
    return 0;
}

// $C02D bit 4: slot 4 is the card in it, not the built-in port (moremem.c).
#define C02D_SLOT4 0x10

void kegs_machine_mockingboard_from_slots(void) {
    kegs_machine_set_mockingboard((g_c02d_int_crom & C02D_SLOT4) != 0);
}

// ---- Mockingboard volume ----
// KEGS works out each Mockingboard sample from g_ay8913_ampl_factor (the
// AY-3-8913's 16 levels, sound.c), which nothing else uses: scaling that
// table is the Mockingboard's volume, with KEGS left untouched.

static double s_ay8913_full[16];
static int s_ay8913_saved;

int kegs_machine_set_mockingboard_volume(int percent) {
    if (percent < 0 || percent > 100) return -2;
    if (!s_ay8913_saved) {
        memcpy(s_ay8913_full, g_ay8913_ampl_factor, sizeof s_ay8913_full);
        s_ay8913_saved = 1;
    }
    for (int i = 0; i < 16; i++) g_ay8913_ampl_factor[i] = s_ay8913_full[i] * percent / 100.0;
    return percent;
}

void kegs_machine_eject(int slot, int drive) {
    // KEGS halts into its debugger when a disk is ejected with the motor
    // on ("Try eject dsk ... but motor_on"); a person can do that on a
    // real IIgs, so carry on.
    int halted = g_halt_sim;
    iwm_eject_disk_by_num(slot, drive);
    if (!halted && g_halt_sim) clear_halt();
}

void kegs_machine_eject_all(void) {
    for (int d = 0; d < 2; d++) {
        kegs_machine_eject(5, d);
        kegs_machine_eject(6, d);
    }
    for (int d = 0; d < MAX_C7_DISKS; d++) kegs_machine_eject(7, d);
}

// A flush part way through a write breaks it: KEGS turns the track back
// into sectors with one half written (the program gets I/O ERROR), and a
// track it can't read it turns into WOZ. DOS writes a sector in under a
// frame, and writes are under way at the end of 1 frame in 100
// (kegs_state_test).
#define WRITE_WAIT_FRAMES 60

int kegs_machine_finish_disk_write(int (*run_frame)(void)) {
    for (int i = 0; i < WRITE_WAIT_FRAMES && g_iwm.num_active_writes; i++) {
        int ret = run_frame();
        if (ret) return ret;
    }
    return 0;
}

void kegs_machine_flush_all(void) {
    Disk *writing = g_iwm.num_active_writes ? iwm_get_dsk(g_iwm.state) : NULL;
    for (int d = 0; d < 2; d++) {
        if (&g_iwm.drive525[d] != writing) iwm_flush_disk_to_unix(&g_iwm.drive525[d]);
        if (&g_iwm.drive35[d] != writing) iwm_flush_disk_to_unix(&g_iwm.drive35[d]);
    }
    for (int d = 0; d < MAX_C7_DISKS; d++) iwm_flush_disk_to_unix(&g_iwm.smartport[d]);
}

int kegs_machine_set_speed_percent(int percent) {
    if (percent < KEGS_MIN_SPEED_PERCENT || percent > KEGS_MAX_SPEED_PERCENT) return -2;
    if (percent < 100) {
        g_limit_speed = 1;                      // 1.024 MHz
        return KEGS_MIN_SPEED_PERCENT;
    }
    if (percent == 100) {
        g_limit_speed = 2;                      // 2.8 MHz
        return 100;
    }
    // ZipGS at whole MHz; KEGS takes the new speed at the next frame
    // (run_a2_one_vbl's setup_zip_speeds).
    int mhz = (int)(KEGS_STOCK_MHZ * percent / 100 + 0.5);
    g_zip_speed_mhz = mhz;
    g_limit_speed = 3;
    return (int)(mhz * 100 / KEGS_STOCK_MHZ + 0.5);
}

int kegs_machine_read_text_screen(int *out, int cap) {
    if (cap < KEGS_TEXT_SCREEN_MAX) return 0;
    word32 stat = (word32)g_cur_a2_stat;
    int col80 = (stat & ALL_STAT_VID80) != 0;
    // With 80STORE on, PAGE2 picks the aux bank, not page 2 (as KEGS's
    // own drawing does, video_all_stat_to_filt_stat).
    int page2 = (stat & ALL_STAT_PAGE2) && !(stat & ALL_STAT_ST80);
    int flags = 0;
    if (!(stat & ALL_STAT_SUPER_HIRES)) {
        if (stat & ALL_STAT_TEXT) flags |= APPLE_TEXT_MODE;
        if (stat & ALL_STAT_MIX_T_GR) flags |= APPLE_TEXT_MIXED;
        if (flags && page2) flags |= APPLE_TEXT_PAGE2;
        if (flags && (stat & ALL_STAT_ALTCHARSET)) flags |= APPLE_TEXT_ALTCHARSET | APPLE_TEXT_MOUSETEXT;
    }
    int columns = col80 ? 80 : 40;
    int n = 0;
    out[n++] = flags;
    out[n++] = columns;
    // The IIgs shows the text from banks E0 (main) and E1 (aux, the even
    // columns at 80), whatever bank 0 has (shadowing copies it there).
    const byte *main = g_slow_memory_ptr;
    const byte *aux = g_slow_memory_ptr + 0x10000;
    int base = page2 ? 0x800 : 0x400;
    for (int row = 0; row < APPLE_TEXT_ROWS; row++) {
        int at = base + g_screen_index[row];
        for (int x = 0; x < 40; x++) {
            if (col80) out[n++] = aux[at + x];
            out[n++] = main[at + x];
        }
    }
    return n;
}

int kegs_machine_write_start_config(const char *path, const char *disk, int slot,
                                    const char *disk2, int slot2) {
    // Keep the battery RAM lines KEGS wrote last time.
    char *bram = NULL;
    size_t bram_len = 0;
    FILE *old = fopen(path, "r");
    if (old) {
        FILE *mem = open_memstream(&bram, &bram_len);
        char line[512];
        while (fgets(line, sizeof line, old)) {
            if (!strncmp(line, "bram", 4)) fputs(line, mem);
        }
        fclose(mem);
        fclose(old);
    }
    FILE *f = fopen(path, "w");
    if (!f) {
        free(bram);
        return 1;
    }
    if (disk) fprintf(f, "s%dd1 = %s\n", slot, disk);
    if (disk2) fprintf(f, "s%dd%d = %s\n", slot2, (disk && slot2 == slot) ? 2 : 1, disk2);
    if (bram) fputs(bram, f);
    fclose(f);
    free(bram);
    return 0;
}

// ---- Android keyboards ----
// Android key codes (android/keycodes.h, stable since API 1) to IIgs ADB
// codes, US layout. Numbers instead of the header so the PC test builds
// too; kegs_input_test checks them against the NDK header.

int kegs_a2code_for_android_key(int k) {
    static const struct { short android, a2; } map[] = {
        { 7, 0x1d }, { 8, 0x12 }, { 9, 0x13 }, { 10, 0x14 }, { 11, 0x15 },   // 0-4
        { 12, 0x17 }, { 13, 0x16 }, { 14, 0x1a }, { 15, 0x1c }, { 16, 0x19 }, // 5-9
        { 29, 0x00 }, { 30, 0x0b }, { 31, 0x08 }, { 32, 0x02 }, { 33, 0x0e }, // A-E
        { 34, 0x03 }, { 35, 0x05 }, { 36, 0x04 }, { 37, 0x22 }, { 38, 0x26 }, // F-J
        { 39, 0x28 }, { 40, 0x25 }, { 41, 0x2e }, { 42, 0x2d }, { 43, 0x1f }, // K-O
        { 44, 0x23 }, { 45, 0x0c }, { 46, 0x0f }, { 47, 0x01 }, { 48, 0x11 }, // P-T
        { 49, 0x20 }, { 50, 0x09 }, { 51, 0x0d }, { 52, 0x07 }, { 53, 0x10 }, // U-Y
        { 54, 0x06 },                                                       // Z
        { 55, 0x2b }, { 56, 0x2f }, { 61, 0x30 }, { 62, 0x31 }, { 66, 0x24 }, // , . Tab Space Enter
        { 67, 0x33 }, { 68, 0x32 }, { 69, 0x1b }, { 70, 0x18 }, { 71, 0x21 }, // Bksp ` - = [
        { 72, 0x1e }, { 73, 0x2a }, { 74, 0x29 }, { 75, 0x27 }, { 76, 0x2c }, // ] \ ; ' /
        { 111, 0x35 }, { 112, 0x75 },                                       // Esc, Fwd Del
        { 59, 0x38 }, { 60, 0x38 }, { 113, 0x36 }, { 114, 0x36 },           // Shift, Ctrl
        { 57, 0x37 }, { 58, 0x3a },          // Left Alt = Open Apple, Right Alt = Option
        { 117, 0x37 }, { 118, 0x37 },        // Meta (Windows/Cmd) = Open Apple
        { 115, 0x39 },                                                      // Caps Lock
        { 21, 0x3b }, { 22, 0x3c }, { 20, 0x3d }, { 19, 0x3e },             // arrows
        { 122, 0x73 }, { 123, 0x77 }, { 92, 0x74 }, { 93, 0x79 }, { 124, 0x72 }, // Home End PgUp PgDn Ins
        { 144, 0x52 }, { 145, 0x53 }, { 146, 0x54 }, { 147, 0x55 }, { 148, 0x56 }, // keypad 0-4
        { 149, 0x57 }, { 150, 0x58 }, { 151, 0x59 }, { 152, 0x5b }, { 153, 0x5c }, // keypad 5-9
        { 154, 0x4b }, { 155, 0x43 }, { 156, 0x4e }, { 157, 0x45 }, { 158, 0x41 }, // / * - + .
        { 160, 0x4c }, { 161, 0x51 },                                       // keypad Enter =
        { 120, 0x7f },                       // SysRq/Print Screen = Reset (with Ctrl)
        // Gamepads (Retroid etc.): the IIgs joystick buttons are Open Apple
        // and Option. The D-pad sends the arrow keys above.
        { 96, 0x37 }, { 97, 0x3a },          // BUTTON_A, BUTTON_B
    };
    for (size_t i = 0; i < sizeof map / sizeof map[0]; i++) {
        if (map[i].android == k) return map[i].a2;
    }
    return -1;
}

// ---- Pocket6502 key codes ----

int kegs_a2code_for_apple_key(int k, int ctrl_held, int *shift, int *ctrl) {
    *shift = 0;
    *ctrl = 0;
    switch (k) {
    case APPLE_KEY_LEFT_SHIFT: case APPLE_KEY_RIGHT_SHIFT: return KEGS_A2_SHIFT;
    case APPLE_KEY_CTRL: return KEGS_A2_CTRL;
    case APPLE_KEY_REPT: return -1;             // the IIgs repeats by itself
    case APPLE_KEY_RESET: return -1;            // alone: nothing, as on the IIgs
    case APPLE_KEY_CTRL_RESET: *ctrl = 1; return KEGS_A2_RESET;
    case 0x0D: return KEGS_A2_RETURN;
    case 0x1B: return KEGS_A2_ESC;
    case 0x09: return 0x30;                     // Tab
    case 0x7F: return 0x33;                     // Delete
    case 0x20: return 0x31;                     // Space
    case 0x15: if (!ctrl_held) return KEGS_A2_RIGHT; break;
    case 0x0B: if (!ctrl_held) return KEGS_A2_UP; break;
    case 0x0A: if (!ctrl_held) return KEGS_A2_DOWN; break;
    case 0x08: if (!ctrl_held) return KEGS_A2_LEFT; break;
    }
    if (k < 0 || k > 0x7f) return -1;
    if (k >= 1 && k <= 0x1f) {                  // Ctrl-letter etc. (before the
        for (int i = 0; i < 0x7f; i++) {        // table's arrows, also 0x08...)
            if (g_a2_key_to_ascii[i][0] == i && g_a2_key_to_ascii[i][3] == k) {
                *ctrl = 1;
                return i;
            }
        }
    }
    for (int i = 0; i < 0x7f; i++) {
        if (g_a2_key_to_ascii[i][0] != i) continue;
        if (g_a2_key_to_ascii[i][1] == k) return i;
        if (g_a2_key_to_ascii[i][2] == k) { *shift = 1; return i; }
    }
    return -1;
}

// Keys held through kegs_machine_apple_key_down, by token. A Shift or Ctrl
// is down while any held key needs it (a modifier key, or a key that adds
// it), so releases can come in any order.
#define MAX_HELD 32
typedef struct { long long token; int a2code, shift, ctrl; } HeldKey;
static HeldKey s_held[MAX_HELD];
static int s_held_count, s_shift_count, s_ctrl_count;
static pthread_mutex_t s_held_lock = PTHREAD_MUTEX_INITIALIZER;

static void mod_change(int *count, int a2code, int delta) {
    int before = *count;
    *count += delta;
    if (before == 0 && *count > 0) push(a2code, 0);
    if (before > 0 && *count == 0) push(a2code, 1);
}

static void hold(HeldKey h, int delta) {
    if (h.shift) mod_change(&s_shift_count, KEGS_A2_SHIFT, delta);
    if (h.ctrl) mod_change(&s_ctrl_count, KEGS_A2_CTRL, delta);
}

void kegs_machine_apple_key_down(long long token, int apple_key) {
    // Typing while a paste runs would mix into the pasted text (as AppleWin).
    if (atomic_load(&s_paste_active)) return;
    pthread_mutex_lock(&s_held_lock);
    int shift, ctrl;
    int a2 = kegs_a2code_for_apple_key(apple_key, s_ctrl_count > 0, &shift, &ctrl);
    if (a2 >= 0 && s_held_count < MAX_HELD) {
        int is_shift = a2 == KEGS_A2_SHIFT, is_ctrl = a2 == KEGS_A2_CTRL;
        HeldKey h = { token, a2, shift || is_shift, ctrl || is_ctrl };
        s_held[s_held_count++] = h;
        hold(h, 1);                             // modifiers first
        if (!is_shift && !is_ctrl) push(a2, 0);
    }
    pthread_mutex_unlock(&s_held_lock);
}

static void release_at(int i) {
    HeldKey h = s_held[i];
    s_held[i] = s_held[--s_held_count];
    if (h.a2code != KEGS_A2_SHIFT && h.a2code != KEGS_A2_CTRL) push(h.a2code, 1);
    hold(h, -1);
}

void kegs_machine_apple_key_up(long long token) {
    pthread_mutex_lock(&s_held_lock);
    for (int i = 0; i < s_held_count; i++) {
        if (s_held[i].token == token) {
            release_at(i);
            break;
        }
    }
    pthread_mutex_unlock(&s_held_lock);
}

void kegs_machine_release_all_keys(void) {
    pthread_mutex_lock(&s_held_lock);
    while (s_held_count > 0) release_at(s_held_count - 1);
    pthread_mutex_unlock(&s_held_lock);
}

// Open Apple and Solid Apple held as keys: the IIgs's Command and Option.
static int s_apple_keys;

void kegs_machine_set_apple_keys(int mask) {
    static const int a2code[2] = { KEGS_A2_COMMAND, KEGS_A2_OPTION };
    pthread_mutex_lock(&s_held_lock);
    mask &= 3;
    for (int i = 0; i < 2; i++) {
        int bit = 1 << i;
        if ((mask ^ s_apple_keys) & bit) push(a2code[i], !(mask & bit));
    }
    s_apple_keys = mask;
    pthread_mutex_unlock(&s_held_lock);
}

void kegs_machine_set_caps_lock(int on) {
    push(0x39, !on);
}

// ---- joystick ----
// Read on the emulator thread by joystick_update() (android_joystick_driver.c),
// set from any thread. Both axes are one word, so a read never sees a new
// x with the old y.

static atomic_uint s_paddle_xy;         // x in the low 16 bits, y in the high
static atomic_int s_paddle_buttons;

static uint16_t axis(float v) {
    if (!(v >= -1.0f)) v = -1.0f;               // also NaN
    if (v > 1.0f) v = 1.0f;
    return (uint16_t)(int16_t)(v * 32767.0f);
}

void kegs_machine_set_paddle_axes(float x, float y) {
    atomic_store(&s_paddle_xy, (unsigned)axis(x) | ((unsigned)axis(y) << 16));
}

void kegs_machine_set_paddle_buttons(int mask) {
    atomic_store(&s_paddle_buttons, mask & 3);
}

void kegs_machine_joystick(int *x, int *y, int *buttons) {
    unsigned xy = atomic_load(&s_paddle_xy);
    *x = (int16_t)(xy & 0xffff);
    *y = (int16_t)(xy >> 16);
    *buttons = atomic_load(&s_paddle_buttons);
}
