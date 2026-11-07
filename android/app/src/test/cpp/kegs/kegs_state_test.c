// Does a IIgs save state bring the whole machine back? (KEGS_SAVE_STATES.md
// section 6.)
//
// Each scenario has an original and a copy, each a process of its own.
// The original starts as the app does, gets somewhere, saves, then plays
// a script of input for the next frames, hashing each frame. The copy
// starts a fresh machine as the app does (the save's disk copies in its
// drives) and loads the save before its first frame, or into a machine
// already running (load_into_running), and plays the same script. Every frame must match: a missed field shows as the first frame
// that differs, and the two dumps (kegs_dump.c) say where.
//
// Each frame's line in original.txt / copy.txt: the picture's hash, the
// hash of the sound made during it (what the app's audio would play), and
// 1 if that was a sound rather than silence.
//
// The scenarios are s_scenarios, below. basic also checks that a save
// that is damaged, cut short, from another ROM or another RAM size is
// refused with a reason, and leaves the machine as it was.
//
// Usage: kegs_state_test <rom03> <scratch dir> [GS/OS 6.0.1 disk] [DOS 3.3 disk]
//                        [IIgs game disk]
// Exits 77 (ctest: skipped) without the ROM; a scenario whose disks aren't
// there is skipped.

#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>
#include <sys/wait.h>
#include <time.h>
#include <unistd.h>
#include <zlib.h>
#include "android_sound_driver.h"
#include "kegs_dump.h"
#include "kegs_globals.h"
#include "kegs_machine.h"
#include "kegs_state.h"
#include "kegs_test_util.h"

#define STATE "state.kgs"

// ---- the scenarios ----

// The disks from the command line, by what they are.
typedef enum { NO_DISK, GSOS_DISK, DOS_DISK, GAME_DISK, NUM_DISKS } DiskArg;

typedef struct {
    const char *name;
    DiskArg disk;               // in drive 1 of [slot] (drive 2 with_gsos)
    int slot;                   // 0: none; the machine starts with no disk
    const char *ext;            // the disk's (KEGS reads .dsk as DOS order)
    int with_gsos;              // GS/OS in drive 1, as the app starts a game that needs it
    int mockingboard;
    int copy_flips_mockingboard; // the copy's machine starts with the other Mockingboard setting
    int (*setup)(void);         // gets the original where it saves: 0, or an exit code
    void (*input)(int frame);   // the script's input, before each of its frames
    int frames;                 // the script's
    int speed;                  // percent, the script's
    int compare_sound;          // sound as well as the picture, sample for sample
    int expect_sound;           // sound in most of the script's frames
    int refusals;               // the copy first checks damaged saves are refused
    int load_into_running;      // the copy's machine runs (makes its own sound) before the load
    void (*after)(void);        // checks on the copy, after the script
} Scenario;

static const Scenario *s_sc;    // which scenario this process runs
static const char *s_rom;
static const char *s_disks[NUM_DISKS];

// The scenario's disks: the original's ("desk"), and their copies taken
// at the save ("saved"), as SaveStateDisks keeps them.
static void disk_name(char *out, size_t n, int saved) {
    snprintf(out, n, "%s%s", saved ? "saved" : "desk", s_sc->ext);
}

static const char *system_name(int saved) {
    return saved ? "saved-sys.po" : "desk-sys.po";
}

// ---- running the machine ----

// Both runs start KEGS the same way: an empty config.kegs (fresh battery
// RAM) and the app's start (jni_kegs.c).
static int start(void) {
    FILE *f = fopen("config.kegs", "w");
    if (!f) return -1;
    fclose(f);
    if (kegs_machine_start("config.kegs", s_rom)) return -1;
    kegs_machine_new(s_rom, NULL, 0, NULL, 0);
    kegs_machine_set_speed_percent(100);
    return 0;
}

// The scenario's machine, as the app starts it: the Mockingboard is in
// battery RAM, read at power on, so set before a new machine (as SYS >
// AUDIO > MOCKINGBOARD does); the disks as BOOT puts them in.
static void scenario_machine(int saved) {
    int flipped = saved && s_sc->copy_flips_mockingboard;
    int mockingboard = s_sc->mockingboard != flipped;
    if (mockingboard || flipped) {
        // The ROM sets battery RAM up in its first frames; the app's
        // config.kegs keeps it from then on.
        test_run(30);
        kegs_machine_set_mockingboard(mockingboard);
    }
    if (!s_sc->slot) {
        if (mockingboard || flipped) kegs_machine_new(s_rom, NULL, 0, NULL, 0);
        return;
    }
    char disk[32];
    disk_name(disk, sizeof disk, saved);
    kegs_machine_set_startup_slot(s_sc->slot);
    if (s_sc->with_gsos) kegs_machine_new(s_rom, system_name(saved), 5, disk, 5);
    else kegs_machine_new(s_rom, disk, s_sc->slot, NULL, 0);
}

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
    for (int i = 0; i < s_sc->frames; i++) {
        if (s_sc->input) s_sc->input(i);
        test_frame();
        unsigned long long sh = sound_hash(&heard);
        fprintf(f, "%016llx %016llx %d\n", test_frame_hash(), sh, heard);
    }
    fclose(f);
}

// Runs until at least [frames] in with the drive's light on: part way
// through loading.
static int run_to_loading(int frames, int limit) {
    int frame = 0;
    for (; frame < limit; frame++) {
        if (frame >= frames && kegs_machine_drive_light(s_sc->slot, 0).light) break;
        test_frame();
    }
    int lit = kegs_machine_drive_light(s_sc->slot, 0).light != 0;
    CHECK(lit, "saved while loading: drive light on, %d frames after power on", frame);
    return lit ? 0 : 1;
}

// ---- basic: Ctrl-Reset into BASIC, a program running; keys, low-res ----

static int basic_setup(void) {
    test_run(600);                              // no disk: Check startup device!
    kegs_machine_ctrl_reset(0);
    test_run(120);                              // BASIC
    test_type("10 I = I + 1: PRINT I;\" \";: GOTO 10\rRUN\r");
    test_run(120);
    return 0;
}

// The program runs on, Ctrl-C stops it, BASIC prints, then a low-res
// picture and a mode switch back to text.
static void basic_input(int i) {
    if (i == 60) kegs_machine_type(3);          // Ctrl-C
    if (i == 80) test_type("PRINT I*2\r");
    if (i == 120) test_type("GR:COLOR=9:VLIN 0,39 AT 20\r");
    if (i == 180) test_type("TEXT:LIST\r");
}

// ---- desktop: GS/OS 6.0.1 at the Finder; the mouse opens a menu ----

#define BOOT_FRAMES 6000        // at 8 MHz; GS/OS takes about 1000

// At 8 MHz until the Finder sits still with the drive off; then the stock
// 2.8 MHz for a second before the save.
static int desktop_setup(void) {
    kegs_machine_set_speed_percent(KEGS_MAX_SPEED_PERCENT);
    unsigned long long last = 0;
    int still = 0, frame = 0;
    for (; frame < BOOT_FRAMES && still < 300; frame++) {
        test_frame();
        unsigned long long h = test_frame_hash();
        int shr = (g_cur_a2_stat & ALL_STAT_SUPER_HIRES) != 0;
        int idle = kegs_machine_drive_light(5, 0).light == 0;
        still = (shr && idle && h == last) ? still + 1 : 0;
        last = h;
    }
    CHECK(still >= 300, "GS/OS reached a still desktop (%d frames at 8 MHz)", frame);
    if (still < 300) return 1;
    kegs_machine_set_speed_percent(100);
    test_run(60);
    return 0;
}

// The pointer wanders, goes to the menu bar, holds the button down on Edit
// (its menu opens) and moves down it, lets go, wanders on. Moves are
// touchpad pixels (640x400), as the app's pad gives them.
static void desktop_input(int i) {
    if (i == 5) kegs_machine_pad_sync();
    if (i >= 10 && i < 60) kegs_machine_pad(6, 3, 0);
    if (i >= 60 && i < 100) kegs_machine_pad(-8, -10, 0);   // to the top-left corner
    if (i >= 100 && i < 105) kegs_machine_pad(17, 3, 0);    // onto Edit
    if (i >= 110 && i < 160) kegs_machine_pad(0, 0, 1);
    if (i >= 120 && i < 150) kegs_machine_pad(0, 2, 1);     // down its menu
    if (i == 160) kegs_machine_pad(0, 0, 0);
    if (i >= 170 && i < 230) kegs_machine_pad(4, 4, 0);
}

// ---- load35, load525, hd: saved part way through booting ----

static int load35_setup(void) {
    kegs_machine_set_speed_percent(KEGS_MAX_SPEED_PERCENT);
    return run_to_loading(400, 900);
}

static int load525_setup(void) {
    return run_to_loading(70, 400);
}

// Slot 7 has no drive light: saved at a set frame, part way through the
// boot (it takes about 900 at 8 MHz).
static int hd_setup(void) {
    kegs_machine_set_speed_percent(KEGS_MAX_SPEED_PERCENT);
    test_run(300);
    return 0;
}

static void gsos_booted(void) {
    CHECK((g_cur_a2_stat & ALL_STAT_SUPER_HIRES) && !kegs_machine_drive_light(5, 0).light,
          "GS/OS finished booting after the load (super hi-res, drive off)");
}

static void dos_booted(void) {
    CHECK(test_screen_contains("DOS VERSION 3.3"), "DOS 3.3 finished booting after the load");
}

// ---- write525: saved while DOS 3.3 writes a sector ----

// A program typed and SAVEd; the save is asked for at the end of a frame
// with the IWM writing (DOS writes a sector in under a frame).
static int write525_setup(void) {
    test_run(600);
    test_type("10 PRINT \"SAVED MID-WRITE\"\rSAVE T\r");
    int frame = 0;
    for (; frame < 600 && !g_iwm.num_active_writes; frame++) test_frame();
    CHECK(g_iwm.num_active_writes > 0, "saved mid-write: a write under way, %d frames after SAVE",
          frame);
    return g_iwm.num_active_writes > 0 ? 0 : 1;
}

// Once the SAVE is done, the program is wiped, loaded back from the disk
// and listed.
static void write525_input(int i) {
    if (i == 300) test_type("NEW\rLOAD T\rLIST\r");
}

static void write525_loads_back(void) {
    CHECK(test_screen_contains("10  PRINT \"SAVED MID-WRITE\"") && !test_screen_contains("ERROR"),
          "the program SAVEd across the load loads back from the disk");
}

// ---- sound: the Ensoniq, a Mockingboard and the speaker, all playing ----

// The Ensoniq: a square wave in its RAM (bytes of 64 and 192: 0 would stop
// it), then oscillator 0's frequency, volume, wave and size, running. The
// Mockingboard (slot 4, pair 0's 6522 at $C400): both ports out, the AY
// reset, then tone A on at full volume. Then the speaker, as fast as BASIC
// clicks it.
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

static int sound_setup(void) {
    CHECK(kegs_machine_mockingboard() == 1, "Mockingboard in slot 4");
    test_run(600);
    kegs_machine_ctrl_reset(0);
    test_run(120);
    // Pasted, as INPUT > PASTE does: typed all at once, BASIC drops keys.
    for (size_t i = 0; i < sizeof s_sound_program / sizeof s_sound_program[0]; i++) {
        const char *line = s_sound_program[i];
        kegs_machine_paste((const unsigned char *)line, (int)strlen(line));
        for (int f = 0; f < 600 && kegs_machine_paste_remaining(); f++) test_frame();
        test_run(10);
    }
    test_type("RUN\r");
    test_run(240);
    return 0;
}

// The speaker loop stops (Ctrl-C), then the Ensoniq's volume changes and
// the Mockingboard's tone goes off.
static void sound_input(int i) {
    if (i == 100) kegs_machine_type(3);
    if (i == 140) test_type("POKE 49214,64:POKE 49213,60\r");
    if (i == 190) test_type("POKE 50177,8:POKE 50176,7:POKE 50176,4:POKE 50177,0:POKE 50176,6\r");
}

// A save loaded into a machine with the other Mockingboard setting: the
// game keeps the Mockingboard it was saved with (the frames match), and
// the setting (SYS > AUDIO, the next power-on) follows it.
static void mockingboard_follows_save(void) {
    extern word32 g_c02d_int_crom;
    extern byte *g_bram_ptr;
    CHECK(kegs_machine_mockingboard() == s_sc->mockingboard,
          "after the load the Mockingboard setting is the save's (%s; $C02D %02x, battery RAM slot 4 %02x)",
          s_sc->mockingboard ? "on" : "off", g_c02d_int_crom, g_bram_ptr[0x24]);
}

// ---- game: a IIgs program from a game disk, from the Finder ----

#define GAME_BOOT_FRAMES 1600   // at 8 MHz: the Finder, the game's disk open
#define GAME_START_FRAMES 1200  // at 8 MHz: 1942 loads, super hi-res

// KEGS's pointer (adb.c) to x,y in the Apple area of the frame, in ten
// moves, then two clicks.
static void double_click(int x, int y) {
    for (int i = 1; i <= 10; i++) {
        adb_update_mouse(&g_mainwin_kimage, x * i / 10, y * i / 10, 0, 1);
        test_run(1);
    }
    test_run(5);
    for (int c = 0; c < 2; c++) {
        adb_update_mouse(&g_mainwin_kimage, x, y, 1, 1);
        test_run(3);
        adb_update_mouse(&g_mainwin_kimage, x, y, 0, 1);
        test_run(3);
    }
}

// The Finder opens the game's disk: double-click 1942's program icon (the
// blue one, at that frame pixel), as kegs_script does. Super hi-res, its
// own palettes.
static int game_setup(void) {
    kegs_machine_set_speed_percent(KEGS_MAX_SPEED_PERCENT);
    test_run(GAME_BOOT_FRAMES);
    double_click(365 - BASE_MARGIN_LEFT, 272 - BASE_MARGIN_TOP);
    test_run(GAME_START_FRAMES);
    return 0;
}

// ---- the table ----

#define SCRIPT_FRAMES 240       // played after the save, in both runs
#define LOAD_FRAMES 1500        // at 8 MHz: GS/OS boots on to the Finder
#define DISK_FRAMES 600

static const Scenario s_scenarios[] = {
    { .name = "basic", .setup = basic_setup, .input = basic_input, .frames = SCRIPT_FRAMES,
      .speed = 100, .compare_sound = 1, .refusals = 1, .load_into_running = 1 },
    { .name = "desktop", .disk = GSOS_DISK, .slot = 5, .ext = ".po", .setup = desktop_setup,
      .input = desktop_input, .frames = SCRIPT_FRAMES, .speed = 100, .compare_sound = 1 },
    { .name = "load35", .disk = GSOS_DISK, .slot = 5, .ext = ".po", .setup = load35_setup,
      .frames = LOAD_FRAMES, .speed = KEGS_MAX_SPEED_PERCENT, .compare_sound = 1,
      .after = gsos_booted },
    { .name = "load525", .disk = DOS_DISK, .slot = 6, .ext = ".dsk", .setup = load525_setup,
      .frames = DISK_FRAMES, .speed = 100, .compare_sound = 1, .after = dos_booted },
    // The picture only. The track DOS wrote is laid out a little
    // differently in memory than the same track made again from the disk
    // image, so later reads come some microseconds apart: the silence is
    // handed over in other chunks. (Tried: with the original's disk put in
    // again before the save, all of it matches.)
    { .name = "write525", .disk = DOS_DISK, .slot = 6, .ext = ".dsk", .setup = write525_setup,
      .input = write525_input, .frames = DISK_FRAMES, .speed = 100,
      .after = write525_loads_back },
    { .name = "sound", .mockingboard = 1, .setup = sound_setup, .input = sound_input,
      .frames = SCRIPT_FRAMES, .speed = 100, .compare_sound = 1, .expect_sound = 1,
      .load_into_running = 1 },
    { .name = "sound-into-off", .mockingboard = 1, .copy_flips_mockingboard = 1, .setup = sound_setup,
      .input = sound_input, .frames = SCRIPT_FRAMES, .speed = 100, .compare_sound = 1, .expect_sound = 1,
      .after = mockingboard_follows_save },
    { .name = "basic-into-on", .copy_flips_mockingboard = 1, .setup = basic_setup, .input = basic_input,
      .frames = SCRIPT_FRAMES, .speed = 100, .compare_sound = 1, .after = mockingboard_follows_save },
    { .name = "hd", .disk = GSOS_DISK, .slot = 7, .ext = ".po", .setup = hd_setup,
      .frames = LOAD_FRAMES, .speed = KEGS_MAX_SPEED_PERCENT, .compare_sound = 1,
      .after = gsos_booted },
    { .name = "game", .disk = GAME_DISK, .slot = 5, .ext = ".2mg", .with_gsos = 1,
      .setup = game_setup, .frames = DISK_FRAMES, .speed = 100, .compare_sound = 1 },
};

#define NUM_SCENARIOS ((int)(sizeof s_scenarios / sizeof s_scenarios[0]))

// ---- the original ----

static int original(void) {
    if (start()) return 4;
    char desk[32];
    disk_name(desk, sizeof desk, 0);
    if (s_sc->slot && test_copy_file(s_disks[s_sc->disk], desk)) return 6;
    if (s_sc->with_gsos && test_copy_file(s_disks[GSOS_DISK], system_name(0))) return 6;
    scenario_machine(0);
    int ret = s_sc->setup();
    if (ret) return ret;
    kegs_machine_set_speed_percent(s_sc->speed);
    if (s_sc->slot) {
        // As captureGameLocked (nativeFlushDisks): a write under way
        // finished, the disks flushed, then copied.
        test_finish_disk_write();
        kegs_machine_flush_all();
        char saved[32];
        disk_name(saved, sizeof saved, 1);
        if (test_copy_file(desk, saved)) return 6;
        if (s_sc->with_gsos && test_copy_file(system_name(0), system_name(1))) return 6;
    }

    struct timespec t0, t1;
    clock_gettime(CLOCK_MONOTONIC, &t0);
    int saved = kegs_state_save(STATE);
    clock_gettime(CLOCK_MONOTONIC, &t1);
    CHECK(saved == 0, "save (%s)", saved ? kegs_state_error() : "no error");
    if (saved) return 1;
    double ms = (t1.tv_sec - t0.tv_sec) * 1e3 + (t1.tv_nsec - t0.tv_nsec) / 1e6;
    fprintf(g_test_out, "      %ld KB for %u KB of RAM, %.0f ms\n", test_file_size(STATE) / 1024,
            (g_mem_size_total + 128 * 1024) / 1024, ms);

    // The audio counters (checked below) count from here: the frames before
    // never drained the ring, so it filled and dropped.
    {
        KegsAudioStats before;
        kegs_audio_take_stats(&before);
    }
    play_script("original.txt");
    kegs_dump_state("original.bin");
    {
        // The counters the app logs (jni_kegs.c log_audio_second), after a
        // script that drained the ring every frame, in 4096-frame reads
        // until each came back short: so some reads were short, none of
        // what KEGS made was dropped, and the ring is empty.
        KegsAudioStats a;
        kegs_audio_take_stats(&a);
        CHECK(a.reads > (unsigned)s_sc->frames && a.short_reads >= (unsigned)s_sc->frames &&
              a.dropped == 0 && a.fill == 0 && a.min_fill == 0,
              "audio counters: %u reads, %u short, %u dropped, fill %u",
              a.reads, a.short_reads, a.dropped, a.fill);
        kegs_audio_take_stats(&a);
        CHECK(a.reads == 0 && a.short_reads == 0 && a.missing == 0,
              "audio counters start again after each take");
    }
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

// The save made bad by [change]; loading it must fail with a message
// containing [want] and change nothing.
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
// The header says one section more than the file has (sections isn't
// covered by body_crc): the last read runs off the end of the file.
static void extra_section(byte *p, size_t *len) { (void)len; p[32] += 1; }

static int check_refusals(void) {
    long len = test_file_size(STATE);
    FILE *f = fopen(STATE, "rb");
    byte *good = len > 0 ? malloc((size_t)len) : NULL;
    int ok = f && good && fread(good, 1, (size_t)len, f) == (size_t)len;
    if (f) fclose(f);
    if (!ok) {
        free(good);
        return 5;
    }
    refused(good, (size_t)len, "cut short", "damaged", cut_short);
    refused(good, (size_t)len, "damaged in the RAM", "damaged", damage);
    refused(good, (size_t)len, "damaged in a section's tag", "damaged", damage_tag);
    refused(good, (size_t)len, "from ROM 01", "ROM 01", other_rom);
    refused(good, (size_t)len, "from another ROM 03", "another ROM", other_crc);
    refused(good, (size_t)len, "another RAM size", "KB of RAM", other_ram);
    refused(good, (size_t)len, "not a save state", "isn't an Apple IIgs save", not_a_save);
    refused(good, (size_t)len, "a section more than the file has", "damaged", extra_section);
    free(good);
    return 0;
}

static int copy(void) {
    if (start()) return 4;
    scenario_machine(1);
    kegs_machine_set_speed_percent(s_sc->speed);
    if (s_sc->load_into_running) test_run(30);
    if (s_sc->refusals) {
        int ret = check_refusals();
        if (ret) return ret;
    }
    int loaded = kegs_state_load(STATE);
    CHECK(loaded == 0, "load in a new process (%s)", loaded ? kegs_state_error() : "no error");
    if (loaded) return 1;
    play_script("copy.txt");
    kegs_dump_state("copy.bin");
    if (s_sc->after) s_sc->after();
    return 0;
}

// ---- the check ----

typedef struct {
    unsigned long long picture, sound;
    int heard;
} FrameLine;

static int read_line(FILE *f, FrameLine *l) {
    return fscanf(f, "%llx %llx %d", &l->picture, &l->sound, &l->heard) == 3;
}

static int compare(void) {
    FILE *a = fopen("original.txt", "r"), *b = fopen("copy.txt", "r");
    if (!a || !b) {
        if (a) fclose(a);
        if (b) fclose(b);
        CHECK(0, "both runs' frames are there");
        return -1;
    }
    FrameLine la, lb, last = { 0, 0, 0 };
    int frame = 0, differs = -1, distinct = 0, heard = 0;
    while (read_line(a, &la) && read_line(b, &lb)) {
        heard += la.heard;
        int same = la.picture == lb.picture && (!s_sc->compare_sound || la.sound == lb.sound);
        if (differs < 0 && !same) differs = frame;
        if (la.picture != last.picture || la.sound != last.sound) distinct++;
        last = la;
        frame++;
    }
    fclose(a);
    fclose(b);
    CHECK(frame == s_sc->frames, "both runs played %d frames", frame);
    // The script changes the screen, so a frozen or black machine can't pass.
    CHECK(distinct > 20, "the screen or sound changed %d times in the script", distinct);
    if (s_sc->expect_sound) {
        CHECK(heard > s_sc->frames / 2, "sound in %d of %d frames", heard, s_sc->frames);
    }
    CHECK(differs < 0, "every frame after the load matches the original%s%s",
          s_sc->compare_sound ? "" : " (the picture)", differs < 0 ? "" : " (see below)");
    if (differs >= 0) {
        fprintf(g_test_out, "      first different frame: %d of %d\n"
                "      tools/kegs-spike/kegs_state_diff.py <this binary> original.bin copy.bin\n",
                differs, s_sc->frames);
    }
    return differs;
}

// ---- the two processes ----

// "kegs_state_test original|copy <scenario> <rom> <GS/OS> <DOS> <game>",
// in the scenario's folder; a disk not there is "".
static int spawn(const char *self, const char *mode) {
    pid_t pid = fork();
    if (pid == 0) {
        execl(self, self, mode, s_sc->name, s_rom, s_disks[GSOS_DISK], s_disks[DOS_DISK],
              s_disks[GAME_DISK], (char *)NULL);
        _exit(127);
    }
    int status = 0;
    if (pid < 0 || waitpid(pid, &status, 0) < 0) return -1;
    return WIFEXITED(status) ? WEXITSTATUS(status) : -1;
}

static const Scenario *scenario_named(const char *name) {
    for (int i = 0; i < NUM_SCENARIOS; i++) {
        if (!strcmp(name, s_scenarios[i].name)) return &s_scenarios[i];
    }
    return NULL;
}

static int has_disks(const Scenario *sc) {
    return (sc->disk == NO_DISK || s_disks[sc->disk][0]) && (!sc->with_gsos || s_disks[GSOS_DISK][0]);
}

// One scenario, in its own folder under the scratch dir. Each run is a
// process of its own: the copy starts from nothing, as the app does after
// Android closes it.
static void run_scenario(const char *self, const Scenario *sc) {
    s_sc = sc;
    if (!has_disks(sc)) {
        fprintf(g_test_out, "skip  %s: its disks aren't there (see kegs/CMakeLists.txt)\n", sc->name);
        return;
    }
    fprintf(g_test_out, "-- %s\n", sc->name);
    mkdir(sc->name, 0777);
    if (chdir(sc->name)) {
        CHECK(0, "%s: scratch folder", sc->name);
        return;
    }
    int ret = spawn(self, "original");
    CHECK(ret == 0, "the original ran and saved (exit %d)", ret);
    if (ret == 0) {
        ret = spawn(self, "copy");
        CHECK(ret == 0, "the copy loaded and ran (exit %d)", ret);
    }
    if (ret == 0) compare();
    if (chdir("..")) g_test_failures++;
}

// The disk in argv[i], as a full path, or "".
static const char *disk_arg(int argc, char **argv, int i, char *buf) {
    buf[0] = 0;
    if (i < argc && argv[i][0] && !realpath(argv[i], buf)) buf[0] = 0;
    return buf;
}

int main(int argc, char **argv) {
    test_init();
    static char rom[1024], disks[NUM_DISKS][1024];
    s_disks[NO_DISK] = "";

    if (argc == 7 && (!strcmp(argv[1], "original") || !strcmp(argv[1], "copy"))) {
        int orig = !strcmp(argv[1], "original");
        s_sc = scenario_named(argv[2]);
        if (!s_sc) return 2;
        s_rom = argv[3];
        s_disks[GSOS_DISK] = argv[4];
        s_disks[DOS_DISK] = argv[5];
        s_disks[GAME_DISK] = argv[6];
        test_log_to(orig ? "original.log" : "copy.log");
        int ret = orig ? original() : copy();
        return ret ? ret : (g_test_failures ? 1 : 0);
    }
    if (argc < 3 || argc > 6) {
        fprintf(stderr, "usage: %s <rom03> <scratch dir> [GS/OS 6.0.1 disk] [DOS 3.3 disk] "
                "[IIgs game disk]\n", argv[0]);
        return 2;
    }
    if (access(argv[1], R_OK)) {
        printf("skipped: no IIgs ROM at \"%s\" (set KEGS_TEST_ROM03)\n", argv[1]);
        return TEST_SKIP;
    }
    char self[1024];
    ssize_t n = readlink("/proc/self/exe", self, sizeof self - 1);
    if (n <= 0 || !realpath(argv[1], rom)) return 2;
    self[n] = 0;
    s_rom = rom;
    s_disks[GSOS_DISK] = disk_arg(argc, argv, 3, disks[GSOS_DISK]);
    s_disks[DOS_DISK] = disk_arg(argc, argv, 4, disks[DOS_DISK]);
    s_disks[GAME_DISK] = disk_arg(argc, argv, 5, disks[GAME_DISK]);
    if (chdir(argv[2])) return 2;

    for (int i = 0; i < NUM_SCENARIOS; i++) run_scenario(self, &s_scenarios[i]);
    fprintf(g_test_out, g_test_failures ? "%d FAILED\n" : "all passed\n", g_test_failures);
    return g_test_failures ? 1 : 0;
}
