// PcHost.kt: what the PC tests read from the host that the app has no call
// for. The host is the emulator thread's, so each read is a runner_call,
// which copies; the Java array is made back on the caller's thread, whose
// JNIEnv it is.
#include <jni.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>

#include "lr_host.h"
#include "runner.h"

typedef struct {
    uint8_t *copy;
    size_t size;
} ram_job;

static void copy_ram(void *context) {
    ram_job *job = context;
    const uint8_t *ram = lr_system_ram(&job->size);
    if (!ram || job->size > INT32_MAX || !(job->copy = malloc(job->size ? job->size : 1))) return;
    memcpy(job->copy, ram, job->size);
}

// The machine's RAM, or null if the core shows none.
JNIEXPORT jbyteArray JNICALL Java_com_rainbowdev_pocket_libretro_PcHost_nativeSystemRam(JNIEnv *env, jclass type) {
    (void)type;
    ram_job job = {NULL, 0};
    runner_call(copy_ram, &job);
    if (!job.copy) return NULL;
    jbyteArray result = (*env)->NewByteArray(env, (jsize)job.size);
    if (result) (*env)->SetByteArrayRegion(env, result, 0, (jsize)job.size, (const jbyte *)job.copy);
    free(job.copy);
    return result;
}

static void read_frames_run(void *context) { *(uint64_t *)context = lr_frames_run(); }

// The frames the core has run since the game loaded (lr_frames_run).
JNIEXPORT jlong JNICALL Java_com_rainbowdev_pocket_libretro_PcHost_nativeFramesRun(JNIEnv *env, jclass type) {
    (void)env;
    (void)type;
    uint64_t frames = 0;
    runner_call(read_frames_run, &frames);
    return (jlong)frames;
}

static void read_pixel_aspect(void *context) { *(double *)context = lr_pixel_aspect(); }

// The core's pixels' shape, as its geometry says (lr_pixel_aspect).
JNIEXPORT jdouble JNICALL Java_com_rainbowdev_pocket_libretro_PcHost_nativePixelAspect(JNIEnv *env, jclass type) {
    (void)env;
    (void)type;
    double aspect = 1;
    runner_call(read_pixel_aspect, &aspect);
    return aspect;
}
