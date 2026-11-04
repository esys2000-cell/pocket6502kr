// See kegs_machine.h.

#include <pthread.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include "defc.h"
#include "kegs_machine.h"

extern Kimage g_mainwin_kimage;
extern int g_config_control_panel;
extern int g_halt_sim;
extern int g_a2_fatal_err;
extern word32 g_vbl_count;
extern byte *g_slow_memory_ptr;
extern char *g_cfg_rom_path;
extern const int g_a2_key_to_ascii[][4];

// ---- input queue ----
// The UI thread adds key events, the emulator thread takes them at the
// start of each frame. A press ends that frame's batch: the IIgs only sees
// a key if it is down for at least one frame, and a modifier must be down
// before the key it modifies is pressed.

#define QUEUE_SIZE 256
#define EV_UP 0x100
#define EV_WAIT 0x200                // do nothing for one frame
static pthread_mutex_t s_lock = PTHREAD_MUTEX_INITIALIZER;
static short s_queue[QUEUE_SIZE];   // a2code | EV_UP, or EV_WAIT
static int s_head, s_tail;

static void push_ev(int ev) {
    pthread_mutex_lock(&s_lock);
    int next = (s_tail + 1) % QUEUE_SIZE;
    if (next != s_head) {               // full: drop (only on silly bursts)
        s_queue[s_tail] = (short)ev;
        s_tail = next;
    }
    pthread_mutex_unlock(&s_lock);
}

static void push(int a2code, int is_up) {
    push_ev((a2code & 0x7f) | (is_up ? EV_UP : 0));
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
    if (shift) push(KEGS_A2_SHIFT, 0);
    if (ctrl) push(KEGS_A2_CTRL, 0);
    push(a2code, 0);
    push(a2code, 1);
    if (ctrl) push(KEGS_A2_CTRL, 1);
    if (shift) push(KEGS_A2_SHIFT, 1);
}

void kegs_machine_ctrl_reset(int reboot) {
    push(KEGS_A2_CTRL, 0);
    if (reboot) push(KEGS_A2_COMMAND, 0);
    push(KEGS_A2_RESET, 0);
    push(KEGS_A2_RESET, 1);
    // The ROM's reset code looks at Open Apple after Reset is let go;
    // hold it for half a second, as a person would.
    if (reboot) {
        for (int i = 0; i < 30; i++) push_ev(EV_WAIT);
        push(KEGS_A2_COMMAND, 1);
    }
    push(KEGS_A2_CTRL, 1);
}

// ---- frames and machines ----

extern int g_adb_swap_command_option;

void kegs_machine_started(void) {
    g_adb_swap_command_option = 0;
}

int kegs_machine_frame(void) {
    int ret = 0;
    apply_input();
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

void kegs_machine_new(const char *rom, const char *disk, int slot,
                      const char *disk2, int slot2) {
    pthread_mutex_lock(&s_lock);        // keys from the old machine: drop
    s_head = s_tail = 0;
    pthread_mutex_unlock(&s_lock);

    do_reset();                         // motors off before ejecting
    for (int d = 0; d < 2; d++) {
        iwm_eject_disk_by_num(5, d);
        iwm_eject_disk_by_num(6, d);
    }
    for (int d = 0; d < MAX_C7_DISKS; d++) iwm_eject_disk_by_num(7, d);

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
