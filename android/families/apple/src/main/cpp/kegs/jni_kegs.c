// JNI for the Apple IIgs engine (KEGS): com.pocket6502.apple.core.KegsNative,
// wrapped by KegsBridge (an Engine). See IIGS_DESIGN.md section 3.
//
// Threads, like the AppleWin side (applewin/jni_lifecycle.cpp):
// - nativeInit / nativeStop / disk calls come from the app's control thread.
// - nativeRun starts the emulator thread: one KEGS frame per 1/VBL_RATE s
//   (59.92 Hz) on its own clock.
// - The render thread takes finished frames (nativeCopyFrameToBitmap).
// - Input (keys, joystick, mouse) goes through kegs_machine.c's queues and
//   can come from any thread.
// KEGS itself isn't thread-safe: every call into it holds s_emu_lock (the
// emulator thread holds it for each frame).
//
// KEGS can be initialised only once per process (kegs_init); a later
// machine is a new one in the running KEGS (kegs_machine_new).

#include <jni.h>
#include <android/bitmap.h>
#include <android/log.h>
#include <aaudio/AAudio.h>
#include <pthread.h>
#include <stdatomic.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>
#include <time.h>
#include "android_sound_driver.h"
#include "kegs_globals.h"
#include "kegs_machine.h"
#include "kegs_state.h"

#define TAG "Pocket6502Kegs"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, TAG, __VA_ARGS__)

static pthread_mutex_t s_emu_lock = PTHREAD_MUTEX_INITIALIZER;
static int s_kegs_started;           // kegs_init done (once per process)
static atomic_bool s_machine;        // a machine is set up (init .. stop)
static atomic_bool s_running, s_stop, s_paused;
static pthread_t s_thread;

static pthread_mutex_t s_error_lock = PTHREAD_MUTEX_INITIALIZER;
static char s_error[512];

static void set_error(const char *fmt, ...) __attribute__((format(printf, 1, 2)));
static void set_error(const char *fmt, ...) {
    va_list ap;
    va_start(ap, fmt);
    pthread_mutex_lock(&s_error_lock);
    vsnprintf(s_error, sizeof s_error, fmt, ap);
    pthread_mutex_unlock(&s_error_lock);
    va_end(ap);
    LOGW("%s", s_error);
}

static int64_t now_ns(void) {
    struct timespec t;
    clock_gettime(CLOCK_MONOTONIC, &t);
    return (int64_t)t.tv_sec * 1000000000LL + t.tv_nsec;
}

// ---- frames: emulator thread -> render thread ----
// KEGS draws into g_mainwin_kimage; each finished frame is copied to
// s_ready. The pixels are R, G, B, A in memory (KEGS's colour masks are set
// for that), which is Android's ARGB_8888 bitmap layout.

static pthread_mutex_t s_frame_lock = PTHREAD_MUTEX_INITIALIZER;
static word32 *s_ready;             // room for the frame with its border, the larger
static int s_w, s_h;                // the frame now (kegs_machine_frame_size)
static int s_border = 1;            // VIEW > BORDER; under s_frame_lock
static unsigned s_ready_seq, s_taken_seq;   // under s_frame_lock

// KEGS leaves the alpha byte 0 in its picture (video_set_alpha_mask only
// reaches its scaled window output), so kegs_machine_copy_frame makes each
// pixel opaque: transparent pixels make SET AS PICTURE's JPEG black. It
// also centres the Apple II modes, and leaves the border out if it's
// hidden (kegs_machine.h). Under s_emu_lock.
static void publish_frame(void) {
    pthread_mutex_lock(&s_frame_lock);
    if (s_ready) {
        kegs_machine_copy_frame(s_ready, s_border);
        s_ready_seq++;
    }
    pthread_mutex_unlock(&s_frame_lock);
}

// ---- sound ----
// One AAudio stream, opened with the first machine and kept; paused while
// no machine runs or the machine is paused. When the output changes
// (headphones in or out, Bluetooth), AAudio disconnects the stream and it
// is opened again. s_stream is under s_audio_lock: the control thread
// starts and pauses it, the emulator thread reads its glitch count, and a
// thread of its own reopens it.

static pthread_mutex_t s_audio_lock = PTHREAD_MUTEX_INITIALIZER;
static AAudioStream *s_stream;
static int32_t s_closed_xruns;        // glitches of the streams closed so far
static atomic_int s_volume = 100;     // percent
static atomic_bool s_muted;

static aaudio_data_callback_result_t audio_cb(AAudioStream *st, void *user,
                                              void *data, int32_t frames) {
    (void)st; (void)user;
    short *out = data;
    int got = kegs_audio_read(out, frames);
    if (got < frames) memset(out + got * 2, 0, (size_t)(frames - got) * 4);
    int vol = atomic_load(&s_muted) ? 0 : atomic_load(&s_volume);
    if (vol < 100) {
        for (int i = 0; i < got * 2; i++) out[i] = (short)(out[i] * vol / 100);
    }
    return AAUDIO_CALLBACK_RESULT_CONTINUE;
}

static void audio_error_cb(AAudioStream *stream, void *user, aaudio_result_t error);

// Under s_audio_lock.
static void open_stream(void) {
    AAudioStreamBuilder *b;
    if (AAudio_createStreamBuilder(&b) != AAUDIO_OK) return;
    AAudioStreamBuilder_setFormat(b, AAUDIO_FORMAT_PCM_I16);
    AAudioStreamBuilder_setChannelCount(b, 2);
    AAudioStreamBuilder_setSampleRate(b, 48000);
    AAudioStreamBuilder_setPerformanceMode(b, AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
    AAudioStreamBuilder_setDataCallback(b, audio_cb, NULL);
    AAudioStreamBuilder_setErrorCallback(b, audio_error_cb, NULL);
    aaudio_result_t opened = AAudioStreamBuilder_openStream(b, &s_stream);
    AAudioStreamBuilder_delete(b);
    if (opened != AAUDIO_OK) {
        s_stream = NULL;
        LOGW("audio: no stream (%s)", AAudio_convertResultToText(opened));
    } else {
        LOGI("audio: %d Hz, burst %d frames, buffer %d of %d frames",
             AAudioStream_getSampleRate(s_stream), AAudioStream_getFramesPerBurst(s_stream),
             AAudioStream_getBufferSizeInFrames(s_stream),
             AAudioStream_getBufferCapacityInFrames(s_stream));
    }
}

// Plays only while a machine runs unpaused. Under s_audio_lock.
static void play_or_pause_stream(void) {
    if (!s_stream) return;
    if (atomic_load(&s_running) && !atomic_load(&s_paused)) {
        AAudioStream_requestStart(s_stream);
    } else {
        AAudioStream_requestPause(s_stream);
    }
}

static void open_audio(void) {
    pthread_mutex_lock(&s_audio_lock);
    if (!s_stream) open_stream();
    pthread_mutex_unlock(&s_audio_lock);
}

static void update_audio(void) {
    pthread_mutex_lock(&s_audio_lock);
    play_or_pause_stream();
    pthread_mutex_unlock(&s_audio_lock);
}

// Every glitch of the audio layer since the app started, reopens included.
static int32_t audio_xruns(void) {
    pthread_mutex_lock(&s_audio_lock);
    int32_t n = s_closed_xruns + (s_stream ? AAudioStream_getXRunCount(s_stream) : 0);
    pthread_mutex_unlock(&s_audio_lock);
    return n;
}

// [lost]'s output went: a new stream, playing or paused as the machine is.
// Unless [lost] was already replaced.
static void *reopen_audio(void *lost) {
    pthread_mutex_lock(&s_audio_lock);
    if (s_stream == lost) {
        s_closed_xruns += AAudioStream_getXRunCount(s_stream);
        AAudioStream_close(s_stream);
        s_stream = NULL;
        open_stream();
        play_or_pause_stream();
    }
    pthread_mutex_unlock(&s_audio_lock);
    return NULL;
}

// AAudio's own thread, which mustn't close the stream: a new thread does.
static void audio_error_cb(AAudioStream *stream, void *user, aaudio_result_t error) {
    (void)user;
    LOGW("audio stream error %d (%s)", error, AAudio_convertResultToText(error));
    if (error != AAUDIO_ERROR_DISCONNECTED) return;
    pthread_t t;
    if (pthread_create(&t, NULL, reopen_audio, stream) == 0) pthread_detach(t);
}

// Once a second on the emulator thread: how the sound went (see
// KegsAudioStats) and how late frames ran. Every second for the first 30
// after a machine starts (a boot's loading, then a game's start-up music),
// then only when something went wrong. For the stutter in IIGS_DESIGN.md
// section 12: short reads with late frames point at the emulator thread;
// short reads without them, at the clocks drifting; xruns, at the audio
// layer below the app.
#define AUDIO_LOG_ALWAYS_SECONDS 30
static int s_audio_log_seconds;     // since the machine started
static int s_late_frames;           // frames that ended after their slot
static int64_t s_slowest_frame_ns;

static int32_t s_last_xruns;        // the stream's glitch count at the last log

static void log_audio_second(void) {
    KegsAudioStats a;
    kegs_audio_take_stats(&a);
    // The audio layer's own glitches (missed deadlines below the app).
    int32_t xruns_now = audio_xruns();
    int32_t xruns = xruns_now - s_last_xruns;
    s_last_xruns = xruns_now;
    int always = s_audio_log_seconds++ < AUDIO_LOG_ALWAYS_SECONDS;
    if (always || a.short_reads || a.dropped || xruns > 0) {
        LOGI("audio %ds: %u reads, %u short (%u frames silent), %u dropped, "
             "fill %u (min %u), %d late frames, slowest %.1f ms, %d xruns; "
             "KEGS: %u sound + %u silent frames, %u gaps",
             s_audio_log_seconds, a.reads, a.short_reads, a.missing, a.dropped,
             a.fill, a.min_fill, s_late_frames, s_slowest_frame_ns / 1e6, xruns,
             a.sound_frames, a.silent_frames, a.silent_gaps);
    }
    s_late_frames = 0;
    s_slowest_frame_ns = 0;
}

// ---- emulator thread ----

// One frame as the app runs it: the touchpad's moves, KEGS, the picture.
// Under s_emu_lock.
static int run_frame(void) {
    kegs_machine_pad_frame();
    int ret = kegs_machine_frame();
    publish_frame();
    return ret;
}

static void *emu_thread(void *arg) {
    (void)arg;
    const int64_t period = (int64_t)(1e9 / VBL_RATE);   // 16.69 ms
    int64_t next = now_ns();
    int frames_this_second = 0;
    while (!atomic_load(&s_stop)) {
        if (atomic_load(&s_paused)) {
            struct timespec ts = { 0, 20000000 };
            nanosleep(&ts, NULL);
            next = now_ns();
            continue;
        }
        int64_t started = now_ns();
        pthread_mutex_lock(&s_emu_lock);
        int ret = run_frame();
        pthread_mutex_unlock(&s_emu_lock);
        if (ret) {
            // KEGS hit a fatal error; the picture stays as it was.
            set_error("The IIgs stopped (KEGS error %d)", ret);
            break;
        }
        next += period;
        int64_t now = now_ns();
        if (now - started > s_slowest_frame_ns) s_slowest_frame_ns = now - started;
        if (++frames_this_second >= (int)VBL_RATE) {
            frames_this_second = 0;
            log_audio_second();
        }
        if (now > next) {
            s_late_frames++;
            // Far behind (app was in the background, heavy load): don't burst.
            if (now - next > 250000000LL) next = now;
        } else {
            struct timespec ts = { (time_t)(next / 1000000000LL), (long)(next % 1000000000LL) };
            clock_nanosleep(CLOCK_MONOTONIC, TIMER_ABSTIME, &ts, NULL);
        }
    }
    return NULL;
}

static void stop_thread(void) {
    if (!atomic_load(&s_running)) return;
    atomic_store(&s_stop, 1);
    pthread_join(s_thread, NULL);
    atomic_store(&s_running, 0);
    update_audio();
}

// ---- lifecycle (control thread) ----

// First machine: start KEGS with [rom]; config.kegs and kegs.log live in
// [dir]. Returns 0 on success.
static int start_kegs(const char *dir, const char *rom) {
    char path[1024];
    mkdir(dir, 0700);
    // KEGS logs with printf: keep it in a file that can be pulled with adb.
    snprintf(path, sizeof path, "%s/kegs.log", dir);
    if (freopen(path, "w", stdout)) setvbuf(stdout, NULL, _IOLBF, 0);

    // config.kegs keeps the battery RAM KEGS saved last time (it rewrites
    // the file when the IIgs changes it); the disks are put in below.
    snprintf(path, sizeof path, "%s/config.kegs", dir);
    int ret = kegs_machine_start(path, rom);
    if (ret == 1) {
        set_error("Can't write %s", path);
        return -1;
    }
    if (ret != 0) {
        set_error("KEGS didn't start (error %d)", ret);
        return -1;
    }
    pthread_mutex_lock(&s_frame_lock);
    s_ready = calloc((size_t)g_mainwin_kimage.a2_width * g_mainwin_kimage.a2_height, 4);
    kegs_machine_frame_size(s_border, &s_w, &s_h);
    pthread_mutex_unlock(&s_frame_lock);
    open_audio();
    LOGI("KEGS started: frame %dx%d", s_w, s_h);
    return 0;
}

static void release_input(void) {
    kegs_machine_release_all_keys();
    kegs_machine_set_apple_keys(0);
    kegs_machine_set_paddle_axes(0, 0);
    kegs_machine_set_paddle_buttons(0);
    kegs_machine_pad(0, 0, 0);          // mouse button up
}

static void stop_machine(void) {
    stop_thread();
    if (!atomic_load(&s_machine)) return;
    atomic_store(&s_machine, 0);
    release_input();
    pthread_mutex_lock(&s_emu_lock);
    kegs_machine_cancel_paste();
    do_reset();                         // motors off, then write disks back
    kegs_machine_eject_all();
    pthread_mutex_unlock(&s_emu_lock);
    pthread_mutex_lock(&s_frame_lock);
    s_taken_seq = s_ready_seq;          // nothing to show until the next machine
    pthread_mutex_unlock(&s_frame_lock);
}

static const char *jstr(JNIEnv *env, jobjectArray arr, int i, jstring *keep) {
    *keep = (jstring)(*env)->GetObjectArrayElement(env, arr, i);
    return *keep ? (*env)->GetStringUTFChars(env, *keep, NULL) : NULL;
}

// Starts a IIgs with [rom], its files in [dir]. [paths][i] goes in slot
// [slots][i] drive [drives][i] (0-based); KegsBridge works out where.
JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeInit(JNIEnv *env, jclass cls, jstring jdir,
        jstring jrom, jobjectArray jpaths, jintArray jslots, jintArray jdrives) {
    (void)cls;
    stop_machine();
    const char *dir = (*env)->GetStringUTFChars(env, jdir, NULL);
    const char *rom = (*env)->GetStringUTFChars(env, jrom, NULL);
    int ret = 0;
    if (!s_kegs_started) {
        ret = start_kegs(dir, rom);
        if (ret == 0) s_kegs_started = 1;
    }
    if (ret == 0) {
        int n = (*env)->GetArrayLength(env, jpaths);
        jint *slots = (*env)->GetIntArrayElements(env, jslots, NULL);
        jint *drives = (*env)->GetIntArrayElements(env, jdrives, NULL);
        pthread_mutex_lock(&s_emu_lock);
        // Switch the IIgs off and on: new ROM, fresh RAM, battery RAM kept.
        kegs_machine_new(rom, NULL, 0, NULL, 0);
        int boot_slot = 0;              // 0: the ROM scans (no disk)
        for (int i = 0; i < n; i++) {
            jstring keep;
            const char *p = jstr(env, jpaths, i, &keep);
            if (p) {
                kegs_machine_insert(slots[i], drives[i], p);
                LOGI("slot %d drive %d: %s", slots[i], drives[i] + 1, p);
                // The first disk (the app's D1, else D2, else HD) boots.
                if (!boot_slot) boot_slot = slots[i];
                (*env)->ReleaseStringUTFChars(env, keep, p);
            }
            if (keep) (*env)->DeleteLocalRef(env, keep);
        }
        // Boot what's in the drives: without it a 5.25" disk never boots
        // (the ROM's scan tries slot 7, then 5, not 6).
        kegs_machine_set_startup_slot(boot_slot);
        pthread_mutex_unlock(&s_emu_lock);
        (*env)->ReleaseIntArrayElements(env, jslots, slots, JNI_ABORT);
        (*env)->ReleaseIntArrayElements(env, jdrives, drives, JNI_ABORT);
        atomic_store(&s_machine, 1);
        LOGI("new machine: ROM %02d (%s), startup slot %d", g_rom_version, rom,
             kegs_machine_startup_slot());
    }
    (*env)->ReleaseStringUTFChars(env, jdir, dir);
    (*env)->ReleaseStringUTFChars(env, jrom, rom);
    return ret;
}

JNIEXPORT void JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeRun(JNIEnv *env, jclass cls) {
    (void)env; (void)cls;
    if (!atomic_load(&s_machine) || atomic_load(&s_running)) return;
    atomic_store(&s_stop, 0);
    // A fresh audio log (log_audio_second) for this run; the thread isn't
    // running yet, so no lock is needed.
    KegsAudioStats discard;
    kegs_audio_take_stats(&discard);
    s_audio_log_seconds = 0;
    s_late_frames = 0;
    s_slowest_frame_ns = 0;
    s_last_xruns = audio_xruns();
    if (pthread_create(&s_thread, NULL, emu_thread, NULL) != 0) {
        set_error("Can't start the emulator thread");
        return;
    }
    atomic_store(&s_running, 1);
    update_audio();
}

JNIEXPORT void JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeStop(JNIEnv *env, jclass cls) {
    (void)env; (void)cls;
    stop_machine();
}

JNIEXPORT void JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeSetPaused(JNIEnv *env, jclass cls, jboolean paused) {
    (void)env; (void)cls;
    if (paused) release_input();
    atomic_store(&s_paused, paused ? 1 : 0);
    update_audio();
}

// RESET: Ctrl-Reset, as on the IIgs keyboard.
JNIEXPORT void JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeReset(JNIEnv *env, jclass cls) {
    (void)env; (void)cls;
    if (!atomic_load(&s_machine)) return;
    release_input();
    pthread_mutex_lock(&s_emu_lock);
    kegs_machine_cancel_paste();
    pthread_mutex_unlock(&s_emu_lock);
    kegs_machine_ctrl_reset(0);
}

JNIEXPORT jstring JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeGetLastError(JNIEnv *env, jclass cls) {
    (void)cls;
    pthread_mutex_lock(&s_error_lock);
    jstring s = (*env)->NewStringUTF(env, s_error);
    pthread_mutex_unlock(&s_error_lock);
    return s;
}

// ---- frames (render thread) ----

// As AppleWinBridge: (w << 16) | h when copied, 0 when there's nothing new
// (or no machine), -((w << 16) | h) when [bitmap] is the wrong size.
JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeCopyFrameToBitmap(JNIEnv *env, jclass cls,
        jobject bitmap, jboolean force) {
    (void)cls;
    if (!bitmap || !atomic_load(&s_machine)) return 0;
    AndroidBitmapInfo info;
    if (AndroidBitmap_getInfo(env, bitmap, &info) != 0) return 0;
    pthread_mutex_lock(&s_frame_lock);
    jint dims = (jint)((s_w << 16) | (s_h & 0xffff));
    jint result = 0;
    if (!s_ready || s_ready_seq == 0) {
        result = 0;
    } else if ((int)info.width != s_w || (int)info.height != s_h ||
               info.format != ANDROID_BITMAP_FORMAT_RGBA_8888) {
        result = -dims;
    } else if (force || s_ready_seq != s_taken_seq) {
        void *pixels;
        if (AndroidBitmap_lockPixels(env, bitmap, &pixels) == 0) {
            for (int y = 0; y < s_h; y++) {
                memcpy((char *)pixels + (size_t)y * info.stride, s_ready + (size_t)y * s_w,
                       (size_t)s_w * 4);
            }
            AndroidBitmap_unlockPixels(env, bitmap);
            s_taken_seq = s_ready_seq;
            result = dims;
        }
    }
    pthread_mutex_unlock(&s_frame_lock);
    return result;
}

// [width, height, pixels...] of the latest frame, pixels as Android color
// ints (0xAARRGGBB, for Bitmap.setPixels).
JNIEXPORT jintArray JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeSnapshotFrame(JNIEnv *env, jclass cls) {
    (void)cls;
    if (!atomic_load(&s_machine)) return NULL;
    pthread_mutex_lock(&s_frame_lock);
    jintArray result = NULL;
    if (s_ready && s_ready_seq != 0) {
        size_t n = (size_t)s_w * s_h;
        jint *px = malloc(n * sizeof(jint));
        if (px) {
            for (size_t i = 0; i < n; i++) {
                word32 v = s_ready[i];                       // 0xAABBGGRR
                px[i] = (jint)((v & 0xff00ff00u) | ((v & 0xff) << 16) | ((v >> 16) & 0xff));
            }
            result = (*env)->NewIntArray(env, (jsize)(n + 2));
            if (result) {
                jint dims[2] = { s_w, s_h };
                (*env)->SetIntArrayRegion(env, result, 0, 2, dims);
                (*env)->SetIntArrayRegion(env, result, 2, (jsize)n, px);
            }
            free(px);
        }
    }
    pthread_mutex_unlock(&s_frame_lock);
    return result;
}

// ---- input (any thread) ----

JNIEXPORT void JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeKeyDown(JNIEnv *env, jclass cls, jlong token,
        jint apple_key) {
    (void)env; (void)cls;
    kegs_machine_apple_key_down(token, apple_key);
}

JNIEXPORT void JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeKeyUp(JNIEnv *env, jclass cls, jlong token) {
    (void)env; (void)cls;
    kegs_machine_apple_key_up(token);
}

JNIEXPORT void JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeReleaseAllKeys(JNIEnv *env, jclass cls) {
    (void)env; (void)cls;
    kegs_machine_release_all_keys();
}

JNIEXPORT void JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeSetCapsLock(JNIEnv *env, jclass cls, jboolean on) {
    (void)env; (void)cls;
    kegs_machine_set_caps_lock(on);
}

// VIEW > BORDER: the frames from now on have KEGS's border, or are only the
// screen. The frame waiting is made again at the new size, so a paused
// machine shows the change too (the renderer takes the new size from
// nativeCopyFrameToBitmap). Before the first machine: kept for it.
JNIEXPORT void JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeSetShowBorder(JNIEnv *env, jclass cls, jboolean on) {
    (void)env; (void)cls;
    pthread_mutex_lock(&s_emu_lock);    // KEGS's picture holds still
    pthread_mutex_lock(&s_frame_lock);
    s_border = on ? 1 : 0;
    if (s_ready) {
        kegs_machine_frame_size(s_border, &s_w, &s_h);
        if (s_ready_seq != 0) {
            kegs_machine_copy_frame(s_ready, s_border);
            s_ready_seq++;
        }
    }
    pthread_mutex_unlock(&s_frame_lock);
    pthread_mutex_unlock(&s_emu_lock);
}

// ---- paste (PastePort.start; paced in kegs_machine.c) ----

// [keys]: Apple key codes, RETURN as 0x0D (PasteText). Returns their
// number, or -1 when no IIgs is running.
JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativePasteText(JNIEnv *env, jclass cls, jbyteArray jkeys) {
    (void)cls;
    if (!jkeys || !atomic_load(&s_machine)) return -1;
    jsize n = (*env)->GetArrayLength(env, jkeys);
    jbyte *keys = (*env)->GetByteArrayElements(env, jkeys, NULL);
    if (!keys) return -1;
    pthread_mutex_lock(&s_emu_lock);
    int ret = atomic_load(&s_machine) ? kegs_machine_paste((const unsigned char *)keys, n) : -1;
    pthread_mutex_unlock(&s_emu_lock);
    (*env)->ReleaseByteArrayElements(env, jkeys, keys, JNI_ABORT);
    return ret;
}

JNIEXPORT void JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeCancelPaste(JNIEnv *env, jclass cls) {
    (void)env; (void)cls;
    pthread_mutex_lock(&s_emu_lock);
    kegs_machine_cancel_paste();
    pthread_mutex_unlock(&s_emu_lock);
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeGetPasteRemaining(JNIEnv *env, jclass cls) {
    (void)env; (void)cls;
    if (!atomic_load(&s_machine)) return -1;
    pthread_mutex_lock(&s_emu_lock);
    int left = kegs_machine_paste_remaining();
    pthread_mutex_unlock(&s_emu_lock);
    return left;
}

JNIEXPORT void JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeSetPaddleButtons(JNIEnv *env, jclass cls, jint mask) {
    (void)env; (void)cls;
    kegs_machine_set_paddle_buttons(atomic_load(&s_paused) ? 0 : mask);
}

JNIEXPORT void JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeSetAppleKeys(JNIEnv *env, jclass cls, jint mask) {
    (void)env; (void)cls;
    kegs_machine_set_apple_keys(atomic_load(&s_paused) ? 0 : mask);
}

JNIEXPORT void JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeSetPaddleAxes(JNIEnv *env, jclass cls, jfloat x,
        jfloat y) {
    (void)env; (void)cls;
    kegs_machine_set_paddle_axes(x, y);
}

// ---- settings ----

JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeGetMinSpeedPercent(JNIEnv *env, jclass cls) {
    (void)env; (void)cls;
    return KEGS_MIN_SPEED_PERCENT;
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeGetMaxSpeedPercent(JNIEnv *env, jclass cls) {
    (void)env; (void)cls;
    return KEGS_MAX_SPEED_PERCENT;
}

// Percent of a stock IIgs; see kegs_machine_set_speed_percent. Returns the
// percent now running, or -2 outside the range above.
JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeSetSpeedPercent(JNIEnv *env, jclass cls, jint percent) {
    (void)env; (void)cls;
    pthread_mutex_lock(&s_emu_lock);
    int running = kegs_machine_set_speed_percent(percent);
    pthread_mutex_unlock(&s_emu_lock);
    return running;
}

JNIEXPORT void JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeSetAudioMuted(JNIEnv *env, jclass cls, jboolean muted) {
    (void)env; (void)cls;
    atomic_store(&s_muted, muted ? 1 : 0);
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeSetSpeakerVolume(JNIEnv *env, jclass cls, jint percent) {
    (void)env; (void)cls;
    if (percent < 0 || percent > 100) return -2;
    atomic_store(&s_volume, percent);
    return percent;
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeSetMockingboardVolume(JNIEnv *env, jclass cls, jint percent) {
    (void)env; (void)cls;
    pthread_mutex_lock(&s_emu_lock);
    int set = kegs_machine_set_mockingboard_volume(percent);
    pthread_mutex_unlock(&s_emu_lock);
    return set;
}

// Slot 4 (the Mockingboard) in battery RAM: 1 on, 0 off, -1 not known yet.
JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeGetMockingboard(JNIEnv *env, jclass cls) {
    (void)env; (void)cls;
    if (!s_kegs_started) return -1;
    pthread_mutex_lock(&s_emu_lock);
    int on = kegs_machine_mockingboard();
    pthread_mutex_unlock(&s_emu_lock);
    return on;
}

// For the next machine: the ROM reads slot 4 at power-on. 0, or -1.
JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeSetMockingboard(JNIEnv *env, jclass cls, jboolean on) {
    (void)env; (void)cls;
    if (!s_kegs_started) return -1;
    pthread_mutex_lock(&s_emu_lock);
    int ret = kegs_machine_set_mockingboard(on);
    pthread_mutex_unlock(&s_emu_lock);
    return ret;
}

// ---- disks (control thread) ----

JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeInsertDisk(JNIEnv *env, jclass cls, jint slot,
        jint drive, jstring jpath) {
    (void)cls;
    if (!atomic_load(&s_machine)) return -1;
    const char *path = (*env)->GetStringUTFChars(env, jpath, NULL);
    pthread_mutex_lock(&s_emu_lock);
    kegs_machine_insert(slot, drive, path);
    pthread_mutex_unlock(&s_emu_lock);
    LOGI("insert: slot %d drive %d: %s", slot, drive + 1, path);
    (*env)->ReleaseStringUTFChars(env, jpath, path);
    return 0;
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeEjectDisk(JNIEnv *env, jclass cls, jint slot, jint drive) {
    (void)env; (void)cls;
    if (!atomic_load(&s_machine)) return -1;
    pthread_mutex_lock(&s_emu_lock);
    kegs_machine_eject(slot, drive);
    pthread_mutex_unlock(&s_emu_lock);
    return 0;
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeFlushDisks(JNIEnv *env, jclass cls) {
    (void)env; (void)cls;
    if (!atomic_load(&s_machine)) return -1;
    pthread_mutex_lock(&s_emu_lock);
    // Its frames run here, not paced: the emulator thread waits on the lock.
    int ret = kegs_machine_finish_disk_write(run_frame);
    if (ret) set_error("The IIgs stopped (KEGS error %d)", ret);
    kegs_machine_flush_all();
    pthread_mutex_unlock(&s_emu_lock);
    return 0;
}

// ---- save states (control thread; KEGS_SAVE_STATES.md) ----

// SaveStateResult (NativeSaveState, Engine.kt). A failed save leaves no file at
// [path]; a refused load leaves the machine as it was.
enum { STATE_OK = 0, STATE_NOT_RUNNING = -1, STATE_NO_FILE = -2, STATE_REFUSED = -3 };

JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeSaveState(JNIEnv *env, jclass cls, jstring jpath) {
    (void)cls;
    if (!atomic_load(&s_machine)) return STATE_NOT_RUNNING;
    const char *path = (*env)->GetStringUTFChars(env, jpath, NULL);
    if (!path) return STATE_NO_FILE;
    pthread_mutex_lock(&s_emu_lock);
    int ret = kegs_state_save(path);
    if (ret) set_error("%s", kegs_state_error());
    pthread_mutex_unlock(&s_emu_lock);
    (*env)->ReleaseStringUTFChars(env, jpath, path);
    return ret ? STATE_REFUSED : STATE_OK;
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeLoadState(JNIEnv *env, jclass cls, jstring jpath) {
    (void)cls;
    if (!atomic_load(&s_machine)) return STATE_NOT_RUNNING;
    const char *path = (*env)->GetStringUTFChars(env, jpath, NULL);
    if (!path) return STATE_NO_FILE;
    struct stat st;
    if (stat(path, &st) != 0) {
        (*env)->ReleaseStringUTFChars(env, jpath, path);
        return STATE_NO_FILE;
    }
    release_input();
    pthread_mutex_lock(&s_emu_lock);
    kegs_machine_cancel_paste();
    int ret = kegs_state_load(path);
    if (ret) set_error("%s", kegs_state_error());
    pthread_mutex_unlock(&s_emu_lock);
    (*env)->ReleaseStringUTFChars(env, jpath, path);
    return ret ? STATE_REFUSED : STATE_OK;
}

// WRITE PROTECT for [slot] drive [drive] (0-based): 0, -3 (empty), -4
// (KEGS opened it read-only, so it can't be turned off).
JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeSetWriteProtect(JNIEnv *env, jclass cls, jint slot,
        jint drive, jboolean on) {
    (void)env; (void)cls;
    if (!atomic_load(&s_machine)) return -1;
    pthread_mutex_lock(&s_emu_lock);
    int ret = kegs_machine_set_write_protect(slot, drive, on ? 1 : 0);
    pthread_mutex_unlock(&s_emu_lock);
    return ret;
}

JNIEXPORT jboolean JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeIsWriteProtected(JNIEnv *env, jclass cls, jint slot,
        jint drive) {
    (void)env; (void)cls;
    if (!atomic_load(&s_machine)) return JNI_FALSE;
    pthread_mutex_lock(&s_emu_lock);
    int on = kegs_machine_write_protected(slot, drive);
    pthread_mutex_unlock(&s_emu_lock);
    return on ? JNI_TRUE : JNI_FALSE;
}

// The drive pill: [light, track, side, selected] of [slot] drive [drive]
// (0-based; kegs_machine_drive_light), or null with no machine.
JNIEXPORT jintArray JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeDriveLight(JNIEnv *env, jclass cls, jint slot,
        jint drive) {
    (void)cls;
    if (!atomic_load(&s_machine)) return NULL;
    pthread_mutex_lock(&s_emu_lock);
    KegsDriveLight d = kegs_machine_drive_light(slot, drive);
    pthread_mutex_unlock(&s_emu_lock);
    jint values[4] = { d.light, d.track, d.side, d.selected };
    jintArray out = (*env)->NewIntArray(env, 4);
    if (out) (*env)->SetIntArrayRegion(env, out, 0, 4, values);
    return out;
}

// INPUT -> WORDS: [flags, columns, 24 x columns bytes] (kegs_machine_read_text_screen),
// or null with no machine.
JNIEXPORT jintArray JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeReadTextScreen(JNIEnv *env, jclass cls) {
    (void)cls;
    if (!atomic_load(&s_machine)) return NULL;
    int screen[KEGS_TEXT_SCREEN_MAX];
    pthread_mutex_lock(&s_emu_lock);
    int n = kegs_machine_read_text_screen(screen, KEGS_TEXT_SCREEN_MAX);
    pthread_mutex_unlock(&s_emu_lock);
    if (n <= 0) return NULL;
    jint values[KEGS_TEXT_SCREEN_MAX];
    for (int i = 0; i < n; i++) values[i] = (jint)screen[i];
    jintArray out = (*env)->NewIntArray(env, n);
    if (out) (*env)->SetIntArrayRegion(env, out, 0, n, values);
    return out;
}

// ---- mouse (any thread; queued for the emulator thread) ----

// Touchpad: move the pointer by [dx], [dy] (640x400 IIgs pixels) with the
// button [down]. A button change with no move is a click edge.
JNIEXPORT void JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeMouseMove(JNIEnv *env, jclass cls, jint dx, jint dy,
        jboolean down) {
    (void)env; (void)cls;
    if (!atomic_load(&s_machine) || atomic_load(&s_paused)) return;
    kegs_machine_pad(dx, dy, down ? 1 : 0);
}

// A finger touched the pad: take the pointer position from GS/OS first, so
// it doesn't jump (kegs_machine_pad_sync).
JNIEXPORT void JNICALL
Java_com_pocket6502_apple_core_KegsNative_nativeMouseSync(JNIEnv *env, jclass cls) {
    (void)env; (void)cls;
    if (!atomic_load(&s_machine)) return;
    kegs_machine_pad_sync();
}
