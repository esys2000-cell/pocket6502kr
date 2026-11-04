// Can one process start KEGS machine after machine?
//
// Pocket6502 starts a fresh machine for every game launch, but KEGS keeps
// all its state in globals and kegs_init() is written to run once. This
// starts KEGS as the app does (kegs_machine_start), boots a disk, then
// "launches" again and again in the same process, alternating ROM 03 and
// ROM 01. Launches 0-1 are warm-up (each ROM's first boot sets up battery
// RAM); every boot after must match launches 2-3 (screen hash at the same
// frame), and memory use should stay flat.
//
// Usage: kegs_relaunch <mode> <rom03> <rom01> <disk or -> [launches] [frames]
//   mode reset:  eject all, reload ROM, fresh RAM, insert disk, do_reset()
//                (kegs_machine_new, what the app does; run by ctest)
//   mode reinit: call kegs_init() again with a new config.kegs (spike
//                experiment, kept for comparison)
// Run from a scratch directory (it writes config.kegs there).
// Exits 77 (ctest: skipped) when the ROMs or the disk aren't there.

#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include "defc.h"
#include "kegs_machine.h"

extern Kimage g_mainwin_kimage;
extern int g_rom_version;
extern int g_halt_sim;
extern char *g_cfg_rom_path;
extern byte *g_slow_memory_ptr;
extern Engine_reg engine;

#define kegs_frame kegs_machine_frame
#define SKIP 77   // ctest SKIP_RETURN_CODE

static void write_config(const char *disk) {
    FILE *f = fopen("config.kegs", "w");
    if (disk) fprintf(f, "s5d1 = %s\n", disk);
    fclose(f);
}

// The app's new machine (kegs_machine.c), plus an experiment switch.
static void new_machine(const char *rom, const char *disk) {
    kegs_machine_new(rom, disk, 5, NULL, 0);
    if (getenv("KEGS_RL_BRAM_ZERO")) {   // experiment: battery RAM as on a fresh start
        clk_bram_zero();
        clk_setup_bram_version();
    }
}

// FNV-1a over the Apple area (the status lines at the bottom show timing).
static unsigned long long screen_hash(void) {
    const Kimage *k = &g_mainwin_kimage;
    unsigned long long h = 1469598103934665603ULL;
    for (int y = 0; y < 450; y++) {
        const word32 *row = k->wptr + (size_t)y * k->a2_width_full;
        for (int x = 0; x < k->a2_width; x++) {
            h ^= row[x];
            h *= 1099511628211ULL;
        }
    }
    return h;
}

static long rss_kb(void) {
    long pages = 0, rss = 0;
    FILE *f = fopen("/proc/self/statm", "r");
    if (f) {
        if (fscanf(f, "%ld %ld", &pages, &rss) != 2) rss = 0;
        fclose(f);
    }
    return rss * (sysconf(_SC_PAGESIZE) / 1024);
}

// ---- dump mode: what carries over? ----
// Writes every global of this executable (.data + .bss, linker symbols
// __data_start.._end) plus both RAM areas, so two runs can be diffed by
// symbol (tools/kegs-spike/kegs_state_diff.py).
extern char __data_start[], _end[];
extern byte *g_memory_ptr;
extern word32 g_mem_size_total;

static void dump_state(const char *path) {
    FILE *f = fopen(path, "wb");
    unsigned long long base = (unsigned long long)(size_t)__data_start;
    unsigned long long len = (unsigned long long)(_end - __data_start);
    fwrite(&base, 8, 1, f);
    fwrite(&len, 8, 1, f);
    fwrite(__data_start, 1, len, f);
    unsigned long long n = g_mem_size_total;
    fwrite(&n, 8, 1, f);
    fwrite(g_memory_ptr, 1, n, f);
    n = 128 * 1024;
    fwrite(&n, 8, 1, f);
    fwrite(g_slow_memory_ptr, 1, n, f);
    fclose(f);
}

// kegs_relaunch dump <first rom or -> <rom> <disk> <out prefix> [frames]
//   "-": fresh process, kegs_init() with <rom>.
//   else: kegs_init() with <first rom>, run [frames], then new_machine(<rom>).
// Dumps right after the machine is set up (<out>_setup.bin) and after
// running [frames] more (<out>_run.bin).
static int dump_main(int argc, char **argv) {
    if (argc < 6) return 2;
    const char *first = argv[2], *rom = argv[3], *disk = argv[4], *out = argv[5];
    int frames = argc > 6 ? atoi(argv[6]) : 300;
    int fresh = !strcmp(first, "-");

    write_config(disk);
    char *kargv[] = { "kegs", "-audio", "0", "-cfg", "config.kegs",
                      "-g_cfg_rom_path", (char *)(fresh ? rom : first), NULL };
    if (parse_argv(7, kargv, 1)) return 3;
    video_set_red_mask(0x0000ff);
    video_set_green_mask(0x00ff00);
    video_set_blue_mask(0xff0000);
    video_set_alpha_mask(0xff000000);
    if (kegs_init(32, X_A2_WINDOW_WIDTH, X_A2_WINDOW_HEIGHT, 0)) return 4;
    if (!fresh) {
        for (int i = 0; i < frames; i++) kegs_frame();
        new_machine(rom, disk);
    }
    char path[256];
    snprintf(path, sizeof path, "%s_setup.bin", out);
    dump_state(path);
    for (int i = 0; i < frames; i++) kegs_frame();
    snprintf(path, sizeof path, "%s_run.bin", out);
    dump_state(path);
    fprintf(stderr, "dumped %s: ROM %d, screen %016llx\n", out, g_rom_version, screen_hash());
    return 0;
}

int main(int argc, char **argv) {
    if (argc > 1 && !strcmp(argv[1], "dump")) return dump_main(argc, argv);
    if (argc < 5) {
        fprintf(stderr, "usage: %s reset|reinit <rom03> <rom01> <disk> [launches] [frames]\n", argv[0]);
        return 2;
    }
    const char *mode = argv[1];
    const char *roms[2] = { argv[2], argv[3] };
    const char *disk = strcmp(argv[4], "-") ? argv[4] : NULL;
    int launches = argc > 5 ? atoi(argv[5]) : 12;
    int frames = argc > 6 ? atoi(argv[6]) : 900;
    int reinit = !strcmp(mode, "reinit");
    if (launches < 5) {
        fprintf(stderr, "launches: at least 5 (2 warm-up, 2 reference, then checked)\n");
        return 2;
    }
    if (access(roms[0], R_OK) || access(roms[1], R_OK) || (disk && access(disk, R_OK))) {
        // Apple's ROMs and the disk aren't in the repo: ctest shows a skip.
        printf("skipped: needs both IIgs ROMs and the disk (KEGS_TEST_ROM03, "
               "KEGS_TEST_ROM01, KEGS_TEST_DISK)\n");
        return SKIP;
    }

    unsigned long long first[2] = { 0, 0 };
    long rss_first = 0;
    int bad = 0;

    for (int n = 0; n < launches; n++) {
        int r = n % 2;   // alternate ROM 03 and ROM 01
        if (n == 0) {
            // The app's start (jni_kegs.c): start KEGS, then a new machine.
            // No config.kegs: fresh battery RAM, so launches 0-1 always warm up.
            unlink("config.kegs");
            if (kegs_machine_start("config.kegs", roms[0])) return 4;
            new_machine(roms[0], disk);
        } else if (reinit) {
            write_config(disk);
            cfg_file_update_ptr(&g_cfg_rom_path, roms[r], 0);
            if (kegs_init(32, X_A2_WINDOW_WIDTH, X_A2_WINDOW_HEIGHT, 0)) {
                fprintf(stderr, "launch %d: kegs_init failed\n", n);
                return 5;
            }
        } else {
            new_machine(roms[r], disk);
        }

        int ret = 0;
        for (int i = 0; i < frames && !ret; i++) ret = kegs_frame();
        unsigned long long h = screen_hash();
        long rss = rss_kb();
        // Launches 0 and 1 are warm-up: each ROM's first boot on empty
        // battery RAM sets it up (as on a real IIgs), so it runs a little
        // differently. Every boot after that must match launches 2 and 3.
        int warmup = n < 2, reference = n >= 2 && n < 4;
        if (n == 2) rss_first = rss;
        if (reference) first[r] = h;
        int same = (h == first[r]);
        if (ret || g_halt_sim || (!warmup && !same)) bad++;
        fprintf(stderr, "launch %2d: ROM %d, ret %d, halt %d, pc %06x, screen %016llx %s, rss %ld KB (%+ld)\n",
                n, g_rom_version, ret, g_halt_sim, engine.kpc, h,
                warmup ? "(warm-up)" : reference ? "(reference)" : same ? "same" : "DIFFERENT",
                rss, warmup ? 0 : rss - rss_first);

        if (n < 4 || n == launches - 1 || n == launches - 2) {
            char name[64];
            snprintf(name, sizeof name, "%s_%02d.ppm", mode, n);
            FILE *f = fopen(name, "wb");
            const Kimage *k = &g_mainwin_kimage;
            fprintf(f, "P6\n%d %d\n255\n", k->a2_width, k->a2_height);
            for (int y = 0; y < k->a2_height; y++)
                for (int x = 0; x < k->a2_width; x++) {
                    word32 p = k->wptr[(size_t)y * k->a2_width_full + x];
                    fputc(p & 0xff, f); fputc((p >> 8) & 0xff, f); fputc((p >> 16) & 0xff, f);
                }
            fclose(f);
        }
    }
    fprintf(stderr, "%s: %d of %d launches differed or failed\n", mode, bad, launches);
    return bad ? 1 : 0;
}
