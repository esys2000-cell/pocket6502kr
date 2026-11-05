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
//
// Also: a save that is damaged, cut short, from another ROM or another
// RAM size is refused with a reason, and leaves the machine as it was.
//
// Usage: kegs_state_test <rom03> <scratch dir> [GS/OS 6.0.1 disk]
// Exits 77 (ctest: skipped) without the ROM; without the disk, desktop
// is skipped.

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

static int s_desktop;        // which scenario this process runs

static void play_script(const char *path) {
    FILE *f = fopen(path, "w");
    for (int i = 0; i < SCRIPT_FRAMES; i++) {
        if (s_desktop) desktop_input(i);
        else basic_input(i);
        kegs_machine_frame();
        fprintf(f, "%016llx\n", screen_hash());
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

#define DESK_DISK "desk.po"     // the disk the original runs on
#define SAVED_DISK "saved.po"   // its copy at the save, as SaveStateDisks keeps
#define BOOT_FRAMES 6000        // at 8 MHz; GS/OS takes about 1000

extern int g_cur_a2_stat;

// GS/OS from 3.5" drive 1 at 8 MHz, until the Finder sits still with the
// drive off; then the stock 2.8 MHz for a second before the save, and the
// disk copied as the app does (flushed first).
static int desktop_setup(const char *rom, const char *gsos) {
    if (copy_file(gsos, DESK_DISK)) return 6;
    kegs_machine_set_startup_slot(5);
    kegs_machine_new(rom, DESK_DISK, 5, NULL, 0);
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
    kegs_machine_flush_all();
    if (copy_file(DESK_DISK, SAVED_DISK)) return 6;
    return 0;
}

static int original(const char *rom, const char *gsos) {
    if (start(rom)) return 4;
    int ret = s_desktop ? desktop_setup(rom, gsos) : basic_setup();
    if (ret) return ret;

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
// ram_size sections, then the sections.
static void cut_short(byte *p, size_t *len) { (void)p; *len -= 1000; }
static void damage(byte *p, size_t *len) { p[*len / 2] ^= 0x55; }
static void other_rom(byte *p, size_t *len) { (void)len; p[20] = 1; }
static void other_crc(byte *p, size_t *len) { (void)len; p[24] ^= 1; }
static void other_ram(byte *p, size_t *len) { (void)len; p[30] ^= 0x10; }
static void not_a_save(byte *p, size_t *len) { (void)len; memcpy(p, "PNG\r\n", 5); }

static int copy(const char *rom) {
    if (start(rom)) return 4;
    if (s_desktop) {
        // As launchBookmarkLocked: a fresh machine with the save's disk
        // copy in the drive, and the load before its first frame.
        kegs_machine_set_startup_slot(5);
        kegs_machine_new(rom, SAVED_DISK, 5, NULL, 0);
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
    char la[32], lb[32], first[32] = "";
    int frame = 0, differs = -1, distinct = 0;
    while (fgets(la, sizeof la, a) && fgets(lb, sizeof lb, b)) {
        if (differs < 0 && strcmp(la, lb)) differs = frame;
        if (strcmp(la, first)) distinct++;
        strcpy(first, la);
        frame++;
    }
    fclose(a);
    fclose(b);
    CHECK(frame == SCRIPT_FRAMES, "both runs played %d frames", frame);
    // The script changes the screen, so a frozen or black machine can't pass.
    CHECK(distinct > 20, "the screen changed %d times in the script", distinct);
    CHECK(differs < 0, "every frame after the load matches the original%s",
          differs < 0 ? "" : " (see below)");
    if (differs >= 0) {
        fprintf(s_out, "      first different frame: %d of %d\n"
                       "      tools/kegs-spike/kegs_state_diff.py <this binary> original.bin copy.bin\n",
                differs, SCRIPT_FRAMES);
    }
    return differs;
}

static int spawn(const char *self, const char *mode, const char *scenario, const char *rom,
                 const char *gsos) {
    pid_t pid = fork();
    if (pid == 0) {
        execl(self, self, mode, scenario, rom, gsos, (char *)NULL);
        _exit(127);
    }
    int status = 0;
    if (pid < 0 || waitpid(pid, &status, 0) < 0) return -1;
    return WIFEXITED(status) ? WEXITSTATUS(status) : -1;
}

// One scenario, in its own folder under the scratch dir. Each run is a
// process of its own: the copy starts from nothing, as the app does after
// Android closes it.
static void scenario(const char *self, const char *name, const char *rom, const char *gsos) {
    fprintf(s_out, "-- %s\n", name);
    mkdir(name, 0777);
    if (chdir(name)) {
        CHECK(0, "%s: scratch folder", name);
        return;
    }
    int ret = spawn(self, "original", name, rom, gsos);
    CHECK(ret == 0, "the original ran and saved (exit %d)", ret);
    if (ret == 0) {
        ret = spawn(self, "copy", name, rom, gsos);
        CHECK(ret == 0, "the copy loaded and ran (exit %d)", ret);
    }
    if (ret == 0) compare();
    if (chdir("..")) s_fail++;
}

int main(int argc, char **argv) {
    s_out = fdopen(dup(1), "w");
    setvbuf(s_out, NULL, _IONBF, 0);

    // The two runs: "kegs_state_test original|copy <scenario> <rom> <gsos>",
    // in the scenario's folder.
    if (argc == 5 && (!strcmp(argv[1], "original") || !strcmp(argv[1], "copy"))) {
        int orig = !strcmp(argv[1], "original");
        s_desktop = !strcmp(argv[2], "desktop");
        freopen(orig ? "original.log" : "copy.log", "w", stdout);
        int ret = orig ? original(argv[3], argv[4]) : copy(argv[3]);
        return ret ? ret : (s_fail ? 1 : 0);
    }
    if (argc != 3 && argc != 4) {
        fprintf(stderr, "usage: %s <rom03> <scratch dir> [GS/OS 6.0.1 disk]\n", argv[0]);
        return 2;
    }
    if (access(argv[1], R_OK)) {
        printf("skipped: no IIgs ROM at \"%s\" (set KEGS_TEST_ROM03)\n", argv[1]);
        return SKIP;
    }
    char self[1024], rom[1024], gsos[1024] = "";
    ssize_t n = readlink("/proc/self/exe", self, sizeof self - 1);
    if (n <= 0 || !realpath(argv[1], rom)) return 2;
    if (argc == 4 && !realpath(argv[3], gsos)) gsos[0] = 0;
    if (chdir(argv[2])) return 2;
    self[n] = 0;

    scenario(self, "basic", rom, "-");
    if (gsos[0]) scenario(self, "desktop", rom, gsos);
    else fprintf(s_out, "skip  desktop: no GS/OS disk (set KEGS_TEST_DISK)\n");
    fprintf(s_out, s_fail ? "%d FAILED\n" : "all passed\n", s_fail);
    return s_fail ? 1 : 0;
}
