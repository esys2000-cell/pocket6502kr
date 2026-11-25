// The app process's side of the frames (FrameMemory.kt): the engine
// process's shared memory mapped read-only. Copying into a bitmap is the
// phone's alone (frames_bitmap_jni.c); the rest runs in the PC tests too.
#define _POSIX_C_SOURCE 200809L

#include <jni.h>
#include <stdlib.h>
#include <sys/mman.h>
#include <time.h>

#include "frame_memory.h"

// A snapshot finding the writer in its frame tries this many times, a
// millisecond apart: a frame takes well under one to write.
#define SNAPSHOT_TRIES 5

static void detach(frame_memory *frames) {
    fb_reader_close(frames->screen);
    fb_reader_close(frames->snapshot);
    if (frames->memory) munmap(frames->memory, frames->size);
    free(frames);
}

JNIEXPORT jlong JNICALL Java_com_rainbowdev_pocket_libretro_FrameMemory_nativeAttach(JNIEnv *env, jclass type,
                                                                                    jint fd, jlong size) {
    (void)env;
    (void)type;
    frame_memory *frames = calloc(1, sizeof *frames);
    if (!frames) return 0;
    frames->size = (size_t)size;
    frames->memory = mmap(NULL, frames->size, PROT_READ, MAP_SHARED, fd, 0);
    if (frames->memory == MAP_FAILED) {
        frames->memory = NULL;
        detach(frames);
        return 0;
    }
    const fb_region *region = fb_attach(frames->memory, frames->size);
    if (region) {
        frames->screen = fb_reader_open(region);
        frames->snapshot = fb_reader_open(region);
    }
    if (!frames->screen || !frames->snapshot) {
        detach(frames);
        return 0;
    }
    return (jlong)(intptr_t)frames;
}

static void rest_a_millisecond(void) {
    struct timespec ms = {0, 1000000};
    nanosleep(&ms, NULL);
}

// The newest frame, cropped, as [width, height, ARGB pixels...], or NULL
// if there's none yet (or the writer stayed in it).
JNIEXPORT jintArray JNICALL Java_com_rainbowdev_pocket_libretro_FrameMemory_nativeSnapshot(JNIEnv *env, jclass type,
                                                                                         jlong handle, jboolean toScreen, jint left,
                                                                                         jint top, jint right,
                                                                                         jint bottom) {
    (void)type;
    frame_memory *frames = (frame_memory *)(intptr_t)handle;
    fb_crop crop = {toScreen ? FB_CROP_TO_SCREEN : FB_CROP_EDGES, (unsigned)left, (unsigned)top, (unsigned)right, (unsigned)bottom};
    unsigned width = 0, height = 0;
    uint32_t *pixels = NULL;
    fb_read_result read = FB_BUSY;
    for (int tries = 0; tries < SNAPSHOT_TRIES && read != FB_COPIED; tries++) {
        unsigned w, h;
        read = fb_read(frames->snapshot, (uint8_t *)pixels, width, height, (size_t)width * 4, crop, true, &w, &h);
        if (read == FB_WRONG_SIZE) {
            free(pixels);
            width = w;
            height = h;
            pixels = malloc((size_t)width * height * 4);
            if (!pixels) return NULL;
        } else if (read == FB_BUSY) {
            rest_a_millisecond();
        } else if (read == FB_NO_NEW_FRAME) {
            break;
        }
    }
    jintArray result = NULL;
    if (read == FB_COPIED) {
        size_t count = (size_t)width * height;
        for (size_t i = 0; i < count; i++) {
            uint32_t rgba = pixels[i];
            pixels[i] = (rgba & 0xFF00FF00u) | ((rgba & 0xFFu) << 16) | ((rgba >> 16) & 0xFFu);
        }
        result = (*env)->NewIntArray(env, (jsize)(2 + count));
        if (result) {
            const jint size[2] = {(jint)width, (jint)height};
            (*env)->SetIntArrayRegion(env, result, 0, 2, size);
            (*env)->SetIntArrayRegion(env, result, 2, (jsize)count, (const jint *)pixels);
        }
    }
    free(pixels);
    return result;
}

JNIEXPORT jint JNICALL Java_com_rainbowdev_pocket_libretro_FrameMemory_nativeLights(JNIEnv *env, jclass type,
                                                                                    jlong handle) {
    (void)env;
    (void)type;
    return (jint)fb_lights(((frame_memory *)(intptr_t)handle)->screen);
}

// Where `drive`'s head is: its track and side (-1, one-sided); null when not known.
JNIEXPORT jintArray JNICALL Java_com_rainbowdev_pocket_libretro_FrameMemory_nativeHead(JNIEnv *env, jclass type,
                                                                                       jlong handle, jint drive) {
    (void)type;
    if (drive < 1) return NULL;
    fb_head head = fb_head_of(((frame_memory *)(intptr_t)handle)->screen, (unsigned)drive);
    if (!head.known) return NULL;
    jintArray result = (*env)->NewIntArray(env, 2);
    if (result) {
        const jint values[2] = {(jint)head.track, (jint)head.side};
        (*env)->SetIntArrayRegion(env, result, 0, 2, values);
    }
    return result;
}

JNIEXPORT void JNICALL Java_com_rainbowdev_pocket_libretro_FrameMemory_nativeDetach(JNIEnv *env, jclass type,
                                                                                   jlong handle) {
    (void)env;
    (void)type;
    detach((frame_memory *)(intptr_t)handle);
}
