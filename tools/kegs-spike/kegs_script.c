// Scripted KEGS run on the PC: boot, click, type, take screenshots.
// Uses kegs_machine.c (the app's frame step and input) without sleeping, so
// a minute of IIgs time takes a few seconds.
//
// Usage: kegs_script <rom> <config.kegs> <command>...
//   run N            run N frames (60 = 1 s)
//   move X Y         move the mouse to frame pixel X,Y (as in a screenshot)
//   click X Y        move there, press and release the button
//   dclick X Y       double-click
//   type TEXT        type TEXT (\n = Return)
//   key A2CODE       press and release an IIgs key (hex ADB code)
//   shot NAME        write NAME.ppm
//   new ROM DISK SLOT DISK2 SLOT2   power cycle like the app's Power button
//                    (DISK2 "-" for none)
// Example:
//   kegs_script rom.bin config.kegs run 3600 shot desktop dclick 600 320 run 300 shot open

#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include "defc.h"
#include "kegs_machine.h"

extern Kimage g_mainwin_kimage;

static int s_mx = 320, s_my = 200;

static void run(int n) {
    for (int i = 0; i < n; i++) {
        int ret = kegs_machine_frame();
        if (ret) {
            fprintf(stderr, "KEGS stopped: %d\n", ret);
            exit(1);
        }
    }
}

// The IIgs reads the mouse as movements: glide there over a few frames.
static void mouse(int x, int y, int down) {
    adb_update_mouse(&g_mainwin_kimage, x, y, down, 1);
}

static void move_to(int fx, int fy) {
    int tx = fx - BASE_MARGIN_LEFT, ty = fy - BASE_MARGIN_TOP;
    for (int i = 1; i <= 10; i++) {
        mouse(s_mx + (tx - s_mx) * i / 10, s_my + (ty - s_my) * i / 10, 0);
        run(1);
    }
    s_mx = tx;
    s_my = ty;
    run(5);
}

static void click(void) {
    mouse(s_mx, s_my, 1);
    run(3);
    mouse(s_mx, s_my, 0);
    run(3);
}

static void shot(const char *name) {
    char path[512];
    snprintf(path, sizeof path, "%s.ppm", name);
    FILE *f = fopen(path, "wb");
    const Kimage *k = &g_mainwin_kimage;
    fprintf(f, "P6\n%d %d\n255\n", k->a2_width, k->a2_height);
    for (int y = 0; y < k->a2_height; y++) {
        for (int x = 0; x < k->a2_width; x++) {
            word32 p = k->wptr[(size_t)y * k->a2_width_full + x];
            fputc(p & 0xff, f);
            fputc((p >> 8) & 0xff, f);
            fputc((p >> 16) & 0xff, f);
        }
    }
    fclose(f);
    fprintf(stderr, "wrote %s\n", path);
}

int main(int argc, char **argv) {
    if (argc < 3) {
        fprintf(stderr, "usage: %s <rom> <config.kegs> <command>...\n", argv[0]);
        return 2;
    }
    char *kargv[] = { "kegs", "-audio", "0", "-cfg", argv[2], "-g_cfg_rom_path", argv[1], NULL };
    if (parse_argv(7, kargv, 1)) return 3;
    video_set_red_mask(0x0000ff);
    video_set_green_mask(0x00ff00);
    video_set_blue_mask(0xff0000);
    video_set_alpha_mask(0xff000000);
    if (kegs_init(32, X_A2_WINDOW_WIDTH, X_A2_WINDOW_HEIGHT, 0)) return 4;
    kegs_machine_started();

    for (int i = 3; i < argc; i++) {
        const char *c = argv[i];
        if (!strcmp(c, "run") && i + 1 < argc) {
            run(atoi(argv[++i]));
        } else if ((!strcmp(c, "move") || !strcmp(c, "click") || !strcmp(c, "dclick")) && i + 2 < argc) {
            int x = atoi(argv[i + 1]), y = atoi(argv[i + 2]);
            i += 2;
            move_to(x, y);
            if (strcmp(c, "move")) click();
            if (!strcmp(c, "dclick")) click();
        } else if (!strcmp(c, "type") && i + 1 < argc) {
            for (const char *p = argv[++i]; *p; p++) {
                if (p[0] == '\\' && p[1] == 'n') { kegs_machine_type('\r'); p++; }
                else kegs_machine_type(*p);
            }
            run((int)strlen(argv[i]) * 5 + 10);
        } else if (!strcmp(c, "key") && i + 1 < argc) {
            int a2 = (int)strtol(argv[++i], NULL, 16);
            kegs_machine_key(a2, 0);
            kegs_machine_key(a2, 1);
            run(10);
        } else if (!strcmp(c, "pad") && i + 2 < argc) {
            // touchpad drag by DX,DY (640x400 pixels) over 10 frames, like the app
            int dx = atoi(argv[i + 1]), dy = atoi(argv[i + 2]);
            i += 2;
            kegs_machine_pad_sync();
            for (int k = 0; k < 10; k++) {
                kegs_machine_pad(dx * (k + 1) / 10 - dx * k / 10, dy * (k + 1) / 10 - dy * k / 10, 0);
                kegs_machine_pad_frame();
                run(1);
            }
            for (int k = 0; k < 10; k++) { kegs_machine_pad_frame(); run(1); }
        } else if (!strcmp(c, "padnosync") && i + 2 < argc) {
            // same, without the finger-down sync (the old behaviour)
            int dx = atoi(argv[i + 1]), dy = atoi(argv[i + 2]);
            i += 2;
            for (int k = 0; k < 10; k++) {
                kegs_machine_pad(dx * (k + 1) / 10 - dx * k / 10, dy * (k + 1) / 10 - dy * k / 10, 0);
                kegs_machine_pad_frame();
                run(1);
            }
            for (int k = 0; k < 10; k++) { kegs_machine_pad_frame(); run(1); }
        } else if (!strcmp(c, "where")) {
            int ax, ay, gx, gy;
            kegs_machine_pointer(&ax, &ay, &gx, &gy);
            printf("pointer: kegs %d,%d  gsos %d,%d\n", ax, ay, gx, gy);
        } else if (!strcmp(c, "shot") && i + 1 < argc) {
            shot(argv[++i]);
        } else if (!strcmp(c, "new") && i + 5 < argc) {
            // new ROM DISK SLOT DISK2 SLOT2  (DISK2 "-" for none): power cycle
            const char *d2 = argv[i + 4];
            kegs_machine_new(argv[i + 1], argv[i + 2], atoi(argv[i + 3]),
                             strcmp(d2, "-") ? d2 : NULL, atoi(argv[i + 5]));
            i += 5;
        } else {
            fprintf(stderr, "unknown command: %s\n", c);
            return 2;
        }
    }
    return 0;
}
