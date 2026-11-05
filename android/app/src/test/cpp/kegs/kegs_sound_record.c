// Records what KEGS's sound makes for a IIgs game, on the PC: the same
// KEGS core, sound driver and frames as the app (jni_kegs.c), with no
// phone audio in the way. For the stutter in IIGS_DESIGN.md section 12:
// if the WAV stutters, KEGS (or the game) makes it; if it's clean, the
// phone's playback does.
//
//   kegs_sound_record ROM DISK SECONDS OUT.wav [SLOT]
//
// DISK boots from SLOT (5, a 3.5" disk, by default; 7 for a hard disk,
// 6 for a 5.25" disk). Prints, per second, KEGS's sound and silence (as
// the app logs them) and the dropouts heard in 96-frame windows, the
// phone's burst: quiet stretches of 10-200 ms between sound. (The app had
// this rule too until 2026-11-05; games with rests in their music, like
// Arkanoid's, trip it, so only this tool keeps it.)

#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include "kegs_globals.h"
#include "kegs_machine.h"
#include "android_sound_driver.h"
#include "kegs_test_util.h"

#define RATE 48000
#define BURST 96                            // the phone's ("burst 96 frames")
#define QUIET_SPAN 256                      // left + right span under this: quiet (about -48 dB)
#define DROPOUT_MIN_FRAMES (RATE / 100)     // 10 ms
#define DROPOUT_MAX_FRAMES (RATE / 5)       // 200 ms

static void put32(FILE *f, unsigned v) {
    unsigned char b[4] = { v & 0xff, (v >> 8) & 0xff, (v >> 16) & 0xff, v >> 24 };
    fwrite(b, 1, 4, f);
}

static void put16(FILE *f, unsigned v) {
    unsigned char b[2] = { v & 0xff, (v >> 8) & 0xff };
    fwrite(b, 1, 2, f);
}

// A 16-bit stereo WAV header for [frames] frames.
static void wav_header(FILE *f, unsigned frames) {
    fwrite("RIFF", 1, 4, f);
    put32(f, 36 + frames * 4);
    fwrite("WAVEfmt ", 1, 8, f);
    put32(f, 16);
    put16(f, 1);                            // PCM
    put16(f, 2);
    put32(f, RATE);
    put32(f, RATE * 4);
    put16(f, 4);
    put16(f, 16);
    fwrite("data", 1, 4, f);
    put32(f, frames * 4);
}

// The dropout rule, over the stream in BURST-frame windows.
static struct {
    int lo, hi, in_window;      // the window so far
    int heard;                  // sound since the start or the last quiet stretch
    unsigned quiet_run;         // frames in the quiet stretch now
    unsigned dropouts;          // this second
    double first_at;            // when this second's first dropout ended (s)
} s_level;

static void level_window_end(double now_s) {
    int audible = s_level.hi - s_level.lo >= QUIET_SPAN;
    if (!audible) {
        s_level.quiet_run += BURST;
    } else {
        if (s_level.heard && s_level.quiet_run >= DROPOUT_MIN_FRAMES &&
            s_level.quiet_run <= DROPOUT_MAX_FRAMES) {
            if (!s_level.dropouts) s_level.first_at = now_s;
            s_level.dropouts++;
        }
        s_level.heard = 1;
        s_level.quiet_run = 0;
    }
    s_level.lo = 65536;
    s_level.hi = -65536;
    s_level.in_window = 0;
}

int main(int argc, char **argv) {
    if (argc < 5) {
        fprintf(stderr, "usage: %s ROM DISK SECONDS OUT.wav [SLOT]\n", argv[0]);
        return 2;
    }
    const char *rom = argv[1], *disk = argv[2], *out = argv[4];
    int seconds = atoi(argv[3]);
    int slot = argc > 5 ? atoi(argv[5]) : 5;
    test_init();
    FILE *cfg = fopen("config.kegs", "w");
    if (!cfg) return 1;
    fclose(cfg);
    test_log_to("kegs.log");
    if (kegs_machine_start("config.kegs", rom)) return 1;
    kegs_machine_new(rom, disk, slot, NULL, 0);
    kegs_machine_set_startup_slot(slot);    // as nativeInit: boot what's in the drive
    kegs_machine_set_speed_percent(100);

    FILE *wav = fopen(out, "wb");
    if (!wav) return 1;
    wav_header(wav, 0);                     // sizes filled in at the end
    KegsAudioStats a;
    kegs_audio_take_stats(&a);              // count from the first frame
    s_level.lo = 65536;
    s_level.hi = -65536;
    unsigned total = 0;
    static short buf[2 * 4096];
    int frames = (int)(seconds * VBL_RATE);
    // KEGS_REC_KEYS="40:SP,45:1,50:RET": keys typed at those seconds (to
    // start a game whose music plays only once it's started).
    const char *keys = getenv("KEGS_REC_KEYS");
    for (int i = 1; i <= frames; i++) {
        for (const char *k = keys; k && *k; ) {
            int at = atoi(k);
            const char *c = strchr(k, ':');
            if (!c) break;
            c++;
            int ch = !strncmp(c, "SP", 2) ? ' ' : !strncmp(c, "RET", 3) ? '\r' :
                     !strncmp(c, "ESC", 3) ? 27 : *c;
            if (i == at * 60) {
                kegs_machine_type(ch);
                fprintf(g_test_out, "%3ds: typed %d\n", at, ch);
            }
            const char *next = strchr(c, ',');
            k = next ? next + 1 : NULL;
        }
        if (test_frame()) {
            fprintf(g_test_out, "KEGS stopped at frame %d\n", i);
            break;
        }
        // KEGS_REC_DOC="74:75": each frame between those seconds, the
        // Ensoniq oscillators that run (ctl bit 0 clear): which, how.
        static double doc_from = -1, doc_to = -1;
        if (doc_from < 0 && getenv("KEGS_REC_DOC")) {
            sscanf(getenv("KEGS_REC_DOC"), "%lf:%lf", &doc_from, &doc_to);
        }
        if (i >= doc_from * 60 && i <= doc_to * 60) {
            // KEGS_REC_DOCRAM=path: the Ensoniq's 64 KB of sound RAM, once,
            // at the first frame logged; with a %d in it, every frame logged
            // (the %d is the frame).
            static int dumped;
            const char *ram = getenv("KEGS_REC_DOCRAM");
            int every = ram && strstr(ram, "%d");
            if (ram && (every || !dumped++)) {
                char name[512];
                snprintf(name, sizeof name, ram, i);
                FILE *r = fopen(name, "wb");
                if (r) { fwrite(doc_ram, 1, 0x10000, r); fclose(r); }
            }
            fprintf(g_test_out, "%7.3f", i / 60.0);
            for (int o = 0; o < g_doc_num_osc_en && o < 32; o++) {
                const Doc_reg *d = &g_doc_regs[o];
                if (d->ctl & 1) continue;
                fprintf(g_test_out, "  #%d ctl %02x freq %04x vol %02x size %02x wave %02x",
                        o, d->ctl & 0xff, d->freq & 0xffff, d->vol & 0xff,
                        d->wavesize & 0xff, d->waveptr & 0xff);
                if (getenv("KEGS_REC_DOC_POS") && o == 0) {
                    fprintf(g_test_out, " [running %d at %u of %u, %d samples left, done to %.0f]",
                            d->running, (d->cur_acc & d->cur_mask) >> 14,
                            (d->cur_end - d->cur_start) >> 14, d->samps_left,
                            d->complete_dsamp);
                }
            }
            fprintf(g_test_out, "\n");
        }
        int n;
        while ((n = kegs_audio_read(buf, 4096)) > 0) {
            fwrite(buf, 4, (size_t)n, wav);
            for (int j = 0; j < n; j++) {
                int v = buf[2 * j] + buf[2 * j + 1];
                if (v < s_level.lo) s_level.lo = v;
                if (v > s_level.hi) s_level.hi = v;
                total++;
                if (++s_level.in_window == BURST) level_window_end(total / (double)RATE);
            }
        }
        if (i % 60 == 0) {
            kegs_audio_take_stats(&a);
            fprintf(g_test_out, "%3ds: KEGS %6u sound + %6u silent frames, %2u gaps; "
                    "%2u dropouts%s",
                    i / 60, a.sound_frames, a.silent_frames, a.silent_gaps, s_level.dropouts,
                    s_level.dropouts ? "" : "\n");
            if (s_level.dropouts) fprintf(g_test_out, " (first ends at %.2f s)\n", s_level.first_at);
            s_level.dropouts = 0;
        }
    }
    fseek(wav, 0, SEEK_SET);
    wav_header(wav, total);
    fclose(wav);
    if (getenv("KEGS_TEST_SHOW")) {
        test_print_screen();
        int running = 0;
        for (int i = 0; i < g_doc_num_osc_en && i < 32; i++) running += !(g_doc_regs[i].ctl & 1);
        fprintf(g_test_out, "Ensoniq: volume %d, %d oscillators on, %d running\n",
                g_doc_vol, g_doc_num_osc_en, running);
    }
    const char *ppm = getenv("KEGS_TEST_PPM");      // the last frame, as a picture
    if (ppm) {
        int w = g_mainwin_kimage.a2_width, h = g_mainwin_kimage.a2_height;
        uint32_t *px = malloc((size_t)w * h * 4);
        kegs_machine_copy_frame(px, w, h);
        FILE *p = fopen(ppm, "wb");
        if (p && px) {
            fprintf(p, "P6\n%d %d\n255\n", w, h);
            for (int i = 0; i < w * h; i++) {
                unsigned char rgb[3] = { px[i] & 0xff, (px[i] >> 8) & 0xff, (px[i] >> 16) & 0xff };
                fwrite(rgb, 1, 3, p);
            }
        }
        if (p) fclose(p);
        free(px);
    }
    fprintf(g_test_out, "%u frames (%.1f s) to %s\n", total, total / (double)RATE, out);
    return 0;
}
