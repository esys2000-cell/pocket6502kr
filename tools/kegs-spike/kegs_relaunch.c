// Spike: can one process start KEGS machine after machine?
//
// Pocket6502 starts a fresh machine for every game launch, but KEGS keeps
// all its state in globals and kegs_init() is written to run once. This
// boots a disk, then "launches" again and again in the same process, and
// checks each boot against the first one with the same ROM (screen hash
// at the same frame) and that memory use stays flat.
//
// Usage: kegs_relaunch <mode> <rom03> <rom01> <disk> [launches] [frames]
//   mode reset:  eject all, reload ROM, fresh RAM, insert disk, do_reset()
//   mode reinit: call kegs_init() again with a new config.kegs
// Run from a scratch directory (it writes config.kegs there).

#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include "defc.h"   // includes iwm.h (MAX_C7_DISKS)

extern Kimage g_mainwin_kimage;
extern int g_rom_version;
extern int g_config_control_panel;
extern int g_halt_sim;
extern int g_a2_fatal_err;
extern word32 g_vbl_count;
extern byte *g_slow_memory_ptr;
extern char *g_cfg_rom_path;
extern Engine_reg engine;

// run_16ms() without its sleep (same as the test APK's kegs_frame()).
static int kegs_frame(void) {
    int ret = 0;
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

static void write_config(const char *disk) {
    FILE *f = fopen("config.kegs", "w");
    fprintf(f, "s5d1 = %s\n", disk);
    fclose(f);
}

// A fresh machine without kegs_init(): what KEGS's own config menu does
// when the ROM changes, plus clearing the 128K of bank E0/E1 RAM (never
// reallocated) and putting the new disk in.
static void new_machine(const char *rom, const char *disk) {
    do_reset();                         // motors off before ejecting
    for (int d = 0; d < 2; d++) {
        iwm_eject_disk_by_num(5, d);
        iwm_eject_disk_by_num(6, d);
    }
    for (int d = 0; d < MAX_C7_DISKS; d++) iwm_eject_disk_by_num(7, d);

    cfg_file_update_ptr(&g_cfg_rom_path, rom, 1);   // load ROM, new RAM, reset
    memset(g_slow_memory_ptr, 0, 128 * 1024);
    if (getenv("KEGS_RL_BRAM_ZERO")) {   // experiment: battery RAM as on a fresh start
        clk_bram_zero();
        clk_setup_bram_version();
    }
    insert_disk(5, 0, disk, 0, 0, -1, 0);
    do_reset();
    clear_halt();
    g_a2_fatal_err = 0;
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
    const char *disk = argv[4];
    int launches = argc > 5 ? atoi(argv[5]) : 12;
    int frames = argc > 6 ? atoi(argv[6]) : 900;
    int reinit = !strcmp(mode, "reinit");

    write_config(disk);
    char *kargv[] = { "kegs", "-audio", "0", "-cfg", "config.kegs",
                      "-g_cfg_rom_path", (char *)roms[0], NULL };
    if (parse_argv(7, kargv, 1)) return 3;
    video_set_red_mask(0x0000ff);
    video_set_green_mask(0x00ff00);
    video_set_blue_mask(0xff0000);
    video_set_alpha_mask(0xff000000);

    unsigned long long first[2] = { 0, 0 };
    long rss_first = 0;
    int bad = 0;

    for (int n = 0; n < launches; n++) {
        int r = n % 2;   // alternate ROM 03 and ROM 01
        if (n == 0) {
            if (kegs_init(32, X_A2_WINDOW_WIDTH, X_A2_WINDOW_HEIGHT, 0)) return 4;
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
        if (n == 0) rss_first = rss;
        if (n < 2) first[r] = h;
        int same = (h == first[r]);
        if (!same || ret || g_halt_sim) bad++;
        fprintf(stderr, "launch %2d: ROM %d, ret %d, halt %d, pc %06x, screen %016llx %s, rss %ld KB (%+ld)\n",
                n, g_rom_version, ret, g_halt_sim, engine.kpc, h,
                n < 2 ? "(reference)" : same ? "same" : "DIFFERENT", rss, rss - rss_first);

        if (n < 2 || n == launches - 1 || n == launches - 2) {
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
