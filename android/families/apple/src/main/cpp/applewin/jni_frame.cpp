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
Java_com_pocket6502_apple_core_AppleWinBridge_nativeSetVideoMode(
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
Java_com_pocket6502_apple_core_AppleWinBridge_nativeCopyFrameToBitmap(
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
Java_com_pocket6502_apple_core_AppleWinBridge_nativeSnapshotFrame(JNIEnv *env, jobject) {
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

// INPUT → WORDS: the Apple's text screen, for tapping a word on the picture.
// Returns [flags, columns, 24 × columns screen bytes] or null (no machine).
// flags: 1 text mode, 2 mixed (4 text lines under graphics), 4 page 2,
// 8 the alternate character set is showing (ALTCHARSET, IIe only), 16 that set
// has MouseText (an enhanced IIe). The bytes are as stored (high-bit ASCII,
// inverse, flashing); Kotlin decodes them in that set (AppleTextScreen).
// Graphics-only screens give flags 0: there is no text to read (TEXT_INPUT_RESEARCH.md).
JNIEXPORT jintArray JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeReadTextScreen(JNIEnv *env, jobject) {
    if (!gInitialized) return nullptr;
    constexpr int kRows = 24;
    // The start of each text row in the page ($400 page 1, $800 page 2).
    static constexpr int kRowOffset[kRows] = {
        0x000, 0x080, 0x100, 0x180, 0x200, 0x280, 0x300, 0x380,
        0x028, 0x0A8, 0x128, 0x1A8, 0x228, 0x2A8, 0x328, 0x3A8,
        0x050, 0x0D0, 0x150, 0x1D0, 0x250, 0x2D0, 0x350, 0x3D0,
    };
    std::vector<jint> out;
    {
        std::lock_guard<std::mutex> lock(gEmuMutex);
        if (!gInitialized || !gFrame) return nullptr;
        const uint32_t mode = GetVideo().GetVideoMode();
        const bool col80 = (mode & VF_80COL) != 0;
        const bool page2 = (mode & VF_PAGE2) != 0 && !col80;   // 80 columns: PAGE2 picks aux, not page 2
        const int base = page2 ? 0x800 : 0x400;
        const int columns = col80 ? 80 : 40;
        const bool altCharSet = GetVideo().VideoGetSWAltCharSet();   // always off on a II, II Plus
        const int flags = ((mode & VF_TEXT) ? 1 : 0) | ((mode & VF_MIXED) ? 2 : 0) | (page2 ? 4 : 0)
                | (altCharSet ? 8 : 0) | (altCharSet && IsEnhancedIIE() ? 16 : 0);
        out.reserve(2 + kRows * columns);
        out.push_back(flags);
        out.push_back(columns);
        for (int row = 0; row < kRows; row++) {
            const WORD at = static_cast<WORD>(base + kRowOffset[row]);
            const uint8_t *main = MemGetMainPtr(at);
            const uint8_t *aux = col80 ? MemGetAuxPtr(at) : nullptr;
            for (int x = 0; x < 40; x++) {
                if (aux) out.push_back(aux[x]);   // 80 columns: aux holds the even columns
                out.push_back(main[x]);
            }
        }
    }
    jintArray result = env->NewIntArray(static_cast<jsize>(out.size()));
    if (!result) return nullptr;
    env->SetIntArrayRegion(result, 0, static_cast<jsize>(out.size()), out.data());
    return result;
}

} // extern "C"
