// JNI for the KEGS test APK.
//
// Timing works like Pocket6502's AppleWin loop (jni_lifecycle.cpp):
// - The emulator thread (nativeRunLoop) runs one KEGS frame per 1/VBL_RATE
//   seconds (59.92 Hz) on its own steady clock. kegs_frame() is run_16ms()
//   without its micro_sleep, whose bursty "sleep only when a whole frame
//   ahead" pacing made frames come out unevenly.
// - Each finished frame is copied to a "ready" buffer. The UI calls
//   nativeTakeFrame() once per display vsync (Choreographer) and copies it
//   into the Bitmap only when there is a new one.
// - Every 5 s both sides log their timing (tag KegsSpike).
//
// All KEGS calls stay on the emulator thread. The UI thread only touches
// atomics, the ready buffer (under s_frame_lock) and the key queue in
// kegs_machine.c (under its own lock).

#include <jni.h>
#include <android/bitmap.h>
#include <android/log.h>
#include <aaudio/AAudio.h>
#include <pthread.h>
#include <stdatomic.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>
#include "defc.h"
#include "kegs_machine.h"

#define TAG "KegsSpike"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)

extern Kimage g_mainwin_kimage;
extern int g_rom_version;
int kegs_audio_read(short *out, int frames);   // android_sound_driver.c

static AAudioStream *s_stream;
static atomic_int s_mouse_x, s_mouse_y, s_mouse_down, s_mouse_dirty;

static atomic_bool s_paused, s_stop, s_new_machine;
// ROM and disk for the next new machine (set by the UI thread).
static pthread_mutex_t s_media_lock = PTHREAD_MUTEX_INITIALIZER;
static char s_rom[1024], s_disk[1024], s_disk2[1024];
static int s_slot, s_slot2;

// Latest finished frame, handed from the emulator thread to the UI.
static pthread_mutex_t s_frame_lock = PTHREAD_MUTEX_INITIALIZER;
static word32 *s_ready;
static int s_w, s_h;
static atomic_uint s_ready_seq;      // bumped for every frame put in s_ready

static int64_t now_ns(void) {
    struct timespec t;
    clock_gettime(CLOCK_MONOTONIC, &t);
    return (int64_t)t.tv_sec * 1000000000LL + t.tv_nsec;
}

// ---- timing stats, logged every 5 s ----
typedef struct {
    const char *name;
    int64_t start, last;
    int count, over_20ms, over_34ms;
    int64_t max_gap;
} Gaps;

static void gaps_tick(Gaps *g, int64_t t, const char *extra) {
    if (g->last) {
        int64_t gap = t - g->last;
        if (gap > g->max_gap) g->max_gap = gap;
        if (gap > 20000000) g->over_20ms++;
        if (gap > 34000000) g->over_34ms++;
    } else {
        g->start = t;
    }
    g->last = t;
    g->count++;
    if (t - g->start >= 5000000000LL) {
        double secs = (t - g->start) / 1e9;
        LOGI("%s: %.2f/s, max gap %.1f ms, gaps >20ms %d, >34ms %d%s", g->name,
             g->count / secs, g->max_gap / 1e6, g->over_20ms, g->over_34ms,
             extra ? extra : "");
        g->start = t;
        g->count = g->over_20ms = g->over_34ms = 0;
        g->max_gap = 0;
    }
}

// ---- audio ----
static aaudio_data_callback_result_t audio_cb(AAudioStream *st, void *user,
                                              void *data, int32_t frames) {
    (void)st; (void)user;
    short *out = data;
    int got = kegs_audio_read(out, frames);
    if (got < frames) memset(out + got * 2, 0, (size_t)(frames - got) * 4);
    return AAUDIO_CALLBACK_RESULT_CONTINUE;
}

static void start_audio(void) {
    AAudioStreamBuilder *b;
    if (AAudio_createStreamBuilder(&b) != AAUDIO_OK) return;
    AAudioStreamBuilder_setFormat(b, AAUDIO_FORMAT_PCM_I16);
    AAudioStreamBuilder_setChannelCount(b, 2);
    AAudioStreamBuilder_setSampleRate(b, 48000);
    AAudioStreamBuilder_setPerformanceMode(b, AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
    AAudioStreamBuilder_setDataCallback(b, audio_cb, NULL);
    if (AAudioStreamBuilder_openStream(b, &s_stream) == AAUDIO_OK) {
        LOGI("audio: rate %d, burst %d", AAudioStream_getSampleRate(s_stream),
             AAudioStream_getFramesPerBurst(s_stream));
        AAudioStream_requestStart(s_stream);
    }
    AAudioStreamBuilder_delete(b);
}

// ---- start ----
// [slot] 5 (3.5"), 6 (5.25") or 7 (hard disk). [jdisk2] ("" for none) goes
// in [slot2]: drive 2 if that is the same slot, else drive 1 there.
JNIEXPORT jint JNICALL
Java_com_pocket6502_kegsspike_MainActivity_nativeStart(JNIEnv *env, jobject thiz,
        jstring jdir, jstring jrom, jstring jdisk, jint slot, jstring jdisk2, jint slot2) {
    (void)thiz;
    const char *dir = (*env)->GetStringUTFChars(env, jdir, 0);
    const char *rom = (*env)->GetStringUTFChars(env, jrom, 0);
    const char *disk = (*env)->GetStringUTFChars(env, jdisk, 0);
    const char *disk2 = (*env)->GetStringUTFChars(env, jdisk2, 0);

    // KEGS logs with printf: keep it in a file we can pull afterwards.
    char path[1024];
    snprintf(path, sizeof path, "%s/kegs.log", dir);
    freopen(path, "w", stdout);
    setvbuf(stdout, NULL, _IOLBF, 0);

    // config.kegs: these disks, plus the battery RAM KEGS saved last time
    // (it rewrites the file by itself when the IIgs changes battery RAM).
    snprintf(path, sizeof path, "%s/config.kegs", dir);
    kegs_machine_write_start_config(path, disk, slot, disk2[0] ? disk2 : NULL, slot2);

    char *argv[] = { "kegs", "-cfg", path, "-g_cfg_rom_path", (char *)rom,
                     "-audio", "1", NULL };
    int ret = parse_argv(7, argv, 1);
    if (ret == 0) {
        // Android ARGB_8888 is R, G, B, A in memory.
        video_set_red_mask(0x0000ff);
        video_set_green_mask(0x00ff00);
        video_set_blue_mask(0xff0000);
        video_set_alpha_mask(0xff000000);
        ret = kegs_init(32, X_A2_WINDOW_WIDTH, X_A2_WINDOW_HEIGHT, 0);
    }
    if (ret == 0) {
        kegs_machine_started();
        s_w = g_mainwin_kimage.a2_width;
        s_h = g_mainwin_kimage.a2_height;
        s_ready = calloc((size_t)s_w * s_h, 4);
    }
    LOGI("start: ret %d, rom version %d, frame %dx%d, slot %d: %s, slot %d: %s", ret,
         g_rom_version, s_w, s_h, slot, disk, slot2, disk2);
    if (ret == 0) start_audio();

    (*env)->ReleaseStringUTFChars(env, jdir, dir);
    (*env)->ReleaseStringUTFChars(env, jrom, rom);
    (*env)->ReleaseStringUTFChars(env, jdisk, disk);
    (*env)->ReleaseStringUTFChars(env, jdisk2, disk2);
    return ret;
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_kegsspike_MainActivity_nativeFrameWidth(JNIEnv *e, jobject t) {
    (void)e; (void)t;
    return s_w;
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_kegsspike_MainActivity_nativeFrameHeight(JNIEnv *e, jobject t) {
    (void)e; (void)t;
    return s_h;
}

// ---- emulator thread ----

static void publish_frame(void) {
    const Kimage *k = &g_mainwin_kimage;
    pthread_mutex_lock(&s_frame_lock);
    for (int y = 0; y < s_h; y++) {
        memcpy(s_ready + (size_t)y * s_w, k->wptr + (size_t)y * k->a2_width_full,
               (size_t)s_w * 4);
    }
    pthread_mutex_unlock(&s_frame_lock);
    atomic_fetch_add(&s_ready_seq, 1);
}

// Runs until nativeStop. Returns KEGS's error code, or 0 when stopped.
JNIEXPORT jint JNICALL
Java_com_pocket6502_kegsspike_MainActivity_nativeRunLoop(JNIEnv *e, jobject t) {
    (void)e; (void)t;
    const int64_t period = (int64_t)(1e9 / VBL_RATE);   // 16.69 ms
    int64_t next = now_ns();
    Gaps made = { "frames made" };
    int64_t work_max = 0, work_sum = 0;
    int work_n = 0, late = 0;

    while (!atomic_load(&s_stop)) {
        if (atomic_load(&s_paused)) {
            struct timespec ts = { 0, 50000000 };
            nanosleep(&ts, NULL);
            next = now_ns();
            continue;
        }
        if (atomic_exchange(&s_new_machine, 0)) {
            char rom[1024], disk[1024], disk2[1024];
            int slot, slot2;
            pthread_mutex_lock(&s_media_lock);
            memcpy(rom, s_rom, sizeof rom);
            memcpy(disk, s_disk, sizeof disk);
            memcpy(disk2, s_disk2, sizeof disk2);
            slot = s_slot;
            slot2 = s_slot2;
            pthread_mutex_unlock(&s_media_lock);
            kegs_machine_new(rom, disk, slot, disk2[0] ? disk2 : NULL, slot2);
            LOGI("new machine: rom version %d, slot %d: %s, slot %d: %s", g_rom_version,
                 slot, disk, slot2, disk2);
        }
        if (atomic_exchange(&s_mouse_dirty, 0)) {
            adb_update_mouse(&g_mainwin_kimage, atomic_load(&s_mouse_x),
                             atomic_load(&s_mouse_y), atomic_load(&s_mouse_down), 1);
        }
        kegs_machine_pad_frame();
        int64_t t0 = now_ns();
        int ret = kegs_machine_frame();
        publish_frame();
        int64_t t1 = now_ns();

        int64_t w = t1 - t0;
        work_sum += w;
        work_n++;
        if (w > work_max) work_max = w;
        char extra[96];
        snprintf(extra, sizeof extra, ", work avg %.2f ms max %.2f ms, late %d",
                 work_n ? work_sum / 1e6 / work_n : 0.0, work_max / 1e6, late);
        int64_t before = made.start;
        gaps_tick(&made, t1, extra);
        if (made.start != before && made.count == 0) {   // just logged
            work_sum = work_max = 0;
            work_n = late = 0;
        }
        if (ret) {
            LOGI("KEGS stopped: %d", ret);
            return ret;
        }

        next += period;
        int64_t now = now_ns();
        if (now > next) {
            late++;
            // Far behind (app was in the background, heavy load): don't burst.
            if (now - next > 250000000LL) next = now;
        } else {
            struct timespec ts = { (time_t)(next / 1000000000LL), (long)(next % 1000000000LL) };
            clock_nanosleep(CLOCK_MONOTONIC, TIMER_ABSTIME, &ts, NULL);
        }
    }
    return 0;
}

JNIEXPORT void JNICALL
Java_com_pocket6502_kegsspike_MainActivity_nativeStop(JNIEnv *e, jobject t) {
    (void)e; (void)t;
    atomic_store(&s_stop, 1);
}

// ---- UI thread ----

// Called once per display vsync. Copies the latest frame into [bitmap] if
// there is a new one; returns how many frames it moved past (0 = nothing
// new, 1 = the next frame, 2+ = frames that were never shown).
JNIEXPORT jint JNICALL
Java_com_pocket6502_kegsspike_MainActivity_nativeTakeFrame(JNIEnv *env, jobject thiz,
        jobject bitmap, jint lastSeq) {
    (void)thiz;
    unsigned seq = atomic_load(&s_ready_seq);
    if ((jint)seq == lastSeq || !s_ready) return 0;
    AndroidBitmapInfo info;
    void *pixels;
    if (AndroidBitmap_getInfo(env, bitmap, &info) != 0 ||
        AndroidBitmap_lockPixels(env, bitmap, &pixels) != 0) return 0;
    int w = s_w < (int)info.width ? s_w : (int)info.width;
    int h = s_h < (int)info.height ? s_h : (int)info.height;
    pthread_mutex_lock(&s_frame_lock);
    seq = atomic_load(&s_ready_seq);
    for (int y = 0; y < h; y++) {
        memcpy((char *)pixels + (size_t)y * info.stride, s_ready + (size_t)y * s_w,
               (size_t)w * 4);
    }
    pthread_mutex_unlock(&s_frame_lock);
    AndroidBitmap_unlockPixels(env, bitmap);
    return (jint)(seq - (unsigned)lastSeq);
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_kegsspike_MainActivity_nativeFrameSeq(JNIEnv *e, jobject t) {
    (void)e; (void)t;
    return (jint)atomic_load(&s_ready_seq);
}

// x, y in frame pixels (0..a2_width, 0..a2_height); KEGS wants Apple
// coordinates without the border.
JNIEXPORT void JNICALL
Java_com_pocket6502_kegsspike_MainActivity_nativeMouse(JNIEnv *e, jobject t,
        jint x, jint y, jboolean down) {
    (void)e; (void)t;
    atomic_store(&s_mouse_x, x - BASE_MARGIN_LEFT);
    atomic_store(&s_mouse_y, y - BASE_MARGIN_TOP);
    atomic_store(&s_mouse_down, down ? 1 : 0);
    atomic_store(&s_mouse_dirty, 1);
}

JNIEXPORT void JNICALL
Java_com_pocket6502_kegsspike_MainActivity_nativeMouseMove(JNIEnv *e, jobject t,
        jint dx, jint dy, jboolean down) {
    (void)e; (void)t;
    kegs_machine_pad(dx, dy, down ? 1 : 0);
}

JNIEXPORT void JNICALL
Java_com_pocket6502_kegsspike_MainActivity_nativeMouseSync(JNIEnv *e, jobject t) {
    (void)e; (void)t;
    kegs_machine_pad_sync();
}

JNIEXPORT void JNICALL
Java_com_pocket6502_kegsspike_MainActivity_nativeSetPaused(JNIEnv *e, jobject t,
        jboolean paused) {
    (void)e; (void)t;
    atomic_store(&s_paused, paused);
    if (!s_stream) return;
    if (paused) AAudioStream_requestPause(s_stream);
    else AAudioStream_requestStart(s_stream);
}

// ---- keyboard (UI thread; queued for the emulator thread) ----

// Android key code down/up. Returns false if the IIgs has no such key, so
// the app lets Android handle it (Back, volume ...).
JNIEXPORT jboolean JNICALL
Java_com_pocket6502_kegsspike_MainActivity_nativeAndroidKey(JNIEnv *e, jobject t,
        jint keycode, jboolean up) {
    (void)e; (void)t;
    int a2 = kegs_a2code_for_android_key(keycode);
    if (a2 < 0) return JNI_FALSE;
    kegs_machine_key(a2, up);
    return JNI_TRUE;
}

// Whether the IIgs has this Android key (nothing is pressed).
JNIEXPORT jboolean JNICALL
Java_com_pocket6502_kegsspike_MainActivity_nativeIsIigsKey(JNIEnv *e, jobject t, jint keycode) {
    (void)e; (void)t;
    return kegs_a2code_for_android_key(keycode) >= 0 ? JNI_TRUE : JNI_FALSE;
}

// An IIgs key (ADB code) down/up, for the on-screen buttons.
JNIEXPORT void JNICALL
Java_com_pocket6502_kegsspike_MainActivity_nativeKey(JNIEnv *e, jobject t,
        jint a2code, jboolean up) {
    (void)e; (void)t;
    kegs_machine_key(a2code, up);
}

// Text from the soft keyboard, one character at a time.
JNIEXPORT void JNICALL
Java_com_pocket6502_kegsspike_MainActivity_nativeType(JNIEnv *e, jobject t, jint ch) {
    (void)e; (void)t;
    kegs_machine_type(ch);
}

JNIEXPORT void JNICALL
Java_com_pocket6502_kegsspike_MainActivity_nativeCtrlReset(JNIEnv *e, jobject t,
        jboolean reboot) {
    (void)e; (void)t;
    kegs_machine_ctrl_reset(reboot);
}

// Switch the IIgs off and on with [rom], [disk] in [slot] and [disk2] (""
// for none) in [slot2] (done on the emulator thread before its next frame).
JNIEXPORT void JNICALL
Java_com_pocket6502_kegsspike_MainActivity_nativeNewMachine(JNIEnv *env, jobject t,
        jstring jrom, jstring jdisk, jint slot, jstring jdisk2, jint slot2) {
    (void)t;
    const char *rom = (*env)->GetStringUTFChars(env, jrom, 0);
    const char *disk = (*env)->GetStringUTFChars(env, jdisk, 0);
    const char *disk2 = (*env)->GetStringUTFChars(env, jdisk2, 0);
    pthread_mutex_lock(&s_media_lock);
    snprintf(s_rom, sizeof s_rom, "%s", rom);
    snprintf(s_disk, sizeof s_disk, "%s", disk);
    snprintf(s_disk2, sizeof s_disk2, "%s", disk2);
    s_slot = slot;
    s_slot2 = slot2;
    pthread_mutex_unlock(&s_media_lock);
    (*env)->ReleaseStringUTFChars(env, jrom, rom);
    (*env)->ReleaseStringUTFChars(env, jdisk, disk);
    (*env)->ReleaseStringUTFChars(env, jdisk2, disk2);
    atomic_store(&s_new_machine, 1);
}
