// The app process's side of the frames (FrameMemory.kt): the engine
// process's shared memory mapped read-only, with one reader for the screen
// (the render thread) and one for snapshots (the control thread), so
// neither takes the other's frames.
#include <android/bitmap.h>
#include <jni.h>
#include <stdlib.h>
#include <sys/mman.h>
#include <time.h>

#include "frame_buffer.h"

// A snapshot finding the writer in its frame tries this many times, a
// millisecond apart: a frame takes well under one to write.
#define SNAPSHOT_TRIES 5

typedef struct {
    void *memory;
    size_t size;
    fb_reader *screen;
    fb_reader *snapshot;
} frame_memory;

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

static jint packed(unsigned width, unsigned height) { return (jint)((width << 16) | height); }

JNIEXPORT jint JNICALL Java_com_rainbowdev_pocket_libretro_FrameMemory_nativeCopy(JNIEnv *env, jclass type,
                                                                                  jlong handle, jobject bitmap,
                                                                                  jboolean force) {
    (void)type;
    frame_memory *frames = (frame_memory *)(intptr_t)handle;
    AndroidBitmapInfo info;
    void *pixels;
    if (AndroidBitmap_getInfo(env, bitmap, &info) != ANDROID_BITMAP_RESULT_SUCCESS ||
        info.format != ANDROID_BITMAP_FORMAT_RGBA_8888 ||
        AndroidBitmap_lockPixels(env, bitmap, &pixels) != ANDROID_BITMAP_RESULT_SUCCESS) {
        return 0;
    }
    unsigned width, height;
    fb_read_result read =
        fb_read(frames->screen, pixels, info.width, info.height, info.stride, force, &width, &height);
    AndroidBitmap_unlockPixels(env, bitmap);
    switch (read) {
    case FB_COPIED: return packed(width, height);
    case FB_WRONG_SIZE: return -packed(width, height);
    default: return 0;
    }
}

static void rest_a_millisecond(void) {
    struct timespec ms = {0, 1000000};
    nanosleep(&ms, NULL);
}

// The newest frame as [width, height, ARGB pixels...], or NULL if there's
// none yet (or the writer stayed in it).
JNIEXPORT jintArray JNICALL Java_com_rainbowdev_pocket_libretro_FrameMemory_nativeSnapshot(JNIEnv *env, jclass type,
                                                                                         jlong handle) {
    (void)type;
    frame_memory *frames = (frame_memory *)(intptr_t)handle;
    unsigned width = 0, height = 0;
    uint32_t *pixels = NULL;
    fb_read_result read = FB_BUSY;
    for (int tries = 0; tries < SNAPSHOT_TRIES && read != FB_COPIED; tries++) {
        unsigned w, h;
        read = fb_read(frames->snapshot, (uint8_t *)pixels, width, height, (size_t)width * 4, true, &w, &h);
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

JNIEXPORT void JNICALL Java_com_rainbowdev_pocket_libretro_FrameMemory_nativeDetach(JNIEnv *env, jclass type,
                                                                                   jlong handle) {
    (void)env;
    (void)type;
    detach((frame_memory *)(intptr_t)handle);
}
