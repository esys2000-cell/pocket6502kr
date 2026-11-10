// Shared by the JNI bridge's files: jni_lifecycle.cpp (start, stop, the
// emulator thread), jni_input.cpp, jni_audio.cpp, jni_frame.cpp and
// jni_disks.cpp (disks and save states).
//
// Locking: gLifecycleMutex serialises everything that creates, destroys or
// swaps parts of the machine; it is always taken before gEmuMutex.
#pragma once

#include <jni.h>
#include <android/log.h>
#include <android/bitmap.h>
#include <aaudio/AAudio.h>
#include <string>
#include <memory>
#include <vector>
#include <mutex>
#include <thread>
#include <atomic>
#include <chrono>
#include <algorithm>
#include <cmath>
#include <cstring>
#include <cerrno>
#include <cstdio>
#include <stdexcept>
#include <sys/stat.h>

#include "StdAfx.h"
#include "frontends/common2/commonframe.h"
#include "frontends/common2/programoptions.h"
#include "frontends/common2/ptreeregistry.h"
#include "linux/linuxframe.h"
#include "apple2roms_data.h"

#include "Interface.h"
#include "Core.h"
#include "CPU.h"
#include "Video.h"
#include "Memory.h"
#include "CardManager.h"
#include "Disk.h"
#include "Harddisk.h"
#include "Speaker.h"
#include "SaveState.h"
#include "Utilities.h"
#include "Configuration/IPropertySheet.h"

#include "linux/context.h"
#include "linux/linuxsoundbuffer.h"
#include "linux/paddle.h"
#include "linux/keyboardbuffer.h"
#include "android_keyboard.h"
#include "android_paddle.h"
#include "android_rom_store.h"

#define LOG_TAG "Pocket6502"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)

namespace pocket6502 {

// --- Errors (jni_lifecycle.cpp) ---
/** What nativeGetLastError() reports next. */
void setLastError(const std::string &message);

/** nativeInit's result when a user-supplied ROM is missing (AppleWinBridge.START_MISSING_ROM). */
constexpr jint kStartMissingRom = -3;

/** A user-supplied ROM the machine needs isn't there: nativeGetMissingRom() names it. */
class MissingRomError : public std::runtime_error {
public:
    explicit MissingRomError(const std::string &name)
        : std::runtime_error("Missing required user-supplied ROM: " + name), romName(name) {}
    const std::string romName;
};

// --- Audio (jni_audio.cpp) ---
extern std::mutex gAudioMutex;
extern std::atomic<bool> gAudioMuted;
int userVolumeToPercent(uint32_t userVolume, uint32_t volumeMax);
uint32_t percentToUserVolume(int percent, uint32_t volumeMax);
void startAudio();
void stopAudio();
/** A DirectSound-style buffer for AppleWin, mixed into the AAudio stream (started if needed). */
std::shared_ptr<SoundBuffer> createAndroidSoundBuffer(
    uint32_t bufferSize, uint32_t sampleRate, int channels, const char *voiceName);

// --- Frames (jni_frame.cpp) ---
extern std::atomic<int> gFramesProduced;
bool videoModeFromAndroidId(int id, VideoType_e &videoMode);

class AndroidFrame : public common2::CommonFrame {
public:
    AndroidFrame(
        const common2::EmulatorOptions &options,
        std::string romDirectory)
        : common2::CommonFrame(options),
          mRomStore(std::move(romDirectory))
    {
        g_sProgramDir = "./";
        LOGI("AndroidFrame constructed, autoBoot=%d", options.autoBoot);
    }

    std::pair<const unsigned char *, unsigned int> GetResourceData(WORD id) const override {
        if (const auto external = mRomStore.get(id)) {
            return *external;
        }
        const auto it = apple2roms::data.find(id);
        if (it != apple2roms::data.end()) {
            return it->second;
        }
#if POCKET6502_BUNDLE_ROMS
        throw std::runtime_error(
            "Missing bundled application resource: " + std::to_string(id));
#else
        const std::string expected = mRomStore.expectedName(id);
        if (expected.empty()) {
            throw std::runtime_error("Missing internal application resource: " + std::to_string(id));
        }
        throw MissingRomError(expected);
#endif
    }

    std::string Video_GetScreenShotFolder() const override {
        return "/sdcard/Pictures/";
    }

    void VideoPresentScreen() override {
        Video &video = GetVideo();
        uint8_t *fb = video.GetFrameBuffer();
        if (!fb) {
            LOGW("VideoPresentScreen: framebuffer is null!");
            return;
        }

        const size_t width = video.GetFrameBufferBorderlessWidth();
        const size_t height = video.GetFrameBufferBorderlessHeight();
        const size_t totalWidth = video.GetFrameBufferWidth();
        const size_t borderW = video.GetFrameBufferBorderWidth();
        const size_t borderH = video.GetFrameBufferBorderHeight();
        const size_t pitch = totalWidth * sizeof(uint32_t);

        std::lock_guard<std::mutex> lock(mFrameMutex);
        if (mWidth != width || mHeight != height) {
            LOGI("Frame dimensions: %zux%zu (total=%zu, border=%zux%zu)",
                 width, height, totalWidth, borderW, borderH);
        }
        mWidth = width;
        mHeight = height;
        mPixels.resize(width * height);

        for (size_t y = 0; y < height; y++) {
            const uint32_t *src = reinterpret_cast<const uint32_t*>(
                fb + (height + borderH - 1 - y) * pitch + borderW * sizeof(uint32_t));
            for (size_t x = 0; x < width; x++) {
                uint32_t bgra = src[x];
                uint8_t b = bgra & 0xFF;
                uint8_t g = (bgra >> 8) & 0xFF;
                uint8_t r = (bgra >> 16) & 0xFF;
                mPixels[y * width + x] = (0xFF000000) | (r << 16) | (g << 8) | b;
            }
        }
        mFrameReady = true;
        gFramesProduced++;
    }

    void FrameRefreshStatus(int) override {}

    void Initialize(bool resetVideoState) override {
        LOGI("AndroidFrame::Initialize(resetVideoState=%d)", resetVideoState);
        // Call LinuxFrame::Initialize which allocates myFramebuffer and calls video.Initialize()
        LinuxFrame::Initialize(resetVideoState);
        Video &video = GetVideo();
        LOGI("Video initialized: fb=%p, w=%u, h=%u",
             video.GetFrameBuffer(),
             video.GetFrameBufferWidth(), video.GetFrameBufferHeight());
    }

    void Destroy() override {
        LinuxFrame::Destroy();
    }

    // AppleWin reports errors it catches internally (e.g. a failed save or
    // load state) only through a message box. Keep the last one so the JNI
    // layer can tell the app what went wrong.
    int FrameMessageBox(LPCSTR lpText, LPCSTR lpCaption, UINT) override {
        LOGI("MessageBox: %s - %s", lpCaption, lpText);
        std::lock_guard<std::mutex> lock(mMessageMutex);
        mLastMessage = lpText ? lpText : "";
        mHasMessage = true;
        return IDOK;
    }

    void clearMessage() {
        std::lock_guard<std::mutex> lock(mMessageMutex);
        mLastMessage.clear();
        mHasMessage = false;
    }

    // Returns true (and the text) if a message box was shown since clearMessage().
    bool takeMessage(std::string &out) {
        std::lock_guard<std::mutex> lock(mMessageMutex);
        if (!mHasMessage) return false;
        out = mLastMessage.empty() ? "unknown error" : mLastMessage;
        mLastMessage.clear();
        mHasMessage = false;
        return true;
    }

    std::shared_ptr<SoundBuffer> CreateSoundBuffer(
        uint32_t bufferSize, uint32_t sampleRate, int channels, const char *voiceName) override {
        return createAndroidSoundBuffer(bufferSize, sampleRate, channels, voiceName);
    }

    // Copies the latest frame straight into the render thread's Bitmap
    // (one copy; previously mPixels -> Java int[] -> Bitmap was two).
    // Delivers only a new frame unless `force` (e.g. a freshly created surface
    // needs the current picture while emulation is paused). mFrameReady is
    // cleared only when a frame is actually delivered.
    enum class CopyResult { NoFrame, WrongSize, Copied };
    CopyResult copyFrameToBitmap(JNIEnv *env, jobject bitmap, bool force,
                                 size_t &outW, size_t &outH) {
        std::lock_guard<std::mutex> lock(mFrameMutex);
        if (mPixels.empty() || mWidth == 0 || mHeight == 0) return CopyResult::NoFrame;
        if (!mFrameReady && !force) return CopyResult::NoFrame;
        outW = mWidth;
        outH = mHeight;
        if (mPixels.size() < mWidth * mHeight) return CopyResult::NoFrame;

        AndroidBitmapInfo info{};
        if (AndroidBitmap_getInfo(env, bitmap, &info) != ANDROID_BITMAP_RESULT_SUCCESS) {
            return CopyResult::NoFrame;
        }
        if (info.format != ANDROID_BITMAP_FORMAT_RGBA_8888 ||
            info.width != mWidth || info.height != mHeight) {
            return CopyResult::WrongSize;
        }
        void *dst = nullptr;
        if (AndroidBitmap_lockPixels(env, bitmap, &dst) != ANDROID_BITMAP_RESULT_SUCCESS || !dst) {
            return CopyResult::NoFrame;
        }
        // mPixels holds Java-style 0xAARRGGBB ints; a Bitmap's memory is
        // R,G,B,A bytes (0xAABBGGRR as a little-endian uint32), so swap R and B.
        for (size_t y = 0; y < mHeight; y++) {
            const uint32_t *src = mPixels.data() + y * mWidth;
            uint32_t *row = reinterpret_cast<uint32_t*>(
                static_cast<uint8_t*>(dst) + y * info.stride);
            for (size_t x = 0; x < mWidth; x++) {
                const uint32_t p = src[x];
                row[x] = (p & 0xFF00FF00u) | ((p >> 16) & 0xFFu) | ((p & 0xFFu) << 16);
            }
        }
        // Unlock also marks the pixels changed, so the GPU re-uploads them.
        AndroidBitmap_unlockPixels(env, bitmap);
        mFrameReady = false;
        return CopyResult::Copied;
    }

    // Non-consuming read for thumbnails: returns the last presented frame
    // without clearing mFrameReady, so it never races the render thread.
    bool peekFrame(std::vector<uint32_t> &outPixels, size_t &outW, size_t &outH) {
        std::lock_guard<std::mutex> lock(mFrameMutex);
        if (mPixels.empty() || mWidth == 0 || mHeight == 0) return false;
        outPixels = mPixels;
        outW = mWidth;
        outH = mHeight;
        return true;
    }

    size_t getWidth() const { return mWidth > 0 ? mWidth : 560; }
    size_t getHeight() const { return mHeight > 0 ? mHeight : 384; }

protected:
    void SetFullSpeed(const bool) override {}
    bool CanDoFullSpeed() override { return false; }

private:
    mutable AndroidRomStore mRomStore;
    std::mutex mFrameMutex;
    std::vector<uint32_t> mPixels;
    size_t mWidth = 0;
    size_t mHeight = 0;
    std::atomic<bool> mFrameReady{false};
    std::mutex mMessageMutex;
    std::string mLastMessage;
    bool mHasMessage = false;
};

extern std::shared_ptr<AndroidFrame> gFrame;
extern bool gFrameBegun;
std::shared_ptr<AndroidFrame> currentFrame();
void setCurrentFrame(std::shared_ptr<AndroidFrame> frame);

// --- The machine (jni_lifecycle.cpp) ---
extern std::shared_ptr<AndroidPaddle> gPaddle;
extern std::atomic<bool> gInitialized;
extern std::atomic<bool> gPaddleInputEnabled;
extern std::mutex gEmuMutex;
extern std::mutex gPaddleInputMutex;
// Serialises everything that creates, destroys or swaps parts of the machine
// (init, run, stop, disk insert/eject, save/load state). Always taken before
// gEmuMutex, never while holding it.
extern std::mutex gLifecycleMutex;
void setPaddleButtonsLocked(int buttonMask);
void setAppleKeysLocked(int keyMask);
void neutralizePaddleInput();
std::string jstringToString(JNIEnv *env, jstring value);
bool fileHasContent(const std::string &path);

} // namespace pocket6502
