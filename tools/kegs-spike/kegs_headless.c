// Spike: KEGS 1.38 with no window, sound or input.
//
// Shows that the KEGS core runs with nothing but this file as its driver:
// kegs_init(), then run_16ms() once per frame, then copy the picture out
// of g_mainwin_kimage. The pixel masks are the ones an Android
// ARGB_8888 Bitmap wants (bytes R, G, B, A in memory).
//
// Usage: kegs_headless <frames> <out.ppm> [KEGS arguments...]
//   e.g. kegs_headless 300 boot.ppm -audio 0 -cfg /tmp/config.kegs

#include <stdio.h>
#include <stdlib.h>
#include "defc.h"

extern Kimage g_mainwin_kimage;
extern int g_rom_version;
extern int g_config_control_panel;
extern byte *g_slow_memory_ptr;
extern word32 g_c034_val;
extern word32 g_cur_a2_stat;
extern Engine_reg engine;
extern int g_halt_sim;

#ifdef KEGS_SPIKE_AUDIO_RING
int kegs_audio_read(short *out, int frames);   // android_sound_driver.c
static long s_audio_frames, s_audio_loud;
#endif

static int write_ppm(const char *path, const Kimage *k) {
    FILE *f = fopen(path, "wb");
    if (!f) return 1;
    fprintf(f, "P6\n%d %d\n255\n", k->a2_width, k->a2_height);
    for (int y = 0; y < k->a2_height; y++) {
        const word32 *row = k->wptr + (size_t)y * k->a2_width_full;
        for (int x = 0; x < k->a2_width; x++) {
            word32 p = row[x];
            fputc(p & 0xff, f);          // red
            fputc((p >> 8) & 0xff, f);   // green
            fputc((p >> 16) & 0xff, f);  // blue
        }
    }
    fclose(f);
    return 0;
}

int main(int argc, char **argv) {
    if (argc < 3) {
        fprintf(stderr, "usage: %s <frames> <out.ppm> [KEGS args]\n", argv[0]);
        return 2;
    }
    int frames = atoi(argv[1]);
    const char *out = argv[2];

    // KEGS parses argv[1..]; keep argv[0] and pass the rest.
    argv[2] = argv[0];
    if (parse_argv(argc - 2, argv + 2, 1)) return 3;

    video_set_red_mask(0x0000ff);
    video_set_green_mask(0x00ff00);
    video_set_blue_mask(0xff0000);
    video_set_alpha_mask(0xff000000);

    if (kegs_init(32, X_A2_WINDOW_WIDTH, X_A2_WINDOW_HEIGHT, 0)) return 4;

    for (int i = 0; i < frames; i++) {
        int ret = run_16ms();
        if (ret) {
            fprintf(stderr, "run_16ms returned %d at frame %d\n", ret, i);
            break;
        }
#ifdef KEGS_SPIKE_AUDIO_RING
        static short pcm[4096 * 2];
        int got;
        while ((got = kegs_audio_read(pcm, 4096)) > 0) {
            s_audio_frames += got;
            for (int j = 0; j < got * 2; j++) if (pcm[j]) { s_audio_loud++; break; }
        }
#endif
    }
#ifdef KEGS_SPIKE_AUDIO_RING
    fprintf(stderr, "audio: %ld frames out of the ring, %ld reads had sound\n",
            s_audio_frames, s_audio_loud);
#endif

    fprintf(stderr, "frame %dx%d (stride %d), rom version %d, control panel %d\n",
            g_mainwin_kimage.a2_width, g_mainwin_kimage.a2_height,
            g_mainwin_kimage.a2_width_full, g_rom_version, g_config_control_panel);
    if (getenv("KEGS_SPIKE_DUMP")) {
        // Text page 1 in bank E0 (always the video bank on a IIgs).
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
            fprintf(stderr, "|%s|\n", line);
        }
        fprintf(stderr, "c034 (border/rtc)=%02x a2_stat=%08x kpc=%06x halt=%d\n",
                g_c034_val, g_cur_a2_stat, engine.kpc, g_halt_sim);
    }
    return write_ppm(out, &g_mainwin_kimage) ? 5 : 0;
}
