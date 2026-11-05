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
#include "sound.h"
#include "kegs_machine.h"

extern Kimage g_mainwin_kimage;

// Counts the Mockingboard's register accesses (the "mbio" command). The
// tool links with -Wl,--wrap so KEGS itself is untouched.
unsigned g_mbio_reads[256], g_mbio_writes[256];
word32 __real_mockingboard_read(word32 loc, dword64 dfcyc);
void __real_mockingboard_write(word32 loc, word32 val, dword64 dfcyc);
word32 __wrap_mockingboard_read(word32 loc, dword64 dfcyc) {
    g_mbio_reads[loc & 0xff]++;
    return __real_mockingboard_read(loc, dfcyc);
}
void __wrap_mockingboard_write(word32 loc, word32 val, dword64 dfcyc) {
    g_mbio_writes[loc & 0xff]++;
    __real_mockingboard_write(loc, val, dfcyc);
}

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
    // The app's start (jni_kegs.c): config, colours, our drivers.
    if (kegs_machine_start(argv[2], argv[1])) return 4;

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
        } else if (!strcmp(c, "boot") && i + 1 < argc) {
            // startup slot, as the app sets it for the first disk (jni_kegs.c)
            kegs_machine_set_startup_slot(atoi(argv[++i]));
        } else if (!strcmp(c, "mb") && i + 1 < argc) {
            // Mockingboard on|off (slot 4 Your Card), as the app's switch
            int on = !strcmp(argv[++i], "on");
            fprintf(stderr, "mockingboard %s: %d\n", on ? "on" : "off", kegs_machine_set_mockingboard(on));
        } else if (!strcmp(c, "c02d")) {
            extern word32 g_c02d_int_crom;
            fprintf(stderr, "c02d %02x (slot 4 %s)\n", g_c02d_int_crom,
                    (g_c02d_int_crom & 0x10) ? "Your Card" : "built-in");
        } else if (!strcmp(c, "mbstate")) {
            // The Mockingboard's chips: has the program set them up?
            extern Mockingboard g_mockingboard;
            for (int p = 0; p < 2; p++) {
                const Mos6522 *v = &g_mockingboard.pair[p].mos6522;
                const Ay8913 *a = &g_mockingboard.pair[p].ay8913;
                fprintf(stderr, "6522 #%d: ddra %02x ddrb %02x acr %02x ier %02x ifr %02x t1 latch %06x | AY regs",
                        p, v->ddra, v->ddrb, v->acr, v->ier, v->ifr, v->timer1_latch);
                for (int r = 0; r < 16; r++) fprintf(stderr, " %02x", a->regs[r]);
                fprintf(stderr, "\n");
            }
        } else if (!strcmp(c, "cpu")) {
            // Where the 65816 is, and whether interrupts keep coming
            extern Engine_reg engine;
            extern int g_irq_pending, g_num_irq;
            extern word32 g_c068_statereg;
            for (int k = 0; k < 5; k++) {
                int irqs = g_num_irq;
                run(1);
                fprintf(stderr, "pc %06x psr %03x sp %04x statereg %03x (ALTZP %d) irq_pending %04x, %d IRQs in that frame\n",
                        engine.kpc, engine.psr, engine.stack, g_c068_statereg,
                        (g_c068_statereg & 0x80) != 0, g_irq_pending, g_num_irq - irqs);
            }
        } else if (!strcmp(c, "mbio")) {
            // Mockingboard accesses since the last mbio, by register
            extern unsigned g_mbio_reads[256], g_mbio_writes[256];
            fprintf(stderr, "mockingboard reads/writes:");
            for (int r = 0; r < 256; r++) {
                if (g_mbio_reads[r] || g_mbio_writes[r]) {
                    fprintf(stderr, " C4%02X %u/%u", r, g_mbio_reads[r], g_mbio_writes[r]);
                }
                g_mbio_reads[r] = g_mbio_writes[r] = 0;
            }
            fprintf(stderr, "\n");
        } else if (!strcmp(c, "vectors")) {
            // Where an 8-bit program's IRQ goes: $3FE (the ROM's user hook)
            // and $FFFE in bank 0 RAM (the language card), with the switches
            extern byte *g_memory_ptr;
            extern word32 g_c068_statereg, g_c035_shadow_reg;
            const byte *m = g_memory_ptr;
            fprintf(stderr, "$3FE -> %02x%02x  LC RAM $FFFE -> %02x%02x  statereg %03x  shadow %02x\n",
                    m[0x3ff], m[0x3fe], m[0xffff], m[0xfffe], g_c068_statereg, g_c035_shadow_reg);
        } else if (!strcmp(c, "where")) {
            int ax, ay, gx, gy;
            kegs_machine_pointer(&ax, &ay, &gx, &gy);
            printf("pointer: kegs %d,%d  gsos %d,%d\n", ax, ay, gx, gy);
        } else if (!strcmp(c, "shot") && i + 1 < argc) {
            shot(argv[++i]);
        } else if (!strcmp(c, "insert") && i + 3 < argc) {
            // insert SLOT DRIVE(1-based) PATH: a disk swap, as the app's
            kegs_machine_insert(atoi(argv[i + 1]), atoi(argv[i + 2]) - 1, argv[i + 3]);
            i += 3;
        } else if (!strcmp(c, "esc")) {
            kegs_machine_type(0x1b);
            run(10);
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
