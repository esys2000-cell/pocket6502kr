// Boots one Atari file on one model in the app's own libretro host and the
// PC build of libretro-atari800, and saves the Atari's RAM at given seconds,
// for tools/atarimania/measure.py to read the screen from (notes 15.19, AM6).
//
//   atari_probe <core.so> <system dir> <scratch dir> <file> <system> <PAL|NTSC> <out prefix> <seconds>...
//
// <system> is atari800_system's value ("130XE (128K)"); each <seconds> writes
// <out prefix>.<seconds>.ram (64K). Options as AtariMachine sets them: BASIC
// off, fast disk access, START held for a tape. Exit 0, or 2 when it can't load.
//
// It also prints, on stdout, "PORTB" and every value PORTB ($D301) held at
// the end of any frame: on the XL and XE it pages memory, and a program that
// clears bit 4 has brought one of the 130XE's extra banks in (128K).
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include "lr_host.h"

// The XL's and XE's memory control (PIA port B).
#define PORTB 0xD301

static void log_message(lr_log_level level, const char *message) {
    if (level >= LR_LOG_WARN) fprintf(stderr, "%s\n", message);
}

static int ends_with(const char *s, const char *tail) {
    size_t a = strlen(s), b = strlen(tail);
    if (a < b) return 0;
    for (size_t i = 0; i < b; i++) {
        char c = s[a - b + i];
        if (c >= 'A' && c <= 'Z') c += 32;
        if (c != tail[i]) return 0;
    }
    return 1;
}

int main(int argc, char **argv) {
    if (argc < 9) {
        fprintf(stderr, "usage: atari_probe core system_dir scratch file system tv out_prefix seconds...\n");
        return 2;
    }
    const char *core = argv[1], *system_dir = argv[2], *scratch = argv[3], *file = argv[4];
    const char *system = argv[5], *tv = argv[6], *out = argv[7];
    int tape = ends_with(file, ".cas");
    int disk = ends_with(file, ".atr") || ends_with(file, ".xfd") || ends_with(file, ".dcm") || ends_with(file, ".atx");
    int protected_disk = ends_with(file, ".atx");

    // A disk goes in through a one-line list, as AtariMachine's .m3u.
    char content[4096];
    if (disk) {
        snprintf(content, sizeof content, "%s/game.m3u", scratch);
        FILE *m3u = fopen(content, "w");
        if (!m3u) return 2;
        fprintf(m3u, "%s\n", file);
        fclose(m3u);
    } else {
        snprintf(content, sizeof content, "%s", file);
    }

    lr_option options[] = {
        {"atari800_resolution", "336x240"},
        {"atari800_os_xl", "auto"},
        {"atari800_os_800", "auto"},
        {"atari800_basic_version", "auto"},
        {"atari800_show_diskled", "disabled"},
        {"atari800_show_1200leds", "disabled"},
        {"atari800_keyboard", "poll"},
        {"atari800_cfg", "disabled"},
        {"atari800_system", system},
        {"atari800_ntscpal", tv},
        {"atari800_internalbasic", "disabled"},
        {"atari800_cassboot", tape ? "enabled" : "disabled"},
        {"atari800_sioaccel", (tape || protected_disk) ? "disabled" : "enabled"},
    };
    lr_config config = {
        .core_path = core, .system_dir = system_dir, .save_dir = scratch,
        .log = log_message, .audio = NULL,
        .options = options, .n_options = sizeof options / sizeof options[0],
    };
    if (lr_open(&config) != LR_OK || lr_load_game(content) != LR_OK) {
        lr_close();
        return 2;
    }
    double fps = lr_fps();
    long frame = 0;
    static uint8_t ram[65536];
    unsigned char portb_seen[256] = {0};
    for (int i = 8; i < argc; i++) {
        long until = (long)(atof(argv[i]) * fps);
        while (frame < until) {
            lr_run_frame();
            frame++;
            uint8_t portb;
            if (lr_read_memory("", PORTB, &portb, 1) == LR_OK) portb_seen[portb] = 1;
        }
        if (lr_read_memory("", 0, ram, sizeof ram) != LR_OK) {
            lr_close();
            return 3;
        }
        char path[4096];
        snprintf(path, sizeof path, "%s.%s.ram", out, argv[i]);
        FILE *f = fopen(path, "wb");
        if (!f) return 4;
        fwrite(ram, 1, sizeof ram, f);
        fclose(f);
    }
    printf("PORTB");
    for (int v = 0; v < 256; v++) if (portb_seen[v]) printf(" %02x", v);
    printf("\n");
    lr_close();
    return 0;
}
