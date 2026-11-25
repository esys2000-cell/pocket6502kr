// FrameMemory.nativeCopy: the newest frame into an Android bitmap, for the
// screen. The phone's alone; the rest of the frames' JNI is frames_jni.c.
#include <android/bitmap.h>
#include <jni.h>
#include <stdint.h>

#include "frame_memory.h"

static jint packed(unsigned width, unsigned height) { return (jint)((width << 16) | height); }

JNIEXPORT jint JNICALL Java_com_rainbowdev_pocket_libretro_FrameMemory_nativeCopy(JNIEnv *env, jclass type,
                                                                                  jlong handle, jobject bitmap, jboolean toScreen,
                                                                                  jint left, jint top, jint right,
                                                                                  jint bottom, jboolean force) {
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
    fb_crop crop = {toScreen ? FB_CROP_TO_SCREEN : FB_CROP_EDGES, (unsigned)left, (unsigned)top, (unsigned)right, (unsigned)bottom};
    fb_read_result read =
        fb_read(frames->screen, pixels, info.width, info.height, info.stride, crop, force, &width, &height);
    AndroidBitmap_unlockPixels(env, bitmap);
    switch (read) {
    case FB_COPIED: return packed(width, height);
    case FB_WRONG_SIZE: return -packed(width, height);
    default: return 0;
    }
}
