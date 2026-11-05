// Does a IIgs save state bring the whole machine back? (KEGS_SAVE_STATES.md
// section 6.)
//
// Each scenario has an original and a copy, each a process of its own.
// The original starts as the app does, gets somewhere, saves, then plays
// a script of input for the next frames, hashing each frame. The copy
// starts a fresh machine, loads the save and plays the same script. Every
// frame must match: a missed field shows as the first frame that differs,
// and the two dumps (kegs_dump.c) say where.
//
// basic:   Ctrl-Reset into BASIC, a program running; keys, low-res.
// desktop: GS/OS 6.0.1 booted to the Finder (the disk the app would copy
//          into the save); the mouse moves and opens a menu.
// load35:  GS/OS saved while it boots from the 3.5" drive, motor on; it
//          must finish booting to the Finder.
// load525: DOS 3.3 saved while it boots from the 5.25" drive, motor on;
//          it must finish booting to its prompt.
// write525: DOS 3.3 saved while it writes a BASIC program to the disk, a
//          sector part written; the program must load back from the disk.
// hd:      GS/OS saved while it boots from slot 7 (KEGS's hard disk); it
//          must finish booting to the Finder.
// game:    a IIgs program from a game disk (1942: GS/OS in drive 1, as the
//          app starts a game that needs it, the game in drive 2), started
//          from the Finder by double-click; super hi-res, its own palettes.
// sound:   a BASIC program plays an Ensoniq oscillator and a Mockingboard
//          tone and clicks the speaker; the sound after the load, sample
//          for sample, as well as the picture.
//
// Each frame's line in original.txt / copy.txt: the picture's hash, the
// hash of the sound made during it (what the app's audio would play), and
// 1 if that was a sound rather than silence.
//
// Also: a save that is damaged, cut short, from another ROM or another
// RAM size is refused with a reason, and leaves the machine as it was.
//
// Usage: kegs_state_test <rom03> <scratch dir> [GS/OS 6.0.1 disk] [DOS 3.3 disk]
//                        [IIgs game disk]
// Exits 77 (ctest: skipped) without the ROM; a scenario whose disk isn't
// there is skipped.

#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>
#include <sys/wait.h>
#include <time.h>
#include <unistd.h>
#include <zlib.h>
#include "defc.h"
#include "kegs_dump.h"
#include "kegs_machine.h"
#include "kegs_state.h"

extern Kimage g_mainwin_kimage;
extern Engine_reg engine;
extern byte *g_memory_ptr;
extern byte *g_slow_memory_ptr;
extern word32 g_mem_size_total;
extern word32 g_c068_statereg;
extern dword64 g_cur_dfcyc;

#define SKIP 77              // ctest SKIP_RETURN_CODE
#define SCRIPT_FRAMES 240    // played after the save, in both runs
#define STATE "state.kgs"

static FILE *s_out;          // the test's messages (stdout is KEGS's log)
static int s_fail;

#define CHECK(cond, ...) do { \
    fprintf(s_out, (cond) ? "ok    " : "FAIL  "); if (!(cond)) s_fail++; \
    fprintf(s_out, __VA_ARGS__); fprintf(s_out, "\n"); } while (0)

// FNV-1a over the Apple area of the frame.
static unsigned long long screen_hash(void) {
    const Kimage *k = &g_mainwin_kimage;
    unsigned long long h = 1469598103934665603ULL;
    for (int y = 0; y < k->a2_height; y++) {
        const word32 *row = k->wptr + (size_t)y * k->a2_width_full;
        for (int x = 0; x < k->a2_width; x++) {
            h ^= row[x];
            h *= 1099511628211ULL;
        }
    }
    return h;
}

static void run(int frames) {
    for (int i = 0; i < frames; i++) kegs_machine_frame();
}

static void type(const char *s) {
    for (; *s; s++) kegs_machine_type(*s);
}

// Both runs start KEGS the same way: an empty config.kegs (fresh battery
// RAM) and the app's start (jni_kegs.c).
static int start(const char *rom) {
    FILE *f = fopen("config.kegs", "w");
    if (!f) return -1;
    fclose(f);
    if (kegs_machine_start("config.kegs", rom)) return -1;
    kegs_machine_new(rom, NULL, 0, NULL, 0);
    kegs_machine_set_speed_percent(100);
    return 0;
}

// The frames after the save, writing each frame's hash to [path].
//
// basic: the program runs on, Ctrl-C stops it, BASIC prints, then a
// low-res picture and a mode switch back to text.
static void basic_input(int i) {
    if (i == 60) kegs_machine_type(3);    // Ctrl-C
    if (i == 80) type("PRINT I*2\r");
    if (i == 120) type("GR:COLOR=9:VLIN 0,39 AT 20\r");
    if (i == 180) type("TEXT:LIST\r");
}

// desktop: the pointer wanders, goes to the menu bar, holds the button
// down on Edit (its menu opens) and moves down it, lets go, wanders on.
// Moves are touchpad pixels (640x400), as the app's pad gives them.
// write525: once the SAVE is done, the program is wiped, loaded back from
// the disk and listed.
static void write525_input(int i) {
    if (i == 300) type("NEW\rLOAD T\rLIST\r");
}

// sound: the speaker loop stops (Ctrl-C), then the Ensoniq's volume
// changes and the Mockingboard's tone goes off.
static void sound_input(int i) {
    if (i == 100) kegs_machine_type(3);
    if (i == 140) type("POKE 49214,64:POKE 49213,60\r");
    if (i == 190) type("POKE 50177,8:POKE 50176,7:POKE 50176,4:POKE 50177,0:POKE 50176,6\r");
}

static void desktop_input(int i) {
    if (i == 5) kegs_machine_pad_sync();
    if (i >= 10 && i < 60) kegs_machine_pad(6, 3, 0);
    if (i >= 60 && i < 100) kegs_machine_pad(-8, -10, 0);   // to the top-left corner
    if (i >= 100 && i < 105) kegs_machine_pad(17, 3, 0);    // onto Edit
    if (i >= 110 && i < 160) kegs_machine_pad(0, 0, 1);
    if (i >= 120 && i < 150) kegs_machine_pad(0, 2, 1);     // down its menu
    if (i == 160) kegs_machine_pad(0, 0, 0);
    if (i >= 170 && i < 230) kegs_machine_pad(4, 4, 0);
    kegs_machine_pad_frame();
}

enum { BASIC, DESKTOP, LOAD35, LOAD525, WRITE525, SOUND, HD, GAME };
static const char *const s_names[] = {
    "basic", "desktop", "load35", "load525", "write525", "sound", "hd", "game" };
static int s_kind;           // which scenario this process runs

// The loading scenarios run the script at 8 MHz, long enough to finish.
static int script_frames(void) {
    return (s_kind == LOAD35 || s_kind == HD) ? 1500
         : (s_kind == LOAD525 || s_kind == WRITE525 || s_kind == GAME) ? 600 : SCRIPT_FRAMES;
}

int kegs_audio_read(short *out, int frames);   // android_sound_driver.c

// The sound made since the last call, as the app's audio reads it: its
// hash, and whether it's more than one level (a tone, not silence).
static unsigned long long sound_hash(int *heard) {
    static short buf[2 * 4096];
    unsigned long long h = 1469598103934665603ULL;
    int n, first = 1;
    short level = 0;
    *heard = 0;
    while ((n = kegs_audio_read(buf, 4096)) > 0) {
        for (int i = 0; i < 2 * n; i++) {
            h ^= (unsigned short)buf[i];
            h *= 1099511628211ULL;
            if (first) level = buf[i];
            else if (buf[i] != level) *heard = 1;
            first = 0;
        }
    }
    return h;
}

static void play_script(const char *path) {
    FILE *f = fopen(path, "w");
    int heard;
    sound_hash(&heard);      // what was made before: not the script's
    for (int i = 0; i < script_frames(); i++) {
        if (s_kind == DESKTOP) desktop_input(i);
        else if (s_kind == BASIC) basic_input(i);
        else if (s_kind == WRITE525) write525_input(i);
        else if (s_kind == SOUND) sound_input(i);
        kegs_machine_frame();
        unsigned long long sh = sound_hash(&heard);
        fprintf(f, "%016llx %016llx %d\n", screen_hash(), sh, heard);
    }
    fclose(f);
}

// ---- the original ----

static long file_size(const char *path) {
    struct stat st;
    return stat(path, &st) ? -1 : (long)st.st_size;
}

static int copy_file(const char *from, const char *to) {
    FILE *a = fopen(from, "rb"), *b = fopen(to, "wb");
    int ok = a && b;
    char buf[64 * 1024];
    size_t n;
    while (ok && (n = fread(buf, 1, sizeof buf, a)) > 0) ok = fwrite(buf, 1, n, b) == n;
    if (a) fclose(a);
    if (b && fclose(b)) ok = 0;
    return ok ? 0 : -1;
}

// Gets the original where its scenario saves.
static int basic_setup(void) {
    run(600);                                   // no disk: Check startup device!
    kegs_machine_ctrl_reset(0);
    run(120);                                   // BASIC
    type("10 I = I + 1: PRINT I;\" \";: GOTO 10\rRUN\r");
    run(120);
    return 0;
}

#define BOOT_FRAMES 6000        // at 8 MHz; GS/OS takes about 1000
#define GAME_BOOT_FRAMES 1600   // at 8 MHz: the Finder, the game's disk open
#define GAME_START_FRAMES 1200  // at 8 MHz: 1942 loads, super hi-res   // at 8 MHz, to the game's title

extern int g_cur_a2_stat;

// The disk a scenario runs on: the original's ("desk"), and its copy
// taken at the save ("saved"), as SaveStateDisks keeps it. The name keeps
// the image's extension: KEGS reads .dsk as DOS order.
static int disk_slot(void) {
    return (s_kind == LOAD525 || s_kind == WRITE525) ? 6
         : (s_kind == BASIC || s_kind == SOUND) ? 0 : (s_kind == HD) ? 7 : 5;
}

static const char *disk_name(int saved) {
    if (s_kind == LOAD525 || s_kind == WRITE525) return saved ? "saved.dsk" : "desk.dsk";
    if (s_kind == GAME) return saved ? "saved.2mg" : "desk.2mg";
    return saved ? "saved.po" : "desk.po";
}

static int script_speed(void) {
    return (s_kind == LOAD35 || s_kind == HD) ? KEGS_MAX_SPEED_PERCENT : 100;
}

// Starts the original from its disk, as BOOT does.
// game's second disk: GS/OS in drive 1 (and its copy at the save).
static const char *system_name(int saved) {
    return saved ? "saved-sys.po" : "desk-sys.po";
}

static char s_gsos[1024];     // game: the GS/OS disk to start it with

static void new_machine(const char *rom, int saved) {
    kegs_machine_set_startup_slot(disk_slot());
    if (s_kind == GAME) kegs_machine_new(rom, system_name(saved), 5, disk_name(saved), 5);
    else kegs_machine_new(rom, disk_name(saved), disk_slot(), NULL, 0);
}

static int boot_from(const char *rom, const char *disk) {
    if (copy_file(disk, disk_name(0))) return 6;
    if (s_kind == GAME && copy_file(s_gsos, system_name(0))) return 6;
    new_machine(rom, 0);
    return 0;
}

// Runs until at least [frames] in with the drive's light on: part way
// through loading.
static int run_to_loading(int frames, int limit) {
    int slot = disk_slot(), frame = 0;
    for (; frame < limit; frame++) {
        if (frame >= frames && kegs_machine_drive_light(slot, 0).light) break;
        kegs_machine_frame();
    }
    int lit = kegs_machine_drive_light(slot, 0).light != 0;
    CHECK(lit, "saved while loading: drive light on, %d frames after power on", frame);
    return lit ? 0 : 1;
}

static int load35_setup(const char *rom, const char *gsos) {
    if (boot_from(rom, gsos)) return 6;
    kegs_machine_set_speed_percent(KEGS_MAX_SPEED_PERCENT);
    return run_to_loading(400, 900);
}

extern Iwm g_iwm;

// DOS 3.3 booted, a program typed and SAVEd; the save is asked for at the
// end of a frame with the IWM writing (DOS writes a sector in under a
// frame). The app's flush before the save runs on to the end of the write
// (kegs_machine_flush_all): flushed mid-write, SAVE got I/O ERROR.
static int write525_setup(const char *rom, const char *dos) {
    if (boot_from(rom, dos)) return 6;
    run(600);
    type("10 PRINT \"SAVED MID-WRITE\"\rSAVE T\r");
    int frame = 0;
    for (; frame < 600 && !g_iwm.num_active_writes; frame++) kegs_machine_frame();
    CHECK(g_iwm.num_active_writes > 0, "saved mid-write: a write under way, %d frames after SAVE",
          frame);
    return g_iwm.num_active_writes > 0 ? 0 : 1;
}

// sound's program. The Ensoniq: a square wave in its RAM (bytes of 64 and
// 192: 0 would stop it), then oscillator 0's frequency, volume, wave and
// size, running. The Mockingboard (slot 4, pair 0's 6522 at $C400): both
// ports out, the AY reset, then tone A on at full volume. Then the
// speaker, as fast as BASIC clicks it.
static const char *const s_sound_program[] = {
    "10 POKE 49212,111:POKE 49214,0:POKE 49215,0\r",
    "20 FOR I=0 TO 255:POKE 49213,64+128*(I>127):NEXT\r",
    "30 POKE 49212,15\r",
    "40 DATA 0,0,32,4,64,200,128,0,192,0,160,0\r",
    "50 FOR I=1 TO 6:READ A,V:POKE 49214,A:POKE 49213,V:NEXT\r",
    "60 POKE 50178,255:POKE 50179,255:POKE 50176,0:POKE 50176,4\r",
    "70 DATA 0,100,1,0,7,62,8,15\r",
    "80 FOR I=1 TO 4:READ R,V:POKE 50177,R:POKE 50176,7:POKE 50176,4"
        ":POKE 50177,V:POKE 50176,6:POKE 50176,4:NEXT\r",
    "90 X=PEEK(49200):GOTO 90\r",
};

// The Mockingboard is in battery RAM, read at power on: set, then a new
// machine, as SYS > AUDIO > MOCKINGBOARD does.
static void mockingboard_machine(const char *rom) {
    run(30);
    kegs_machine_set_mockingboard(1);
    kegs_machine_new(rom, NULL, 0, NULL, 0);
}

static int sound_setup(const char *rom) {
    mockingboard_machine(rom);
    CHECK(kegs_machine_mockingboard() == 1, "Mockingboard in slot 4");
    run(600);
    kegs_machine_ctrl_reset(0);
    run(120);
    // Pasted, as INPUT > PASTE does: typed all at once, BASIC drops keys.
    for (size_t i = 0; i < sizeof s_sound_program / sizeof s_sound_program[0]; i++) {
        const char *line = s_sound_program[i];
        kegs_machine_paste((const unsigned char *)line, (int)strlen(line));
        for (int f = 0; f < 600 && kegs_machine_paste_remaining(); f++) kegs_machine_frame();
        run(10);
    }
    type("RUN\r");
    run(240);
    return 0;
}

// Slot 7 has no drive light: saved at a set frame, part way through the
// boot (it takes about 900 at 8 MHz).
static int hd_setup(const char *rom, const char *gsos) {
    if (boot_from(rom, gsos)) return 6;
    kegs_machine_set_speed_percent(KEGS_MAX_SPEED_PERCENT);
    run(300);
    return 0;
}

// KEGS's pointer (adb.c) to x,y in the Apple area of the frame, in ten
// moves, then two clicks.
static void game_double_click(int x, int y) {
    int x0 = 0, y0 = 0;
    for (int i = 1; i <= 10; i++) {
        adb_update_mouse(&g_mainwin_kimage, x0 + (x - x0) * i / 10, y0 + (y - y0) * i / 10, 0, 1);
        run(1);
    }
    run(5);
    for (int c = 0; c < 2; c++) {
        adb_update_mouse(&g_mainwin_kimage, x, y, 1, 1);
        run(3);
        adb_update_mouse(&g_mainwin_kimage, x, y, 0, 1);
        run(3);
    }
}

static int game_setup(const char *rom, const char *game) {
    if (boot_from(rom, game)) return 6;
    kegs_machine_set_speed_percent(KEGS_MAX_SPEED_PERCENT);
    run(GAME_BOOT_FRAMES);
    // The Finder opens the game's disk: double-click 1942's program icon
    // (the blue one, at that frame pixel), as kegs_script does.
    game_double_click(365 - BASE_MARGIN_LEFT, 272 - BASE_MARGIN_TOP);
    run(GAME_START_FRAMES);
    return 0;
}

static int load525_setup(const char *rom, const char *dos) {
    if (boot_from(rom, dos)) return 6;
    return run_to_loading(70, 400);
}

// GS/OS from 3.5" drive 1 at 8 MHz, until the Finder sits still with the
// drive off; then the stock 2.8 MHz for a second before the save, and the
// disk copied as the app does (flushed first).
static int desktop_setup(const char *rom, const char *gsos) {
    if (boot_from(rom, gsos)) return 6;
    kegs_machine_set_speed_percent(KEGS_MAX_SPEED_PERCENT);
    unsigned long long last = 0;
    int still = 0, frame = 0;
    for (; frame < BOOT_FRAMES && still < 300; frame++) {
        kegs_machine_frame();
        unsigned long long h = screen_hash();
        int shr = (g_cur_a2_stat & ALL_STAT_SUPER_HIRES) != 0;
        int idle = kegs_machine_drive_light(5, 0).light == 0;
        still = (shr && idle && h == last) ? still + 1 : 0;
        last = h;
    }
    CHECK(still >= 300, "GS/OS reached a still desktop (%d frames at 8 MHz)", frame);
    if (still < 300) return 1;
    kegs_machine_set_speed_percent(100);
    run(60);
    return 0;
}

static int original(const char *rom, const char *disk) {
    if (start(rom)) return 4;
    int ret = (s_kind == DESKTOP) ? desktop_setup(rom, disk)
            : (s_kind == LOAD35) ? load35_setup(rom, disk)
            : (s_kind == LOAD525) ? load525_setup(rom, disk)
            : (s_kind == WRITE525) ? write525_setup(rom, disk)
            : (s_kind == SOUND) ? sound_setup(rom)
            : (s_kind == HD) ? hd_setup(rom, disk)
            : (s_kind == GAME) ? game_setup(rom, disk) : basic_setup();
    if (ret) return ret;
    kegs_machine_set_speed_percent(script_speed());
    if (disk_slot()) {
        // As captureGameLocked: the disks flushed, then copied.
        kegs_machine_flush_all();
        if (copy_file(disk_name(0), disk_name(1))) return 6;
        if (s_kind == GAME && copy_file(system_name(0), system_name(1))) return 6;
    }

    struct timespec t0, t1;
    clock_gettime(CLOCK_MONOTONIC, &t0);
    int saved = kegs_state_save(STATE);
    clock_gettime(CLOCK_MONOTONIC, &t1);
    CHECK(saved == 0, "save (%s)", saved ? kegs_state_error() : "no error");
    if (saved) return 1;
    double ms = (t1.tv_sec - t0.tv_sec) * 1e3 + (t1.tv_nsec - t0.tv_nsec) / 1e6;
    fprintf(s_out, "      %ld KB for %u KB of RAM, %.0f ms\n", file_size(STATE) / 1024,
            (g_mem_size_total + 128 * 1024) / 1024, ms);

    play_script("original.txt");
    kegs_dump_state("original.bin");
    return 0;
}

// ---- the copy, in a new process ----

static unsigned long long machine_crc(void) {
    unsigned long long c = crc32(0, g_memory_ptr, g_mem_size_total);
    c = crc32(c, g_slow_memory_ptr, 128 * 1024);
    c = crc32(c, (const byte *)&engine, sizeof engine);
    c = crc32(c, (const byte *)&g_c068_statereg, sizeof g_c068_statereg);
    return c ^ (g_cur_dfcyc << 32);
}

static int write_bytes(const char *path, const byte *p, size_t n) {
    FILE *f = fopen(path, "wb");
    if (!f) return -1;
    size_t put = fwrite(p, 1, n, f);
    fclose(f);
    return put == n ? 0 : -1;
}

// [path] made from the good save by [change]; loading it must fail with
// a message containing [want] and change nothing.
static void refused(const byte *good, size_t len, const char *what, const char *want,
                    void (*change)(byte *p, size_t *len)) {
    byte *p = malloc(len);
    memcpy(p, good, len);
    size_t n = len;
    change(p, &n);
    write_bytes("bad.kgs", p, n);
    free(p);
    unsigned long long before = machine_crc();
    int ret = kegs_state_load("bad.kgs");
    CHECK(ret != 0 && strstr(kegs_state_error(), want) && machine_crc() == before,
          "%s: refused (\"%s\"), machine untouched", what, kegs_state_error());
}

// The header (kegs_state.c): magic[8] format kegs[8] rom_version rom_crc
// ram_size sections body_crc (40 bytes), then the sections, each starting
// with its 4-letter tag.
static void cut_short(byte *p, size_t *len) { (void)p; *len -= 1000; }
static void damage(byte *p, size_t *len) { p[*len / 2] ^= 0x55; }
static void damage_tag(byte *p, size_t *len) { (void)len; p[40] ^= 0x20; }
static void other_rom(byte *p, size_t *len) { (void)len; p[20] = 1; }
static void other_crc(byte *p, size_t *len) { (void)len; p[24] ^= 1; }
static void other_ram(byte *p, size_t *len) { (void)len; p[30] ^= 0x10; }
static void not_a_save(byte *p, size_t *len) { (void)len; memcpy(p, "PNG\r\n", 5); }

// Text page 1 as the screen shows it (bank E0, shadowed).
static int screen_contains(const char *want) {
    static const int rows[24] = {
        0x400,0x480,0x500,0x580,0x600,0x680,0x700,0x780,
        0x428,0x4a8,0x528,0x5a8,0x628,0x6a8,0x728,0x7a8,
        0x450,0x4d0,0x550,0x5d0,0x650,0x6d0,0x750,0x7d0 };
    for (int r = 0; r < 24; r++) {
        char line[41];
        for (int c = 0; c < 40; c++) {
            int ch = g_slow_memory_ptr[rows[r] + c] & 0x7f;
            line[c] = (ch < 0x20) ? (char)(ch + 0x40) : (char)ch;
        }
        line[40] = 0;
        if (strstr(line, want)) return 1;
    }
    return 0;
}

// After the script: a save taken while loading finished loading.
static void check_loaded(void) {
    if (s_kind == LOAD35 || s_kind == HD) {
        CHECK((g_cur_a2_stat & ALL_STAT_SUPER_HIRES) && !kegs_machine_drive_light(5, 0).light,
              "GS/OS finished booting after the load (super hi-res, drive off)");
    } else if (s_kind == LOAD525) {
        CHECK(screen_contains("DOS VERSION 3.3"), "DOS 3.3 finished booting after the load");
    } else if (s_kind == WRITE525) {
        CHECK(screen_contains("10  PRINT \"SAVED MID-WRITE\"") && !screen_contains("ERROR"),
              "the program SAVEd across the load loads back from the disk");
    }
}

static int copy(const char *rom) {
    if (start(rom)) return 4;
    if (disk_slot()) {
        // As launchBookmarkLocked: a fresh machine with the save's disk
        // copy in the drive, and the load before its first frame.
        new_machine(rom, 1);
        kegs_machine_set_speed_percent(script_speed());
        int loaded = kegs_state_load(STATE);
        CHECK(loaded == 0, "load in a new process (%s)", loaded ? kegs_state_error() : "no error");
        if (loaded) return 1;
        play_script("copy.txt");
        kegs_dump_state("copy.bin");
        check_loaded();
        return 0;
    }
    if (s_kind == SOUND) {
        mockingboard_machine(rom);
        int loaded = kegs_state_load(STATE);
        CHECK(loaded == 0, "load in a new process (%s)", loaded ? kegs_state_error() : "no error");
        if (loaded) return 1;
        play_script("copy.txt");
        kegs_dump_state("copy.bin");
        return 0;
    }
    run(30);                                    // a fresh machine, already running

    FILE *f = fopen(STATE, "rb");
    long len = file_size(STATE);
    byte *good = malloc((size_t)len);
    if (!f || fread(good, 1, (size_t)len, f) != (size_t)len) return 5;
    fclose(f);
    refused(good, (size_t)len, "cut short", "damaged", cut_short);
    refused(good, (size_t)len, "damaged in the RAM", "damaged", damage);
    refused(good, (size_t)len, "damaged in a section's tag", "damaged", damage_tag);
    refused(good, (size_t)len, "from ROM 01", "ROM 01", other_rom);
    refused(good, (size_t)len, "from another ROM 03", "another ROM", other_crc);
    refused(good, (size_t)len, "another RAM size", "KB of RAM", other_ram);
    refused(good, (size_t)len, "not a save state", "isn't an Apple IIgs save", not_a_save);
    free(good);

    int loaded = kegs_state_load(STATE);
    CHECK(loaded == 0, "load in a new process (%s)", loaded ? kegs_state_error() : "no error");
    if (loaded) return 1;
    play_script("copy.txt");
    kegs_dump_state("copy.bin");
    return 0;
}

// ---- the check ----

static int compare(void) {
    FILE *a = fopen("original.txt", "r"), *b = fopen("copy.txt", "r");
    if (!a || !b) return -1;
    char la[64], lb[64], first[64] = "";
    int frame = 0, differs = -1, distinct = 0, heard = 0;
    while (fgets(la, sizeof la, a) && fgets(lb, sizeof lb, b)) {
        heard += la[strlen(la) - 2] == '1';
        // write525: the picture only. The track DOS wrote is laid out a
        // little differently in memory than the same track made again from
        // the disk image, so later reads come some microseconds apart: the
        // silence is handed over in other chunks. (Tried: with the
        // original's disk put in again before the save, all of it matches.)
        if (s_kind == WRITE525) la[16] = lb[16] = 0;
        if (differs < 0 && strcmp(la, lb)) differs = frame;
        if (strcmp(la, first)) distinct++;
        strcpy(first, la);
        frame++;
    }
    fclose(a);
    fclose(b);
    CHECK(frame == script_frames(), "both runs played %d frames", frame);
    // The script changes the screen, so a frozen or black machine can't pass.
    CHECK(distinct > 20, "the screen or sound changed %d times in the script", distinct);
    if (s_kind == SOUND) {
        CHECK(heard > script_frames() / 2, "sound in %d of %d frames", heard, script_frames());
    }
    CHECK(differs < 0, "every frame after the load matches the original%s",
          differs < 0 ? "" : " (see below)");
    if (differs >= 0) {
        fprintf(s_out, "      first different frame: %d of %d\n"
                       "      tools/kegs-spike/kegs_state_diff.py <this binary> original.bin copy.bin\n",
                differs, script_frames());
    }
    return differs;
}

static int spawn(const char *self, const char *mode, const char *scenario, const char *rom,
                 const char *disk) {
    pid_t pid = fork();
    if (pid == 0) {
        execl(self, self, mode, scenario, rom, disk, (char *)NULL);
        _exit(127);
    }
    int status = 0;
    if (pid < 0 || waitpid(pid, &status, 0) < 0) return -1;
    return WIFEXITED(status) ? WEXITSTATUS(status) : -1;
}

static int kind_named(const char *name) {
    for (int k = 0; k < (int)(sizeof s_names / sizeof s_names[0]); k++) {
        if (!strcmp(name, s_names[k])) return k;
    }
    return -1;
}

// One scenario, in its own folder under the scratch dir. Each run is a
// process of its own: the copy starts from nothing, as the app does after
// Android closes it.
static void scenario(const char *self, int kind, const char *rom, const char *disk) {
    const char *name = s_names[kind];
    s_kind = kind;
    if (!disk[0]) {
        fprintf(s_out, "skip  %s: its disk isn't there (see kegs/CMakeLists.txt)\n", name);
        return;
    }
    fprintf(s_out, "-- %s\n", name);
    mkdir(name, 0777);
    if (chdir(name)) {
        CHECK(0, "%s: scratch folder", name);
        return;
    }
    int ret = spawn(self, "original", name, rom, disk);
    CHECK(ret == 0, "the original ran and saved (exit %d)", ret);
    if (ret == 0) {
        ret = spawn(self, "copy", name, rom, disk);
        CHECK(ret == 0, "the copy loaded and ran (exit %d)", ret);
    }
    if (ret == 0) compare();
    if (chdir("..")) s_fail++;
}

int main(int argc, char **argv) {
    s_out = fdopen(dup(1), "w");
    setvbuf(s_out, NULL, _IONBF, 0);

    // The two runs: "kegs_state_test original|copy <scenario> <rom> <disk>",
    // in the scenario's folder.
    if (argc == 5 && (!strcmp(argv[1], "original") || !strcmp(argv[1], "copy"))) {
        int orig = !strcmp(argv[1], "original");
        s_kind = kind_named(argv[2]);
        if (s_kind < 0) return 2;
        // game's disk argument: "<game>|<GS/OS>".
        char *bar = strchr(argv[4], '|');
        if (bar) {
            *bar = 0;
            snprintf(s_gsos, sizeof s_gsos, "%s", bar + 1);
        }
        freopen(orig ? "original.log" : "copy.log", "w", stdout);
        int ret = orig ? original(argv[3], argv[4]) : copy(argv[3]);
        return ret ? ret : (s_fail ? 1 : 0);
    }
    if (argc < 3 || argc > 6) {
        fprintf(stderr, "usage: %s <rom03> <scratch dir> [GS/OS 6.0.1 disk] [DOS 3.3 disk] "
                "[IIgs game disk]\n", argv[0]);
        return 2;
    }
    if (access(argv[1], R_OK)) {
        printf("skipped: no IIgs ROM at \"%s\" (set KEGS_TEST_ROM03)\n", argv[1]);
        return SKIP;
    }
    char self[1024], rom[1024], gsos[1024] = "", dos[1024] = "", game[1024] = "";
    ssize_t n = readlink("/proc/self/exe", self, sizeof self - 1);
    if (n <= 0 || !realpath(argv[1], rom)) return 2;
    if (argc >= 4 && !realpath(argv[3], gsos)) gsos[0] = 0;
    if (argc >= 5 && !realpath(argv[4], dos)) dos[0] = 0;
    if (argc >= 6 && !realpath(argv[5], game)) game[0] = 0;
    if (chdir(argv[2])) return 2;
    self[n] = 0;

    scenario(self, BASIC, rom, "-");
    scenario(self, DESKTOP, rom, gsos);
    scenario(self, LOAD35, rom, gsos);
    scenario(self, LOAD525, rom, dos);
    scenario(self, WRITE525, rom, dos);
    scenario(self, SOUND, rom, "-");
    scenario(self, HD, rom, gsos);
    char game_and_gsos[2100] = "";
    if (game[0] && gsos[0]) snprintf(game_and_gsos, sizeof game_and_gsos, "%s|%s", game, gsos);
    scenario(self, GAME, rom, game_and_gsos);
    fprintf(s_out, s_fail ? "%d FAILED\n" : "all passed\n", s_fail);
    return s_fail ? 1 : 0;
}
