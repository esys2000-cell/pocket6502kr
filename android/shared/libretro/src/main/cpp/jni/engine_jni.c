// The engine process's side of the bridge (LibretroHost.kt): the host, its
// emulator thread, its sound and the frames' shared memory, for
// LibretroService. Work that must be the emulator thread's (a reset, a disk,
// a state) goes through runner_call; files are read and written on the
// caller's thread, so a frame never waits on storage. The same on the phone
// and in the PC tests: what differs is platform.h's and sound_out.h's.
#define _POSIX_C_SOURCE 200809L

#include <errno.h>
#include <fcntl.h>
#include <jni.h>
#include <pthread.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/mman.h>
#include <unistd.h>

#include "frame_buffer.h"
#include "lr_host.h"
#include "platform.h"
#include "runner.h"
#include "sound_out.h"
#include "strokes.h"
#include "typing.h"

// Beyond lr_result: what LibretroHost.load can say besides.
enum { LOAD_NO_FRAME_MEMORY = 100 };
// What a state save or load did (LibretroHost.kt).
enum { STATE_DONE = 0, STATE_NO_FILE, STATE_REFUSED, STATE_NOT_WRITTEN };

static int frames_fd = -1;
static void *frames_memory;
static size_t frames_size;

static pthread_mutex_t message_lock = PTHREAD_MUTEX_INITIALIZER;
static char last_message[512];

static void on_log(lr_log_level level, const char *message) {
    platform_log(level, message);
    if (level < LR_LOG_WARN) return;
    pthread_mutex_lock(&message_lock);
    snprintf(last_message, sizeof last_message, "%s", message);
    pthread_mutex_unlock(&message_lock);
}

static void clear_message(void) {
    pthread_mutex_lock(&message_lock);
    last_message[0] = '\0';
    pthread_mutex_unlock(&message_lock);
}

static bool make_frame_memory(void) {
    frames_size = lr_frame_region_size();
    frames_fd = platform_shared_memory("pocket-frames", frames_size);
    if (frames_fd < 0) return false;
    frames_memory = mmap(NULL, frames_size, PROT_READ | PROT_WRITE, MAP_SHARED, frames_fd, 0);
    if (frames_memory == MAP_FAILED) {
        frames_memory = NULL;
        return false;
    }
    fb_region *region = fb_init(frames_memory, frames_size);
    if (!region) return false;
    lr_set_frame_region(region);
    return true;
}

static void free_frame_memory(void) {
    if (frames_memory) munmap(frames_memory, frames_size);
    if (frames_fd >= 0) close(frames_fd);
    frames_memory = NULL;
    frames_fd = -1;
}

static const char *chars(JNIEnv *env, jstring s) { return (*env)->GetStringUTFChars(env, s, NULL); }

// Java's option keys and values as lr_options, held until release_options.
typedef struct {
    lr_option *options;
    jstring *held;  // each option's key and value
    size_t n;
} java_options;

static bool get_options(JNIEnv *env, jobjectArray keys, jobjectArray values, java_options *out) {
    jsize n = (*env)->GetArrayLength(env, keys);
    out->n = (size_t)n;
    out->options = calloc(n ? (size_t)n : 1, sizeof *out->options);
    out->held = calloc(n ? (size_t)n * 2 : 1, sizeof *out->held);
    if (!out->options || !out->held) {
        free(out->options);
        free(out->held);
        on_log(LR_LOG_ERROR, "out of memory");
        return false;
    }
    for (jsize i = 0; i < n; i++) {
        out->held[2 * i] = (*env)->GetObjectArrayElement(env, keys, i);
        out->held[2 * i + 1] = (*env)->GetObjectArrayElement(env, values, i);
        out->options[i].key = chars(env, out->held[2 * i]);
        out->options[i].value = chars(env, out->held[2 * i + 1]);
    }
    return true;
}

static void release_options(JNIEnv *env, java_options *options) {
    for (size_t i = 0; i < options->n; i++) {
        (*env)->ReleaseStringUTFChars(env, options->held[2 * i], options->options[i].key);
        (*env)->ReleaseStringUTFChars(env, options->held[2 * i + 1], options->options[i].value);
        (*env)->DeleteLocalRef(env, options->held[2 * i]);
        (*env)->DeleteLocalRef(env, options->held[2 * i + 1]);
    }
    free(options->held);
    free(options->options);
}

// The core's sound, but while a load runs frames back to back: played, it
// would be a rush of noise, faster than the device takes it.
static void on_audio(const int16_t *samples, size_t frames) {
    if (!runner_loading()) sound_out_write(samples, frames);
}

JNIEXPORT jint JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeLoad(
        JNIEnv *env, jobject self, jstring core, jstring content, jstring system, jstring save, jobjectArray keys,
        jobjectArray values, jintArray typing, jint loading_lights) {
    (void)self;
    clear_message();
    java_options options;
    if (!get_options(env, keys, values, &options)) return LR_REFUSED;
    const char *core_path = chars(env, core), *system_dir = chars(env, system), *save_dir = chars(env, save);
    lr_config config = {core_path, system_dir, save_dir, on_log, on_audio, options.options, options.n};
    lr_result opened = lr_open(&config);
    (*env)->ReleaseStringUTFChars(env, core, core_path);
    (*env)->ReleaseStringUTFChars(env, system, system_dir);
    (*env)->ReleaseStringUTFChars(env, save, save_dir);
    release_options(env, &options);
    if (opened != LR_OK) return opened;

    const char *path = chars(env, content);
    lr_result loaded = lr_load_game(path);
    (*env)->ReleaseStringUTFChars(env, content, path);
    if (loaded != LR_OK) return loaded;
    if (!make_frame_memory()) {
        on_log(LR_LOG_ERROR, strerror(errno));
        return LOAD_NO_FRAME_MEMORY;
    }

    typing_stroke table[TYPING_TABLE_SIZE];
    jint *pairs = (*env)->GetIntArrayElements(env, typing, NULL);
    for (int i = 0; i < TYPING_TABLE_SIZE; i++) {
        table[i].key = (uint16_t)pairs[2 * i];
        table[i].modifier = (uint16_t)pairs[2 * i + 1];
    }
    (*env)->ReleaseIntArrayElements(env, typing, pairs, JNI_ABORT);
    typing_init(table, lr_key);
    strokes_init(lr_key);
    runner_set_loading_lights((uint32_t)loading_lights);
    sound_out_open(lr_sample_rate());
    return LR_OK;
}

JNIEXPORT jstring JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeLastMessage(JNIEnv *env, jobject self) {
    (void)self;
    pthread_mutex_lock(&message_lock);
    jstring message = (*env)->NewStringUTF(env, last_message);
    pthread_mutex_unlock(&message_lock);
    return message;
}

JNIEXPORT jint JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeFramesFd(JNIEnv *env, jobject self) {
    (void)env;
    (void)self;
    return frames_fd;
}

JNIEXPORT jlong JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeFramesSize(JNIEnv *env, jobject self) {
    (void)env;
    (void)self;
    return (jlong)frames_size;
}

JNIEXPORT void JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeRun(JNIEnv *env, jobject self) {
    (void)env;
    (void)self;
    runner_start();
}

JNIEXPORT void JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeSetPaused(JNIEnv *env, jobject self,
                                                                                       jboolean paused) {
    (void)env;
    (void)self;
    runner_set_paused(paused);
}

JNIEXPORT void JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeDrawWhilePaused(JNIEnv *env, jobject self) {
    (void)env;
    (void)self;
    runner_draw_while_paused();
}

JNIEXPORT void JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeSetSpeed(JNIEnv *env, jobject self,
                                                                                      jint percent) {
    (void)env;
    (void)self;
    runner_set_speed(percent);
}

JNIEXPORT void JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeSetFastLoading(JNIEnv *env, jobject self,
                                                                                            jboolean on) {
    (void)env;
    (void)self;
    runner_set_fast_loading(on);
}

JNIEXPORT void JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeSetVolume(JNIEnv *env, jobject self,
                                                                                       jint percent) {
    (void)env;
    (void)self;
    sound_out_set_volume(percent);
}

JNIEXPORT void JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeSetMuted(JNIEnv *env, jobject self,
                                                                                      jboolean muted) {
    (void)env;
    (void)self;
    sound_out_set_muted(muted);
}

static void reset_job(void *context) {
    (void)context;
    lr_reset();
}

JNIEXPORT void JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeReset(JNIEnv *env, jobject self) {
    (void)env;
    (void)self;
    runner_call(reset_job, NULL);
}

typedef struct {
    const char *path;
    lr_result result;
} media_job;

static void insert_job(void *context) {
    media_job *job = context;
    job->result = lr_insert_file(job->path);
}

static void eject_job(void *context) {
    media_job *job = context;
    job->result = lr_eject();
}

JNIEXPORT jint JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeInsert(JNIEnv *env, jobject self,
                                                                                    jstring path) {
    (void)self;
    clear_message();
    media_job job = {chars(env, path), LR_OK};
    runner_call(insert_job, &job);
    (*env)->ReleaseStringUTFChars(env, path, job.path);
    return job.result;
}

JNIEXPORT jint JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeEject(JNIEnv *env, jobject self) {
    (void)env;
    (void)self;
    clear_message();
    media_job job = {NULL, LR_OK};
    runner_call(eject_job, &job);
    return job.result;
}

static void insert_tape_job(void *context) {
    media_job *job = context;
    job->result = lr_insert_tape(job->path);
}

static void eject_tape_job(void *context) {
    media_job *job = context;
    job->result = lr_eject_tape();
}

JNIEXPORT jint JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeInsertTape(JNIEnv *env, jobject self,
                                                                                        jstring path) {
    (void)self;
    clear_message();
    media_job job = {chars(env, path), LR_OK};
    runner_call(insert_tape_job, &job);
    (*env)->ReleaseStringUTFChars(env, path, job.path);
    return job.result;
}

JNIEXPORT jint JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeEjectTape(JNIEnv *env, jobject self) {
    (void)env;
    (void)self;
    clear_message();
    media_job job = {NULL, LR_OK};
    runner_call(eject_tape_job, &job);
    return job.result;
}

typedef struct {
    unsigned drive;
    unsigned sector;
    const uint8_t *bytes;
    size_t size;
    lr_result result;
} sector_read_job;

static void read_sector_as_job(void *context) {
    sector_read_job *job = context;
    job->result = lr_read_sector_as(job->drive, job->sector, job->bytes, job->size);
}

JNIEXPORT jint JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeReadSectorAs(JNIEnv *env, jobject self,
                                                                                         jint drive, jint sector,
                                                                                         jbyteArray bytes) {
    (void)self;
    clear_message();
    jsize n = (*env)->GetArrayLength(env, bytes);
    jbyte *data = (*env)->GetByteArrayElements(env, bytes, NULL);
    sector_read_job job = {(unsigned)drive, (unsigned)sector, (const uint8_t *)data, (size_t)n, LR_OK};
    runner_call(read_sector_as_job, &job);
    (*env)->ReleaseByteArrayElements(env, bytes, data, JNI_ABORT);
    return job.result;
}

typedef struct {
    enum pocket_tape_key key;
    lr_result result;
} tape_key_job;

static void press_tape_key_job(void *context) {
    tape_key_job *job = context;
    job->result = lr_press_tape_key(job->key);
}

JNIEXPORT jint JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativePressTapeKey(JNIEnv *env, jobject self,
                                                                                          jint key) {
    (void)env;
    (void)self;
    clear_message();
    tape_key_job job = {(enum pocket_tape_key)key, LR_OK};
    runner_call(press_tape_key_job, &job);
    return job.result;
}

typedef struct {
    bool has;
    enum pocket_tape_motion motion;
    unsigned counter;
} tape_deck_job;

static void tape_deck_job_run(void *context) {
    tape_deck_job *job = context;
    job->has = lr_tape_deck(&job->motion, &job->counter);
}

// The deck's motion and counter, read together between frames; null when the core has no deck.
JNIEXPORT jintArray JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeTapeDeck(JNIEnv *env, jobject self) {
    (void)self;
    tape_deck_job job = {0};
    runner_call(tape_deck_job_run, &job);
    if (!job.has) return NULL;
    jint both[2] = {(jint)job.motion, (jint)job.counter};
    jintArray out = (*env)->NewIntArray(env, 2);
    if (out) (*env)->SetIntArrayRegion(env, out, 0, 2, both);
    return out;
}

typedef struct {
    const char *space;
    size_t address;
    uint8_t *out;
    size_t size;
    lr_result result;
} memory_job;

static void read_memory_job(void *context) {
    memory_job *job = context;
    job->result = lr_read_memory(job->space, job->address, job->out, job->size);
}

// `size` bytes of the core's memory map from `address` in `space`, read
// between frames; null when one isn't in the map.
JNIEXPORT jbyteArray JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeReadMemory(
    JNIEnv *env, jobject self, jstring space, jlong address, jint size) {
    (void)self;
    if (address < 0 || size < 0) return NULL;
    uint8_t *out = malloc(size ? (size_t)size : 1);
    if (!out) return NULL;
    memory_job job = {chars(env, space), (size_t)address, out, (size_t)size, LR_OK};
    runner_call(read_memory_job, &job);
    (*env)->ReleaseStringUTFChars(env, space, job.space);
    jbyteArray result = NULL;
    if (job.result == LR_OK && (result = (*env)->NewByteArray(env, size)))
        (*env)->SetByteArrayRegion(env, result, 0, size, (const jbyte *)out);
    free(out);
    return result;
}

typedef struct {
    java_options options;
    lr_result result;
} options_job;

static void set_options_job(void *context) {
    options_job *job = context;
    job->result = lr_set_options(job->options.options, job->options.n);
}

JNIEXPORT jint JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeSetOptions(
    JNIEnv *env, jobject self, jobjectArray keys, jobjectArray values) {
    (void)self;
    clear_message();
    options_job job = {.result = LR_OK};
    if (!get_options(env, keys, values, &job.options)) return LR_REFUSED;
    runner_call(set_options_job, &job);
    release_options(env, &job.options);
    return job.result;
}

typedef struct {
    void *data;
    size_t size;
    lr_result result;
} state_job;

static void save_job(void *context) {
    state_job *job = context;
    job->size = lr_state_size();
    job->data = job->size ? malloc(job->size) : NULL;
    job->result = job->data ? lr_save_state(job->data, job->size) : LR_REFUSED;
}

static void load_job(void *context) {
    state_job *job = context;
    lr_finish_start();
    job->result = lr_load_state(job->data, job->size);
}

// Writes `data` to `path` whole or not at all: 0, or the errno that stopped it.
static int write_whole(const char *path, const void *data, size_t size) {
    char tmp[4096];
    if (snprintf(tmp, sizeof tmp, "%s.tmp", path) >= (int)sizeof tmp) return ENAMETOOLONG;
    int fd = open(tmp, O_WRONLY | O_CREAT | O_TRUNC | O_CLOEXEC, 0600);
    if (fd < 0) return errno;
    const uint8_t *p = data;
    size_t left = size;
    errno = 0;
    while (left > 0) {
        ssize_t n = write(fd, p, left);
        if (n < 0 && errno == EINTR) continue;
        if (n <= 0) break;
        p += n;
        left -= (size_t)n;
    }
    int error = left == 0 ? 0 : errno ? errno : EIO;
    if (!error && fsync(fd) != 0) error = errno;
    if (close(fd) != 0 && !error) error = errno;
    if (!error && rename(tmp, path) != 0) error = errno;
    if (error) unlink(tmp);
    return error;
}

JNIEXPORT jint JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeSaveState(JNIEnv *env, jobject self,
                                                                                       jstring path) {
    (void)self;
    clear_message();
    state_job job = {NULL, 0, LR_OK};
    runner_call(save_job, &job);
    jint result = STATE_REFUSED;
    if (job.result == LR_OK) {
        const char *file = chars(env, path);
        int error = write_whole(file, job.data, job.size);
        if (error) on_log(LR_LOG_ERROR, strerror(error));
        (*env)->ReleaseStringUTFChars(env, path, file);
        result = error ? STATE_NOT_WRITTEN : STATE_DONE;
    }
    free(job.data);
    return result;
}

static void *read_whole(const char *path, size_t *size) {
    FILE *f = fopen(path, "rbe");
    if (!f) return NULL;
    void *data = NULL;
    long length = fseek(f, 0, SEEK_END) == 0 ? ftell(f) : -1;
    if (length > 0 && fseek(f, 0, SEEK_SET) == 0 && (data = malloc((size_t)length))) {
        if (fread(data, 1, (size_t)length, f) == (size_t)length) {
            *size = (size_t)length;
        } else {
            free(data);
            data = NULL;
        }
    }
    fclose(f);
    return data;
}

JNIEXPORT jint JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeLoadState(JNIEnv *env, jobject self,
                                                                                       jstring path) {
    (void)self;
    clear_message();
    const char *file = chars(env, path);
    state_job job = {NULL, 0, LR_OK};
    job.data = read_whole(file, &job.size);
    (*env)->ReleaseStringUTFChars(env, path, file);
    if (!job.data) return STATE_NO_FILE;
    runner_call(load_job, &job);
    free(job.data);
    return job.result == LR_OK ? STATE_DONE : STATE_REFUSED;
}

JNIEXPORT void JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeKey(JNIEnv *env, jobject self, jint code,
                                                                                 jboolean down) {
    (void)env;
    (void)self;
    strokes_key((uint32_t)code, down);
}

JNIEXPORT void JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeJoypad(JNIEnv *env, jobject self,
                                                                                    jint port, jint buttons) {
    (void)env;
    (void)self;
    lr_set_joypad((unsigned)port, (uint16_t)buttons);
}

JNIEXPORT void JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeAnalog(JNIEnv *env, jobject self, jint port,
                                                                                    jint stick, jint x, jint y) {
    (void)env;
    (void)self;
    lr_set_analog((unsigned)port, (unsigned)stick, (int16_t)x, (int16_t)y);
}

JNIEXPORT void JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeMouse(JNIEnv *env, jobject self, jint dx,
                                                                                   jint dy, jint buttons) {
    (void)env;
    (void)self;
    lr_move_mouse(dx, dy);
    lr_set_mouse_buttons((unsigned)buttons);
}

JNIEXPORT jint JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeType(JNIEnv *env, jobject self,
                                                                                  jbyteArray keys) {
    (void)self;
    jsize n = (*env)->GetArrayLength(env, keys);
    jbyte *bytes = (*env)->GetByteArrayElements(env, keys, NULL);
    int started = typing_start((const uint8_t *)bytes, (size_t)n);
    (*env)->ReleaseByteArrayElements(env, keys, bytes, JNI_ABORT);
    return started;
}

JNIEXPORT void JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeCancelTyping(JNIEnv *env, jobject self) {
    (void)env;
    (void)self;
    typing_cancel();
}

JNIEXPORT jint JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeTypingRemaining(JNIEnv *env,
                                                                                             jobject self) {
    (void)env;
    (void)self;
    return typing_remaining();
}

JNIEXPORT void JNICALL Java_com_rainbowdev_pocket_libretro_LibretroHost_nativeClose(JNIEnv *env, jobject self) {
    (void)env;
    (void)self;
    runner_stop();
    typing_close();
    strokes_close();
    sound_out_close();
    lr_close();
    free_frame_memory();
}
