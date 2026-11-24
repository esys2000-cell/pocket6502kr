/*
 * The Amiga spike's headless libretro runner (SHARED_MODULES_DESIGN.md
 * section 17): loads a core, starts content on it, runs frames as fast as
 * the CPU goes and says how long each took, against the 20 ms a PAL frame
 * has. The same file builds for the PC (build.sh pc) and the phone
 * (build.sh android), where amiga-spike.bat runs it over adb.
 *
 *   runner <core.so> <content|-> <system dir> <frames> [key=value ...]
 *
 * key=value pairs are the core's options, but for runner_warp=1, which
 * answers the core's "fast-forwarding?" with yes: Amiberry then stops
 * pacing itself to real time (it sleeps until each frame is due), so the
 * frames per second show how fast it can go (warp may skip some work, so
 * an upper bound). Without it, it runs at real speed, and the CPU time
 * spent per frame (the process's, every thread of the core counted; the
 * sleep isn't) is what the frame really costs. Prints the core's log, the
 * picture's size, the frame times (after the first WARMUP frames: the boot
 * and the disk's first reads), and writes the last frame to last-frame.ppm
 * in the system dir, to look at.
 *
 * A spike tool: not part of the app.
 */
#define _POSIX_C_SOURCE 200809L
#include <dlfcn.h>
#include <stdarg.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>

#include "libretro.h"

#define WARMUP 300            /* six seconds of a PAL Amiga: Kickstart, the first reads */
#define MAX_OPTIONS 64

static const char *system_dir;
static const char *option_keys[MAX_OPTIONS], *option_values[MAX_OPTIONS];
static int option_count;
static enum retro_pixel_format pixel_format = RETRO_PIXEL_FORMAT_0RGB1555;
static const void *last_frame;
static unsigned last_width, last_height;
static size_t last_pitch;
static unsigned char *frame_copy;
static long audio_frames;
static bool warp;

static void log_line(enum retro_log_level level, const char *fmt, ...) {
    static const char *names[] = {"debug", "info", "warn", "error"};
    if (level == RETRO_LOG_DEBUG) return;
    va_list args;
    va_start(args, fmt);
    fprintf(stderr, "[core %s] ", names[level]);
    vfprintf(stderr, fmt, args);
    va_end(args);
}

static bool environment(unsigned cmd, void *data) {
    switch (cmd) {
    case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY:
    case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY:
    case RETRO_ENVIRONMENT_GET_CORE_ASSETS_DIRECTORY:
        *(const char **)data = system_dir;
        return true;
    case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT:
        pixel_format = *(const enum retro_pixel_format *)data;
        return true;
    case RETRO_ENVIRONMENT_GET_VARIABLE: {
        struct retro_variable *var = data;
        var->value = NULL;
        for (int i = 0; i < option_count; i++)
            if (strcmp(option_keys[i], var->key) == 0) var->value = option_values[i];
        return var->value != NULL;
    }
    case RETRO_ENVIRONMENT_GET_FASTFORWARDING:
        *(bool *)data = warp;
        return true;
    case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE:
        *(bool *)data = false;
        return true;
    case RETRO_ENVIRONMENT_GET_LOG_INTERFACE:
        ((struct retro_log_callback *)data)->log = log_line;
        return true;
    case RETRO_ENVIRONMENT_GET_CORE_OPTIONS_VERSION:
        *(unsigned *)data = 0;   /* the old SET_VARIABLES: we only answer GET_VARIABLE */
        return true;
    case RETRO_ENVIRONMENT_SET_VARIABLES:
    case RETRO_ENVIRONMENT_SET_SUPPORT_NO_GAME:
    case RETRO_ENVIRONMENT_SET_INPUT_DESCRIPTORS:
    case RETRO_ENVIRONMENT_SET_CONTROLLER_INFO:
    case RETRO_ENVIRONMENT_SET_GEOMETRY:
    case RETRO_ENVIRONMENT_SET_SYSTEM_AV_INFO:
    case RETRO_ENVIRONMENT_SET_MESSAGE:
    case RETRO_ENVIRONMENT_SET_MEMORY_MAPS:
        return true;
    default:
        return false;
    }
}

static void video_refresh(const void *data, unsigned width, unsigned height, size_t pitch) {
    if (!data) return;  /* a duplicated frame */
    last_frame = data;
    last_width = width;
    last_height = height;
    last_pitch = pitch;
}

static void audio_sample(int16_t left, int16_t right) { (void)left; (void)right; audio_frames++; }
static size_t audio_batch(const int16_t *data, size_t frames) { (void)data; audio_frames += frames; return frames; }
static void input_poll(void) {}
static int16_t input_state(unsigned port, unsigned device, unsigned index, unsigned id) {
    (void)port; (void)device; (void)index; (void)id;
    return 0;
}

/* The last frame as 8-bit RGB, copied before the next retro_run can change it. */
static void keep_frame(void) {
    if (!last_frame) return;
    frame_copy = realloc(frame_copy, (size_t)last_width * last_height * 3);
    for (unsigned y = 0; y < last_height; y++) {
        const unsigned char *row = (const unsigned char *)last_frame + y * last_pitch;
        for (unsigned x = 0; x < last_width; x++) {
            unsigned char *out = frame_copy + ((size_t)y * last_width + x) * 3;
            if (pixel_format == RETRO_PIXEL_FORMAT_XRGB8888) {
                uint32_t p = ((const uint32_t *)row)[x];
                out[0] = p >> 16; out[1] = p >> 8; out[2] = p;
            } else {
                uint16_t p = ((const uint16_t *)row)[x];
                if (pixel_format == RETRO_PIXEL_FORMAT_RGB565) {
                    out[0] = (p >> 11) << 3; out[1] = ((p >> 5) & 63) << 2; out[2] = (p & 31) << 3;
                } else {
                    out[0] = ((p >> 10) & 31) << 3; out[1] = ((p >> 5) & 31) << 3; out[2] = (p & 31) << 3;
                }
            }
        }
    }
}

static double now_ms(void) {
    struct timespec t;
    clock_gettime(CLOCK_MONOTONIC, &t);
    return t.tv_sec * 1000.0 + t.tv_nsec / 1e6;
}

static double cpu_ms(void) {
    struct timespec t;
    clock_gettime(CLOCK_PROCESS_CPUTIME_ID, &t);
    return t.tv_sec * 1000.0 + t.tv_nsec / 1e6;
}

static int by_value(const void *a, const void *b) {
    double x = *(const double *)a, y = *(const double *)b;
    return (x > y) - (x < y);
}

/* The core's function [name] as p_[name] (libretro.h declares the names themselves). */
#define CORE_FN(ret, name, args) ret (*p_##name) args = (ret (*) args)dlsym(core, #name); \
    if (!p_##name) { fprintf(stderr, "the core has no %s\n", #name); return 1; }

int main(int argc, char **argv) {
    if (argc < 5) {
        fprintf(stderr, "usage: %s <core.so> <content|-> <system dir> <frames> [key=value ...]\n", argv[0]);
        return 2;
    }
    const char *content = strcmp(argv[2], "-") == 0 ? NULL : argv[2];
    system_dir = argv[3];
    int frames = atoi(argv[4]);
    if (frames <= WARMUP) { fprintf(stderr, "frames must be more than the %d warm-up frames\n", WARMUP); return 2; }
    for (int i = 5; i < argc && option_count < MAX_OPTIONS; i++) {
        char *eq = strchr(argv[i], '=');
        if (!eq) continue;
        *eq = '\0';
        if (strcmp(argv[i], "runner_warp") == 0) { warp = strcmp(eq + 1, "1") == 0; continue; }
        option_keys[option_count] = argv[i];
        option_values[option_count++] = eq + 1;
    }

    void *core = dlopen(argv[1], RTLD_NOW | RTLD_LOCAL);
    if (!core) { fprintf(stderr, "dlopen: %s\n", dlerror()); return 1; }
    CORE_FN(void, retro_set_environment, (retro_environment_t))
    CORE_FN(void, retro_set_video_refresh, (retro_video_refresh_t))
    CORE_FN(void, retro_set_audio_sample, (retro_audio_sample_t))
    CORE_FN(void, retro_set_audio_sample_batch, (retro_audio_sample_batch_t))
    CORE_FN(void, retro_set_input_poll, (retro_input_poll_t))
    CORE_FN(void, retro_set_input_state, (retro_input_state_t))
    CORE_FN(void, retro_init, (void))
    CORE_FN(bool, retro_load_game, (const struct retro_game_info *))
    CORE_FN(void, retro_get_system_av_info, (struct retro_system_av_info *))
    CORE_FN(void, retro_run, (void))
    CORE_FN(void, retro_unload_game, (void))
    CORE_FN(void, retro_deinit, (void))

    p_retro_set_environment(environment);
    p_retro_set_video_refresh(video_refresh);
    p_retro_set_audio_sample(audio_sample);
    p_retro_set_audio_sample_batch(audio_batch);
    p_retro_set_input_poll(input_poll);
    p_retro_set_input_state(input_state);
    p_retro_init();

    struct retro_game_info info = {content, NULL, 0, NULL};
    double load_start = now_ms();
    if (!p_retro_load_game(content ? &info : NULL)) { fprintf(stderr, "retro_load_game failed\n"); return 1; }
    double load_ms = now_ms() - load_start;
    struct retro_system_av_info av;
    p_retro_get_system_av_info(&av);

    /* Wall time per frame flat out (warp); CPU time per frame at real speed. */
    double *times = malloc(sizeof(double) * frames);
    double run_start = now_ms(), measured_start = 0;
    for (int i = 0; i < frames; i++) {
        if (i == WARMUP) measured_start = now_ms();
        double start = warp ? now_ms() : cpu_ms();
        p_retro_run();
        times[i] = (warp ? now_ms() : cpu_ms()) - start;
    }
    double run_ms = now_ms() - run_start;
    double measured_wall = now_ms() - measured_start;
    keep_frame();

    int measured = frames - WARMUP;
    double total = 0;
    for (int i = WARMUP; i < frames; i++) total += times[i];
    qsort(times + WARMUP, measured, sizeof(double), by_value);
    double budget = 1000.0 / av.timing.fps;
    int over = 0;
    for (int i = WARMUP; i < frames; i++) over += times[i] > budget;

    printf("core       %s\n", argv[1]);
    printf("content    %s\n", content ? content : "(none)");
    for (int i = 0; i < option_count; i++) printf("option     %s=%s\n", option_keys[i], option_values[i]);
    printf("load       %.0f ms\n", load_ms);
    printf("machine    %.3f fps, %.0f Hz sound, picture %ux%u (pixel format %d)\n",
           av.timing.fps, av.timing.sample_rate, last_width, last_height, pixel_format);
    printf("ran        %d frames in %.1f s; after the warm-up %.0f%% of real speed%s\n",
           frames, run_ms / 1000, measured * budget / measured_wall * 100, warp ? " (warp: flat out)" : " (paced)");
    printf("%s per frame after %d warm-up frames, budget %.2f ms:\n",
           warp ? "wall time" : "CPU time", WARMUP, budget);
    printf("  mean %.2f  median %.2f  95th %.2f  99th %.2f  max %.2f ms\n",
           total / measured, times[WARMUP + measured / 2], times[WARMUP + measured * 95 / 100],
           times[WARMUP + measured * 99 / 100], times[frames - 1]);
    printf("  over budget: %d of %d frames (%.1f%%); headroom at the mean %.0f%%\n",
           over, measured, 100.0 * over / measured, 100.0 * (1 - total / measured / budget));
    printf("sound      %ld sample frames (%.0f per video frame)\n", audio_frames, (double)audio_frames / frames);

    if (frame_copy) {
        char path[4096];
        snprintf(path, sizeof path, "%s/last-frame.ppm", system_dir);
        FILE *out = fopen(path, "wb");
        if (out) {
            fprintf(out, "P6\n%u %u\n255\n", last_width, last_height);
            fwrite(frame_copy, 3, (size_t)last_width * last_height, out);
            fclose(out);
            printf("picture    %s\n", path);
        }
    }
    p_retro_unload_game();
    p_retro_deinit();
    return 0;
}
