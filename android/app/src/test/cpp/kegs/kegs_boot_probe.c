// Not a test: boots one IIgs disk the way the app does and reports what the
// machine reached, for tools/asimov/appleiigs/rom_test.py (which disks need
// ROM 01). Each second for [seconds]: the video mode, how many colours the
// screen has, a hash of the screen, and the text screen's first non-blank
// line. At the end the screen goes to [picture.ppm].
//
// Usage: kegs_boot_probe <rom> <disk> <scratch dir> <seconds> <picture.ppm>
// The disk is copied into the scratch dir, so the original is never
// written. Output, one line a second:
//   t=<s> mode=<text|lores|hires|shr> colours=<n> hash=<16 hex> brk=<0|1> text=<line>
// brk=1 when the monitor's '*' prompt is on screen (crashed into it).

#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include "kegs_globals.h"
#include "kegs_machine.h"
#include "kegs_test_util.h"

#define FRAMES_PER_SECOND 60

static const char *mode(void) {
    int s = g_cur_a2_stat;
    if (s & ALL_STAT_SUPER_HIRES) return "shr";
    if (s & ALL_STAT_TEXT) return "text";
    return (s & ALL_STAT_HIRES) ? "hires" : "lores";
}

// Distinct colours in the frame, up to 64 (enough to tell a picture from text).
static int colours(const uint32_t *px, int n) {
    uint32_t seen[64];
    int count = 0;
    for (int i = 0; i < n && count < 64; i += 7) {
        int j = 0;
        while (j < count && seen[j] != px[i]) j++;
        if (j == count) seen[count++] = px[i];
    }
    return count;
}

static unsigned long long hash(const uint32_t *px, int n) {
    unsigned long long h = 1469598103934665603ULL;
    for (int i = 0; i < n; i++) h = (h ^ px[i]) * 1099511628211ULL;
    return h;
}

static void first_text_line(char *out) {
    char t[24][41];
    test_screen_text(t);
    out[0] = 0;
    for (int r = 0; r < 24; r++) {
        int blank = 1;
        for (int c = 0; c < 40; c++) blank &= t[r][c] == ' ';
        if (!blank) {
            strcpy(out, t[r]);
            return;
        }
    }
}

static int monitor_prompt(void) {
    char t[24][41];
    test_screen_text(t);
    for (int r = 0; r < 24; r++) {
        if (t[r][0] == '*') {
            int rest = 1;
            for (int c = 2; c < 40; c++) rest &= t[r][c] == ' ';
            if (rest) return 1;
        }
    }
    return 0;
}

static void save_ppm(const char *path, const uint32_t *px, int w, int h) {
    FILE *f = fopen(path, "wb");
    if (!f) return;
    fprintf(f, "P6\n%d %d\n255\n", w, h);
    for (int i = 0; i < w * h; i++) {
        unsigned char rgb[3] = { px[i] & 0xff, (px[i] >> 8) & 0xff, (px[i] >> 16) & 0xff };
        fwrite(rgb, 1, 3, f);
    }
    fclose(f);
}

// [path] made absolute from the current folder: main() then moves into the
// scratch dir, where KEGS writes its files.
static void absolute(const char *path, char *out, size_t size) {
    char cwd[4096];
    if (path[0] == '/' || !getcwd(cwd, sizeof cwd)) snprintf(out, size, "%s", path);
    else snprintf(out, size, "%s/%s", cwd, path);
}

int main(int argc, char **argv) {
    if (argc != 6) {
        fprintf(stderr, "usage: %s <rom> <disk> <scratch dir> <seconds> <picture.ppm>\n", argv[0]);
        return 2;
    }
    char rom[4096], disk_src[4096], picture[8192];
    if (!realpath(argv[1], rom) || !realpath(argv[2], disk_src)) {
        fprintf(stderr, "no such ROM or disk\n");
        return 2;
    }
    absolute(argv[5], picture, sizeof picture);
    int seconds = atoi(argv[4]);
    if (chdir(argv[3])) return 2;
    const char *ext = strrchr(disk_src, '.');
    char disk[64];
    snprintf(disk, sizeof disk, "disk%s", ext ? ext : "");
    if (test_copy_file(disk_src, disk)) return 2;
    long size = test_file_size(disk);
    // As the app places it (KegsDiskPlacement.slotFor).
    int slot = size <= 400000 ? 6 : size <= 1700000 ? 5 : 7;

    test_init();
    test_log_to("kegs.log");
    unlink("config.kegs");
    if (kegs_machine_start("config.kegs", rom)) return 4;
    kegs_machine_new(rom, disk, slot, NULL, 0);
    kegs_machine_set_startup_slot(slot);

    int w, h;
    kegs_machine_frame_size(0, &w, &h);
    uint32_t *px = malloc((size_t)w * h * 4);
    char line[41];
    for (int s = 1; s <= seconds; s++) {
        test_run(FRAMES_PER_SECOND);
        kegs_machine_copy_frame(px, 0);
        first_text_line(line);
        fprintf(g_test_out, "t=%d mode=%s colours=%d hash=%016llx brk=%d text=%s\n", s, mode(),
                colours(px, w * h), hash(px, w * h), monitor_prompt(), line);
    }
    save_ppm(picture, px, w, h);
    free(px);
    return 0;
}
