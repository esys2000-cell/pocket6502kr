// The picture: frame counters, the current AndroidFrame, video mode and handing frames to the app.
#include "jni_internal.h"

using namespace pocket6502;

namespace pocket6502 {

std::atomic<int> gFramesProduced{0};

// gFrame is replaced only by init/stop, under gLifecycleMutex and gEmuMutex.
// The render thread reads it without those locks, so it must go through
// currentFrame(): its own reference keeps the frame alive while it copies,
// even if stop releases the global one at the same moment.
std::shared_ptr<AndroidFrame> gFrame;
bool gFrameBegun = false;

std::shared_ptr<AndroidFrame> currentFrame() {
    return std::atomic_load_explicit(&gFrame, std::memory_order_acquire);
}

void setCurrentFrame(std::shared_ptr<AndroidFrame> frame) {
    std::atomic_store_explicit(&gFrame, std::move(frame), std::memory_order_release);
}

bool videoModeFromAndroidId(int id, VideoType_e &videoMode) {
    switch (id) {
        case 0: videoMode = VT_COLOR_IDEALIZED; return true;
        case 1: videoMode = VT_COLOR_MONITOR_NTSC; return true;
        case 2: videoMode = VT_COLOR_TV; return true;
        case 3: videoMode = VT_MONO_TV; return true;
        case 4: videoMode = VT_MONO_AMBER; return true;
        case 5: videoMode = VT_MONO_GREEN; return true;
        case 6: videoMode = VT_MONO_WHITE; return true;
        default: return false;
    }
}

} // namespace pocket6502

extern "C" {

JNIEXPORT jint JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeSetVideoMode(
    JNIEnv *, jobject, jint videoMode
) {
    if (!gInitialized) return -1;
    VideoType_e requestedMode;
    if (!videoModeFromAndroidId(videoMode, requestedMode)) return -2;

    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized || !gFrame) return -1;
    GetVideo().SetVideoType(requestedMode);
    gFrame->ApplyVideoModeChange();
    gFrame->VideoRedrawScreen();
    return videoMode;
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeCopyFrameToBitmap(
    JNIEnv *env, jobject, jobject bitmap, jboolean force
) {
    // Returns (width << 16) | height when a frame was copied, 0 when there is
    // no frame to deliver, or -((width << 16) | height) when the bitmap is the
    // wrong size/format (caller recreates it at that size and retries).
    // Runs on the render thread: hold our own reference to the frame so a
    // concurrent nativeStop can't free it mid-copy.
    const auto frame = currentFrame();
    if (!frame || !bitmap) return 0;

    size_t w = 0, h = 0;
    switch (frame->copyFrameToBitmap(env, bitmap, force == JNI_TRUE, w, h)) {
        case AndroidFrame::CopyResult::Copied:
            return static_cast<jint>((w << 16) | (h & 0xFFFF));
        case AndroidFrame::CopyResult::WrongSize:
            return -static_cast<jint>((w << 16) | (h & 0xFFFF));
        case AndroidFrame::CopyResult::NoFrame:
        default:
            return 0;
    }
}

// Thumbnail capture: [width, height, pixels...] taken atomically from the
// last presented frame. Does not consume the render thread's frame.
JNIEXPORT jintArray JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeSnapshotFrame(JNIEnv *env, jobject) {
    const auto frame = currentFrame();
    if (!frame) return nullptr;

    std::vector<uint32_t> pixels;
    size_t w = 0, h = 0;
    if (!frame->peekFrame(pixels, w, h) || pixels.size() != w * h) {
        return nullptr;
    }

    const jsize total = static_cast<jsize>(2 + w * h);
    jintArray result = env->NewIntArray(total);
    if (!result) return nullptr;
    const jint dims[2] = {static_cast<jint>(w), static_cast<jint>(h)};
    env->SetIntArrayRegion(result, 0, 2, dims);
    env->SetIntArrayRegion(result, 2, static_cast<jsize>(w * h),
                           reinterpret_cast<const jint*>(pixels.data()));
    return result;
}

} // extern "C"
