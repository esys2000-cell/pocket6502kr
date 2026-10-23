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

static std::mutex gLastErrorMutex;
static std::string gLastError;

static void setLastError(const std::string &message) {
    std::lock_guard<std::mutex> lock(gLastErrorMutex);
    gLastError = message;
}

namespace {

std::atomic<int> gFramesProduced{0};
std::atomic<int> gFramesDelivered{0};

// DirectSound-style looping buffer for AppleWin's audio producers.
//
// The speaker, Mockingboard and SSI263 code all assume DirectSound semantics:
//  - they write at their own byte offset anywhere in a looping ring buffer,
//  - the play cursor advances continuously in real time,
//  - the write cursor is a "safe" point just ahead of the play cursor, and an
//    offset found between play and write is treated as fallen-behind and
//    realigned (dropping samples).
//
// LinuxSoundBuffer is a FIFO instead (write cursor = end of queued data, Unlock
// appends wherever the FIFO ends). With that model the producer's offset and the
// FIFO drift apart, the FIFO runs empty almost immediately, and every time
// play == write the producer's validation realigns and discards audio. That was
// the cause of the clipped reset beep and constant underrun crackle.
class AndroidSoundBuffer : public SoundBuffer {
public:
    AndroidSoundBuffer(DWORD bufferSize, DWORD sampleRate, int channels, LPCSTR voiceName)
        : mBuffer(bufferSize, 0),
          mSampleRate(sampleRate),
          mChannels(static_cast<size_t>(channels)),
          mVoiceName(voiceName ? voiceName : ""),
          mFrameBytes(static_cast<size_t>(channels) * sizeof(int16_t)) {
        // Report the write cursor ~5 ms ahead of play (frame-aligned), well under
        // the 1/4-buffer threshold the producers use for their feedback loop.
        const size_t marginFrames = std::max<size_t>(1, sampleRate / 200);
        mSafetyBytes = std::min(marginFrames * mFrameBytes, mBuffer.size() / 8);
        mSafetyBytes -= mSafetyBytes % mFrameBytes;

        // De-click timing: ~5 ms fade-in ramp and ~5 ms decay time constant.
        mRampFrames = std::max<size_t>(1, sampleRate / 200);
        mDecayPerFrame = static_cast<float>(std::exp(-1.0 / (0.005 * std::max<DWORD>(1, sampleRate))));
        mHeld.assign(mChannels, 0.0f);
    }

    HRESULT SetCurrentPosition(DWORD position) override {
        std::lock_guard<std::mutex> guard(mMutex);
        mPlay = mBuffer.empty() ? 0 : (position % mBuffer.size());
        return DS_OK;
    }

    HRESULT GetCurrentPosition(LPDWORD playCursor, LPDWORD writeCursor) override {
        std::lock_guard<std::mutex> guard(mMutex);
        if (playCursor) *playCursor = static_cast<DWORD>(mPlay);
        if (writeCursor) *writeCursor = static_cast<DWORD>((mPlay + mSafetyBytes) % mBuffer.size());
        return DS_OK;
    }

    // Held locked until Unlock(), matching LinuxSoundBuffer's contract.
    HRESULT Lock(DWORD writeCursor, DWORD writeBytes,
                 LPVOID *ptr1, DWORD *bytes1, LPVOID *ptr2, DWORD *bytes2,
                 DWORD flags) override {
        mMutex.lock();
        const size_t size = mBuffer.size();
        if ((flags & DSBLOCK_ENTIREBUFFER) || writeBytes >= size) {
            *ptr1 = mBuffer.data();
            *bytes1 = static_cast<DWORD>(size);
            if (ptr2 && bytes2) { *ptr2 = nullptr; *bytes2 = 0; }
            mLockCursor = 0;
            // Whole-buffer locks are re-inits (zeroing on reset/startup): any queued
            // audio is being discarded, so fade out rather than step to silence.
            mStarved = true;
            mResumePending = false;
            return DS_OK;
        }
        const size_t cursor = writeCursor % size;
        const size_t first = std::min<size_t>(size - cursor, writeBytes);
        *ptr1 = mBuffer.data() + cursor;
        *bytes1 = static_cast<DWORD>(first);
        if (ptr2 && bytes2) {
            if (first < writeBytes) {
                *ptr2 = mBuffer.data();
                *bytes2 = static_cast<DWORD>(writeBytes - first);
            } else {
                *ptr2 = nullptr;
                *bytes2 = 0;
            }
        }
        mLockCursor = cursor;
        return DS_OK;
    }

    HRESULT Unlock(LPVOID, DWORD bytes1, LPVOID, DWORD bytes2) override {
        // Track where the producer's freshly written data ends, so mixInto() can
        // detect starvation for de-clicking (positions are owned by the producer,
        // as with DirectSound).
        const size_t written = static_cast<size_t>(bytes1) + bytes2;
        if (written > 0 && written < mBuffer.size()) {
            mWriteEnd = (mLockCursor + written) % mBuffer.size();
            mHaveWriteEnd = true;
            // First write after running dry: remember where fresh audio begins
            // so mixInto() can fade back in when playback reaches it.
            if (mStarved && !mResumePending) {
                mResumePending = true;
                mResumeAt = mLockCursor - (mLockCursor % mFrameBytes);
            }
        }
        mMutex.unlock();
        return DS_OK;
    }

    HRESULT Stop() override {
        std::lock_guard<std::mutex> guard(mMutex);
        mStatus &= ~(DSBSTATUS_PLAYING | DSBSTATUS_LOOPING);
        return DS_OK;
    }

    HRESULT Play(DWORD, DWORD, DWORD flags) override {
        std::lock_guard<std::mutex> guard(mMutex);
        mStatus |= DSBSTATUS_PLAYING;
        if (flags & DSBPLAY_LOOPING) mStatus |= DSBSTATUS_LOOPING;
        return DS_OK;
    }

    HRESULT SetVolume(LONG volume) override { mVolume.store(volume); return DS_OK; }
    HRESULT GetVolume(LONG *volume) override { *volume = mVolume.load(); return DS_OK; }

    HRESULT GetStatus(LPDWORD status) override {
        std::lock_guard<std::mutex> guard(mMutex);
        *status = mStatus;
        return DS_OK;
    }

    HRESULT Restore() override { return DS_OK; }

    // Called from the AAudio callback. Consumes bytes at the play cursor, mixes
    // them into output, and zeroes what was consumed so a stalled producer yields
    // silence rather than a looped replay of stale audio.
    void mixInto(int16_t *output, int32_t frames, int32_t sampleRate, int32_t channels) {
        std::lock_guard<std::mutex> guard(mMutex);
        if (!(mStatus & DSBSTATUS_PLAYING) ||
            mSampleRate != static_cast<size_t>(sampleRate) ||
            mChannels != static_cast<size_t>(channels) ||
            mBuffer.empty()) {
            return;
        }

        const size_t size = mBuffer.size();
        size_t remainingFrames = std::min(
            static_cast<size_t>(frames), size / mFrameBytes);

        const double logarithmicVolume =
            (static_cast<double>(mVolume.load()) - DSBVOLUME_MIN) / (0.0 - DSBVOLUME_MIN);
        const float linearVolume = static_cast<float>(logarithmicVolume > 0.99
            ? 1.0 : -std::log(1.0 - logarithmicVolume) / std::log(100.0));

        // De-click: the Apple II speaker idles at a non-zero level, so when the
        // producer stops (pause, disk swap) a hard cut to silence is an audible
        // step. While starved, decay the last level to 0 (~5 ms time constant);
        // when fresh data resumes, crossfade from the held level over ~5 ms.
        const float decay = mDecayPerFrame;
        size_t outIndex = 0;
        while (remainingFrames > 0) {
            if (!mStarved && mHaveWriteEnd && mPlay == mWriteEnd) {
                mStarved = true;
            }
            if (mStarved && mResumePending && mPlay == mResumeAt) {
                mStarved = false;
                mResumePending = false;
                mRampLeft = mRampFrames;
            }

            auto *samples = reinterpret_cast<int16_t *>(mBuffer.data() + mPlay);
            float t = 1.0f;
            if (!mStarved && mRampLeft > 0) {
                t = 1.0f - static_cast<float>(mRampLeft) / static_cast<float>(mRampFrames);
                --mRampLeft;
            }
            for (size_t ch = 0; ch < mChannels; ++ch) {
                float value;
                if (mStarved) {
                    value = mHeld[ch] * decay;
                } else {
                    value = mHeld[ch] * (1.0f - t) + static_cast<float>(samples[ch]) * t;
                }
                mHeld[ch] = value;
                const int mixed = static_cast<int>(output[outIndex + ch]) +
                    static_cast<int>(value * linearVolume);
                output[outIndex + ch] = static_cast<int16_t>(std::clamp(mixed, -32768, 32767));
                samples[ch] = 0;
            }
            outIndex += mChannels;
            mPlay = (mPlay + mFrameBytes) % size;
            --remainingFrames;
        }
    }

private:
    std::vector<uint8_t> mBuffer;
    const size_t mSampleRate;
    const size_t mChannels;
    const std::string mVoiceName;
    const size_t mFrameBytes;
    size_t mSafetyBytes = 0;

    std::mutex mMutex;
    size_t mPlay = 0;
    size_t mLockCursor = 0;
    size_t mWriteEnd = 0;
    bool mHaveWriteEnd = false;
    DWORD mStatus = 0;
    std::atomic<LONG> mVolume{0};

    // De-click state (guarded by mMutex).
    bool mStarved = false;
    bool mResumePending = false;
    size_t mResumeAt = 0;
    size_t mRampFrames = 1;
    size_t mRampLeft = 0;
    float mDecayPerFrame = 0.0f;
    std::vector<float> mHeld;
};

std::mutex gAudioMutex;
std::mutex gAudioStreamMutex;
std::vector<std::weak_ptr<AndroidSoundBuffer>> gAudioBuffers;
AAudioStream *gAudioStream = nullptr;
std::atomic<bool> gAudioRestartPending{false};
std::atomic<bool> gAudioMuted{false};

int userVolumeToPercent(uint32_t userVolume, uint32_t volumeMax) {
    if (volumeMax == 0) return 100;
    const double loudness =
        1.0 - static_cast<double>(std::min(userVolume, volumeMax)) / volumeMax;
    return static_cast<int>(std::lround(loudness * 100.0));
}

uint32_t percentToUserVolume(int percent, uint32_t volumeMax) {
    const int clamped = std::clamp(percent, 0, 100);
    return static_cast<uint32_t>(std::lround(
        (100 - clamped) * static_cast<double>(volumeMax) / 100.0));
}

aaudio_data_callback_result_t audioCallback(
    AAudioStream *stream, void *, void *audioData, int32_t numFrames) {
    auto *output = static_cast<int16_t *>(audioData);
    const int32_t channels = AAudioStream_getChannelCount(stream);
    const int32_t sampleRate = AAudioStream_getSampleRate(stream);
    std::fill(output, output + numFrames * channels, 0);
    if (gAudioMuted.load(std::memory_order_relaxed)) {
        return AAUDIO_CALLBACK_RESULT_CONTINUE;
    }

    std::lock_guard<std::mutex> lock(gAudioMutex);
    for (auto it = gAudioBuffers.begin(); it != gAudioBuffers.end();) {
        if (auto buffer = it->lock()) {
            buffer->mixInto(output, numFrames, sampleRate, channels);
            ++it;
        } else {
            it = gAudioBuffers.erase(it);
        }
    }
    return AAUDIO_CALLBACK_RESULT_CONTINUE;
}

void startAudioLocked();

void audioErrorCallback(AAudioStream *stream, void *, aaudio_result_t error) {
    LOGW("AAudio error: %s (state=%d)",
         AAudio_convertResultToText(error),
         stream ? AAudioStream_getState(stream) : -1);
    bool expected = false;
    if (!gAudioRestartPending.compare_exchange_strong(expected, true)) {
        return;
    }
    // Must not close/reopen on the error-callback thread (deadlock risk).
    std::thread([] {
        std::lock_guard<std::mutex> lock(gAudioStreamMutex);
        if (gAudioStream) {
            AAudioStream_requestStop(gAudioStream);
            AAudioStream_close(gAudioStream);
            gAudioStream = nullptr;
        }
        startAudioLocked();
        gAudioRestartPending.store(false);
    }).detach();
}

void startAudioLocked() {
    if (gAudioStream) {
        const aaudio_stream_state_t state = AAudioStream_getState(gAudioStream);
        if (state == AAUDIO_STREAM_STATE_STARTED ||
            state == AAUDIO_STREAM_STATE_STARTING) {
            return;
        }
        // Stream exists but is stopped/disconnected — recreate.
        AAudioStream_close(gAudioStream);
        gAudioStream = nullptr;
    }

    AAudioStreamBuilder *builder = nullptr;
    if (AAudio_createStreamBuilder(&builder) != AAUDIO_OK) {
        LOGE("Unable to create AAudio stream builder");
        return;
    }

    AAudioStreamBuilder_setDirection(builder, AAUDIO_DIRECTION_OUTPUT);
    AAudioStreamBuilder_setFormat(builder, AAUDIO_FORMAT_PCM_I16);
    AAudioStreamBuilder_setSampleRate(builder, SPKR_SAMPLE_RATE);
    AAudioStreamBuilder_setChannelCount(builder, 2);
    AAudioStreamBuilder_setSharingMode(builder, AAUDIO_SHARING_MODE_SHARED);
    AAudioStreamBuilder_setPerformanceMode(builder, AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
    AAudioStreamBuilder_setDataCallback(builder, audioCallback, nullptr);
    AAudioStreamBuilder_setErrorCallback(builder, audioErrorCallback, nullptr);

    const aaudio_result_t openResult = AAudioStreamBuilder_openStream(builder, &gAudioStream);
    AAudioStreamBuilder_delete(builder);
    if (openResult != AAUDIO_OK) {
        LOGE("Unable to open AAudio stream: %s", AAudio_convertResultToText(openResult));
        gAudioStream = nullptr;
        return;
    }

    const aaudio_result_t startResult = AAudioStream_requestStart(gAudioStream);
    if (startResult != AAUDIO_OK) {
        LOGE("Unable to start AAudio stream: %s", AAudio_convertResultToText(startResult));
        AAudioStream_close(gAudioStream);
        gAudioStream = nullptr;
    }
}

void startAudio() {
    std::lock_guard<std::mutex> lock(gAudioStreamMutex);
    startAudioLocked();
}

void stopAudio() {
    std::lock_guard<std::mutex> lock(gAudioStreamMutex);
    if (gAudioStream) {
        AAudioStream_requestStop(gAudioStream);
        AAudioStream_close(gAudioStream);
        gAudioStream = nullptr;
    }
    std::lock_guard<std::mutex> bufferLock(gAudioMutex);
    gAudioBuffers.clear();
}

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
        throw std::runtime_error(
            expected.empty()
                ? "Missing internal application resource: " + std::to_string(id)
                : "Missing required user-supplied ROM: " + expected);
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
        const uint32_t bytesPerFrame = channels * sizeof(int16_t);
        const uint32_t alignedSize =
            ((bufferSize + bytesPerFrame - 1) / bytesPerFrame) * bytesPerFrame;
        auto buffer = std::make_shared<AndroidSoundBuffer>(
            alignedSize, sampleRate, channels, voiceName);
        {
            std::lock_guard<std::mutex> lock(gAudioMutex);
            gAudioBuffers.emplace_back(buffer);
        }
        startAudio();
        return buffer;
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
std::unique_ptr<LoggerContext> gLoggerContext;
std::shared_ptr<common2::PTreeRegistry> gRegistry;
std::unique_ptr<RegistryContext> gRegistryContext;
std::shared_ptr<AndroidPaddle> gPaddle;
std::thread gEmuThread;
std::atomic<bool> gRunning{false};
std::atomic<bool> gInitialized{false};
std::atomic<bool> gPaddleInputEnabled{false};
std::mutex gEmuMutex;
std::mutex gPaddleInputMutex;
// Serialises everything that creates, destroys or swaps parts of the machine
// (init, run, stop, disk insert/eject, save/load state). Always taken before
// gEmuMutex, never while holding it.
std::mutex gLifecycleMutex;

bool appleModelFromAndroidId(int id, eApple2Type &model) {
    switch (id) {
        case 0: model = A2TYPE_APPLE2; return true;
        case 1: model = A2TYPE_APPLE2PLUS; return true;
        case 2: model = A2TYPE_APPLE2E; return true;
        case 3: model = A2TYPE_APPLE2EENHANCED; return true;
        default: return false;
    }
}

int appleModelToAndroidId(eApple2Type model) {
    switch (model) {
        case A2TYPE_APPLE2: return 0;
        case A2TYPE_APPLE2PLUS: return 1;
        case A2TYPE_APPLE2E: return 2;
        case A2TYPE_APPLE2EENHANCED: return 3;
        default: return -1;
    }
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

int videoModeToAndroidId(VideoType_e videoMode) {
    switch (videoMode) {
        case VT_COLOR_IDEALIZED: return 0;
        case VT_COLOR_MONITOR_NTSC: return 1;
        case VT_COLOR_TV: return 2;
        case VT_MONO_TV: return 3;
        case VT_MONO_AMBER: return 4;
        case VT_MONO_GREEN: return 5;
        case VT_MONO_WHITE: return 6;
        default: return -1;
    }
}

void setPaddleButtonsLocked(int buttonMask) {
    if (buttonMask & 0x1) {
        Paddle::setButtonPressed(Paddle::ourOpenApple);
    } else {
        Paddle::setButtonReleased(Paddle::ourOpenApple);
    }
    if (buttonMask & 0x2) {
        Paddle::setButtonPressed(Paddle::ourSolidApple);
    } else {
        Paddle::setButtonReleased(Paddle::ourSolidApple);
    }
}

void neutralizePaddleInput() {
    std::lock_guard<std::mutex> inputLock(gPaddleInputMutex);
    if (const auto paddle = std::atomic_load_explicit(
            &gPaddle, std::memory_order_acquire)) {
        paddle->neutralize();
    }
    Paddle::setButtonReleased(Paddle::ourOpenApple);
    Paddle::setButtonReleased(Paddle::ourSolidApple);
}

void emuThreadFunc() {
    LOGI("Emulator thread started, g_nAppMode=%d", g_nAppMode);
    const int64_t frameTime = 1000000 / 60;
    const auto frameDuration = std::chrono::nanoseconds(1000000000 / 60);
    auto nextFrame = std::chrono::steady_clock::now();
    int loopCount = 0;

    while (gRunning) {
        nextFrame += frameDuration;
        {
            std::lock_guard<std::mutex> lock(gEmuMutex);
            gFrame->ExecuteOneFrame(frameTime);
            AndroidKeyboardUpdate(g_nCumulativeCycles);
            // Frontends are responsible for presenting after emulation.
            // This mirrors libretro's retro_run() and the SDL main loop.
            // While paused the picture can't change on its own; state changes
            // that alter it (video mode, load state) redraw via
            // VideoRedrawScreen(), which presents directly.
            if (g_nAppMode == MODE_RUNNING) {
                gFrame->VideoPresentScreen();
            }
        }
        loopCount++;
        if (loopCount % 600 == 0) {
            LOGI("Emu loop: %d iterations, prod=%d", loopCount, gFramesProduced.load());
        }

        std::this_thread::sleep_until(nextFrame);

        // Avoid a long catch-up burst after suspension or heavy system load.
        const auto now = std::chrono::steady_clock::now();
        if (now - nextFrame > std::chrono::milliseconds(250)) {
            nextFrame = now;
        }
    }
    LOGI("Emulator thread stopped after %d iterations", loopCount);
}

// Tears the machine down completely. Caller holds gLifecycleMutex.
void stopEmulatorLocked() {
    gPaddleInputEnabled = false;
    gInitialized = false;
    gRunning = false;
    if (gEmuThread.joinable()) {
        gEmuThread.join();
    }
    std::shared_ptr<AndroidFrame> frame;
    {
        // Calls that passed their gInitialized check finish before this lock
        // is granted; later ones see gInitialized == false and do nothing.
        std::lock_guard<std::mutex> lock(gEmuMutex);
        AndroidReleaseAllKeys();
        neutralizePaddleInput();
        frame = gFrame;
        if (frame) {
            if (gFrameBegun) frame->End();
            SetFrame(std::shared_ptr<FrameBase>());
        }
        gFrameBegun = false;
        setCurrentFrame(nullptr);
    }
    frame.reset();
    stopAudio();
    Paddle::instance.reset();
    std::atomic_store_explicit(
        &gPaddle, std::shared_ptr<AndroidPaddle>(), std::memory_order_release);
    gRegistryContext.reset();
    gRegistry.reset();
    gLoggerContext.reset();
}

bool machineExists() {
    return gInitialized || gEmuThread.joinable() || gFrame || gRegistryContext;
}

std::string jstringToString(JNIEnv *env, jstring value) {
    if (!value) return {};
    const char *chars = env->GetStringUTFChars(value, nullptr);
    if (!chars) return {};
    std::string result(chars);
    env->ReleaseStringUTFChars(value, chars);
    return result;
}

bool fileHasContent(const std::string &path) {
    struct stat info {};
    return stat(path.c_str(), &info) == 0 && info.st_size > 0;
}

} // anonymous namespace

extern "C" {

JNIEXPORT jstring JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeGetLastError(JNIEnv *env, jobject) {
    std::lock_guard<std::mutex> lock(gLastErrorMutex);
    return env->NewStringUTF(gLastError.c_str());
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeInit(
    JNIEnv *env,
    jobject,
    jstring diskPath,
    jstring disk2Path,
    jstring hdPath,
    jint appleModel,
    jstring romDirectoryPath
) {
    LOGI("=== nativeInit START ===");
    std::lock_guard<std::mutex> lifecycle(gLifecycleMutex);
    setLastError("");
    // Only one machine at a time: a second init (e.g. a fast double tap on
    // RESET or a model switch) first shuts the previous one down cleanly.
    if (machineExists()) {
        LOGW("nativeInit: stopping the previous emulator first");
        stopEmulatorLocked();
    }

    const std::string disk = jstringToString(env, diskPath);
    LOGI("Disk path: %s", disk.empty() ? "(none, boot to ROM)" : disk.c_str());
    const std::string disk2 = jstringToString(env, disk2Path);
    if (!disk2.empty()) LOGI("Disk 2 path: %s", disk2.c_str());
    const std::string hd = jstringToString(env, hdPath);
    if (!hd.empty()) LOGI("HD path: %s", hd.c_str());
    const std::string romDirectory = jstringToString(env, romDirectoryPath);
    if (!romDirectory.empty()) LOGI("User ROM directory: %s", romDirectory.c_str());

    // Build the machine under gEmuMutex, so no JNI call can observe it half made.
    std::unique_lock<std::mutex> emuLock(gEmuMutex);
    try {
        LOGI("Step 1: LoggerContext");
        gLoggerContext = std::make_unique<LoggerContext>(false);

        LOGI("Step 2: PTreeRegistry");
        gRegistry = std::make_shared<common2::PTreeRegistry>();

        LOGI("Step 3: RegistryContext");
        gRegistryContext = std::make_unique<RegistryContext>(gRegistry);

        eApple2Type requestedModel;
        if (!appleModelFromAndroidId(appleModel, requestedModel)) {
            throw std::invalid_argument("Unsupported Apple II model");
        }
        SetApple2Type(requestedModel);
        GetPropertySheet().ConfigSaveApple2Type(requestedModel);

        LOGI("Step 4: EmulatorOptions");
        common2::EmulatorOptions options;
        options.fixedSpeed = true;
        options.noAudio = false;
        options.autoBoot = true;
        options.disk1 = disk;
        options.disk2 = disk2;
        options.hardDisk1 = hd;

        LOGI("Step 5: AndroidFrame");
        auto frame = std::make_shared<AndroidFrame>(options, romDirectory);
        setCurrentFrame(frame);

        LOGI("Step 6: Paddle");
        auto paddle = std::make_shared<AndroidPaddle>();
        paddle->neutralize();
        std::atomic_store_explicit(&gPaddle, paddle, std::memory_order_release);

        LOGI("Step 7: SetFrame + Paddle");
        SetFrame(frame);
        Paddle::instance = paddle;

        // Pocket6502 does not expose printer or serial peripherals. Keep those
        // slots empty so their firmware is never requested. Audio uses
        // Mockingboard C (no firmware), while floppy and HDD remain supported.
        CardManager &cardManager = GetCardMgr();
        cardManager.Insert(SLOT1, CT_Empty);
        cardManager.Insert(SLOT2, CT_Empty);
        cardManager.Insert(SLOT4, CT_MockingboardC);
        cardManager.Insert(SLOT6, CT_Disk2);

        // Match the upstream CommonInitialisation sequence. applyOptions()
        // configures slot 6 and inserts disk1 before Begin() boots the machine.
        LOGI("Step 7b: Applying emulator options");
        common2::applyOptions(options);

        LOGI("Step 8: Begin() - InitialiseEmulator(MODE_RUNNING) + Initialize");
        frame->Begin();
        gFrameBegun = true;

        LOGI("Step 9: Post-begin state: g_nAppMode=%d", g_nAppMode);

        gInitialized = true;
        gPaddleInputEnabled = true;
        LOGI("=== nativeInit SUCCESS ===");
        return 0;
    } catch (const std::exception &e) {
        setLastError(e.what());
        LOGE("=== nativeInit FAILED: %s ===", e.what());
        emuLock.unlock();
        stopEmulatorLocked();
        return -1;
    } catch (...) {
        setLastError("Unknown native exception");
        LOGE("=== nativeInit FAILED: unknown exception ===");
        emuLock.unlock();
        stopEmulatorLocked();
        return -2;
    }
}

JNIEXPORT void JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeRun(JNIEnv *, jobject) {
    std::lock_guard<std::mutex> lifecycle(gLifecycleMutex);
    if (!gInitialized || gRunning) return;
    gRunning = true;
    gEmuThread = std::thread(emuThreadFunc);
    LOGI("nativeRun: emulator thread launched");
}

JNIEXPORT void JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeStop(JNIEnv *, jobject) {
    std::lock_guard<std::mutex> lifecycle(gLifecycleMutex);
    stopEmulatorLocked();
}

JNIEXPORT void JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeKeyDown(
    JNIEnv *, jobject, jlong pressToken, jint keyCode
) {
    if (!gInitialized) return;
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized) return;
    AndroidKeyDown(static_cast<int64_t>(pressToken), keyCode);
}

JNIEXPORT void JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeKeyUp(
    JNIEnv *, jobject, jlong pressToken
) {
    if (!gInitialized) return;
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized) return;
    AndroidKeyUp(static_cast<int64_t>(pressToken));
}

JNIEXPORT void JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeReleaseAllKeys(JNIEnv *, jobject) {
    std::lock_guard<std::mutex> lock(gEmuMutex);
    AndroidReleaseAllKeys();
}

JNIEXPORT void JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeSetCapsLock(
    JNIEnv *, jobject, jboolean enabled
) {
    std::lock_guard<std::mutex> lock(gEmuMutex);
    AndroidSetCapsLock(enabled);
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativePasteText(
    JNIEnv *env, jobject, jbyteArray text
) {
    if (!gInitialized || !text) return -1;
    const jsize length = env->GetArrayLength(text);
    std::vector<uint8_t> bytes(static_cast<size_t>(length));
    if (length > 0) {
        env->GetByteArrayRegion(
            text, 0, length, reinterpret_cast<jbyte *>(bytes.data()));
    }
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized) return -1;
    AndroidPasteStart(bytes.data(), bytes.size());
    return static_cast<jint>(length);
}

JNIEXPORT void JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeCancelPaste(JNIEnv *, jobject) {
    if (!gInitialized) return;
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized) return;
    AndroidPasteCancel();
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeGetPasteRemaining(JNIEnv *, jobject) {
    if (!gInitialized) return -1;
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized) return -1;
    return AndroidPasteRemaining();
}

JNIEXPORT void JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeSetPaddleButton(
    JNIEnv *, jobject, jint button, jboolean pressed
) {
    if (!gInitialized || !gPaddleInputEnabled || button < 0 || button > 1) return;
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized || !gPaddleInputEnabled) return;
    const int appleButton =
        button == 0 ? Paddle::ourOpenApple : Paddle::ourSolidApple;
    if (pressed) {
        Paddle::setButtonPressed(appleButton);
    } else {
        Paddle::setButtonReleased(appleButton);
    }
}

JNIEXPORT void JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeSetPaddleButtons(
    JNIEnv *, jobject, jint buttonMask
) {
    if (!gInitialized || !gPaddleInputEnabled) return;
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized || !gPaddleInputEnabled) return;
    setPaddleButtonsLocked(buttonMask & 0x3);
}

JNIEXPORT void JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeSetPaddleAxes(
    JNIEnv *, jobject, jfloat x, jfloat y
) {
    if (
        !gInitialized || !gPaddleInputEnabled ||
        !std::isfinite(x) || !std::isfinite(y)
    ) return;
    std::lock_guard<std::mutex> inputLock(gPaddleInputMutex);
    if (!gInitialized || !gPaddleInputEnabled) return;
    if (const auto paddle = std::atomic_load_explicit(
            &gPaddle, std::memory_order_acquire)) {
        paddle->setAxes(x, y);
    }
}

JNIEXPORT void JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeSetPaused(JNIEnv *, jobject, jboolean paused) {
    if (!gInitialized) return;
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized || !gFrame) return;
    if (paused) {
        gPaddleInputEnabled = false;
        AndroidReleaseAllKeys();
        neutralizePaddleInput();
    }
    gFrame->ChangeMode(paused ? MODE_PAUSED : MODE_RUNNING);
    if (!paused) {
        gPaddleInputEnabled = true;
    }
}

JNIEXPORT void JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeReset(JNIEnv *, jobject) {
    if (!gInitialized) return;
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized || !gFrame) return;
    gPaddleInputEnabled = false;
    AndroidReleaseAllKeys();
    neutralizePaddleInput();
    ResetMachineState();
    gPaddleInputEnabled = true;
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeGetApple2Model(JNIEnv *, jobject) {
    std::lock_guard<std::mutex> lock(gEmuMutex);
    return appleModelToAndroidId(GetApple2Type());
}

// The speeds AppleWin can run at a set rate (UseClockMultiplier in Core.cpp):
// anything under 1x is floored at 0.5x, and above 1x g_dwSpeed stops at
// SPEED_MAX - 1 (39 = 3.9x; SPEED_MAX itself means "unthrottled"). Kotlin
// reads these through nativeGet{Min,Max}SpeedPercent, so this is the only copy.
constexpr int kMinSpeedPercent = 50;
constexpr int kMaxSpeedPercent = (SPEED_MAX - 1) * 100 / SPEED_NORMAL;

JNIEXPORT jint JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeGetMinSpeedPercent(JNIEnv *, jobject) {
    return kMinSpeedPercent;
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeGetMaxSpeedPercent(JNIEnv *, jobject) {
    return kMaxSpeedPercent;
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeSetSpeedPercent(
    JNIEnv *, jobject, jint percent
) {
    if (!gInitialized) return -1;
    if (percent < kMinSpeedPercent || percent > kMaxSpeedPercent) return -2;
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized || !gFrame) return -1;
    UseClockMultiplier(static_cast<double>(percent) / 100.0);
    gFrame->ResetSpeed();
    return static_cast<jint>(std::lround(
        g_fCurrentCLK6502 * 100.0 / Get6502BaseClock()));
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeGetSpeedPercent(JNIEnv *, jobject) {
    if (!gInitialized) return -1;
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized || !gFrame) return -1;
    return static_cast<jint>(std::lround(
        g_fCurrentCLK6502 * 100.0 / Get6502BaseClock()));
}

JNIEXPORT void JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeSetAudioMuted(
    JNIEnv *, jobject, jboolean muted
) {
    if (!gInitialized) {
        gAudioMuted = muted;
        return;
    }
    std::scoped_lock lock(gEmuMutex, gAudioMutex);
    if (!gInitialized || !gFrame) return;
    if (muted) {
        Spkr_Mute();
        GetCardMgr().GetMockingboardCardMgr().MuteControl(true);
    } else {
        Spkr_Unmute();
        GetCardMgr().GetMockingboardCardMgr().MuteControl(false);
    }
    gAudioMuted = muted;
}

JNIEXPORT jboolean JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeGetAudioMuted(JNIEnv *, jobject) {
    return gAudioMuted.load() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeSetSpeakerVolume(
    JNIEnv *, jobject, jint percent
) {
    if (!gInitialized) return -1;
    if (percent < 0 || percent > 100) return -2;
    std::scoped_lock lock(gEmuMutex, gAudioMutex);
    if (!gInitialized || !gFrame) return -1;
    const uint32_t volumeMax = GetPropertySheet().GetVolumeMax();
    SpkrSetVolume(percentToUserVolume(percent, volumeMax), volumeMax);
    return userVolumeToPercent(SpkrGetVolume(), volumeMax);
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeGetSpeakerVolume(JNIEnv *, jobject) {
    if (!gInitialized) return -1;
    std::scoped_lock lock(gEmuMutex, gAudioMutex);
    if (!gInitialized || !gFrame) return -1;
    return userVolumeToPercent(
        SpkrGetVolume(),
        GetPropertySheet().GetVolumeMax());
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeSetMockingboardVolume(
    JNIEnv *, jobject, jint percent
) {
    if (!gInitialized) return -1;
    if (percent < 0 || percent > 100) return -2;
    std::scoped_lock lock(gEmuMutex, gAudioMutex);
    if (!gInitialized || !gFrame) return -1;
    const uint32_t volumeMax = GetPropertySheet().GetVolumeMax();
    auto &mockingboard = GetCardMgr().GetMockingboardCardMgr();
    mockingboard.SetVolume(percentToUserVolume(percent, volumeMax), volumeMax);
    return userVolumeToPercent(mockingboard.GetVolume(), volumeMax);
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeGetMockingboardVolume(
    JNIEnv *, jobject
) {
    if (!gInitialized) return -1;
    std::scoped_lock lock(gEmuMutex, gAudioMutex);
    if (!gInitialized || !gFrame) return -1;
    return userVolumeToPercent(
        GetCardMgr().GetMockingboardCardMgr().GetVolume(),
        GetPropertySheet().GetVolumeMax());
}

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
Java_com_pocket6502_core_EmulatorBridge_nativeGetVideoMode(JNIEnv *, jobject) {
    std::lock_guard<std::mutex> lock(gEmuMutex);
    return videoModeToAndroidId(GetVideo().GetVideoType());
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
            gFramesDelivered++;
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

JNIEXPORT jint JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeGetWidth(JNIEnv *, jobject) {
    const auto frame = currentFrame();
    return frame ? static_cast<jint>(frame->getWidth()) : 560;
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeGetHeight(JNIEnv *, jobject) {
    const auto frame = currentFrame();
    return frame ? static_cast<jint>(frame->getHeight()) : 384;
}

JNIEXPORT jstring JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeGetDebugInfo(JNIEnv *env, jobject) {
    char buf[512];
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (gInitialized && gFrame) {
        Video &video = GetVideo();
        uint8_t *fb = video.GetFrameBuffer();

        // Sample raw pixels from center
        uint32_t rawSamples[4] = {0};
        if (fb) {
            size_t totalW = video.GetFrameBufferWidth();
            size_t totalH = video.GetFrameBufferHeight();
            size_t pitch = totalW * 4;
            size_t row = totalH / 2;
            const uint32_t *rowPtr = reinterpret_cast<const uint32_t*>(fb + row * pitch);
            size_t col = totalW / 2;
            for (int i = 0; i < 4; i++) {
                rawSamples[i] = rowPtr[col + i];
            }
        }

        snprintf(buf, sizeof(buf),
            "mode=%d prod=%d dlvr=%d clk=%.0f spkr=%.1f raw=[%08X %08X] fw=%zu",
            g_nAppMode,
            gFramesProduced.load(),
            gFramesDelivered.load(),
            g_fCurrentCLK6502,
            g_fClksPerSpkrSample,
            rawSamples[0], rawSamples[1],
            gFrame->getWidth());
    } else {
        snprintf(buf, sizeof(buf), "frame=null");
    }
    return env->NewStringUTF(buf);
}

// Disk insert/eject hold gEmuMutex, so the emulator thread simply waits
// between two frames. (They used to stop and restart that thread, which
// could race with nativeStop.) A disk swap never restarts the machine:
// multi-disk games expect the running machine to see the new media.
JNIEXPORT jint JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeInsertDisk(JNIEnv *env, jobject, jstring path, jint drive) {
    const std::string diskPath = jstringToString(env, path);
    std::lock_guard<std::mutex> lifecycle(gLifecycleMutex);
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized) return -1;
    LOGI("Hot-swapping disk (drive %d): %s", drive, diskPath.c_str());

    CardManager &cardManager = GetCardMgr();
    if (cardManager.QuerySlot(SLOT6) != CT_Disk2) {
        cardManager.Insert(SLOT6, CT_Disk2);
    }
    auto *disk2Card = dynamic_cast<Disk2InterfaceCard*>(cardManager.GetObj(SLOT6));
    if (!disk2Card) return -2;

    const int driveNum = (drive == 2) ? DRIVE_2 : DRIVE_1;
    const ImageError_e err = disk2Card->InsertDisk(
        driveNum, diskPath, IMAGE_USE_FILES_WRITE_PROTECT_STATUS, IMAGE_DONT_CREATE);
    if (err != eIMAGE_ERROR_NONE) {
        LOGE("InsertDisk error: %d", err);
        return -3;
    }
    return 0;
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeEjectDisk(JNIEnv *, jobject, jint drive) {
    std::lock_guard<std::mutex> lifecycle(gLifecycleMutex);
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized) return -1;

    CardManager &cardManager = GetCardMgr();
    if (cardManager.QuerySlot(SLOT6) != CT_Disk2) return -2;
    auto *disk2Card = dynamic_cast<Disk2InterfaceCard*>(cardManager.GetObj(SLOT6));
    if (!disk2Card) return -2;

    const int driveNum = (drive == 2) ? DRIVE_2 : DRIVE_1;
    disk2Card->EjectDisk(driveNum);
    LOGI("Ejected floppy drive %d", drive);
    return 0;
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeInsertHardDisk(JNIEnv *env, jobject, jstring path, jint drive) {
    const std::string diskPath = jstringToString(env, path);
    std::lock_guard<std::mutex> lifecycle(gLifecycleMutex);
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized) return -1;
    LOGI("Inserting hard disk (drive %d): %s", drive, diskPath.c_str());

    CardManager &cardManager = GetCardMgr();
    if (cardManager.QuerySlot(SLOT7) != CT_GenericHDD) {
        cardManager.Insert(SLOT7, CT_GenericHDD);
    }
    auto *hdCard = dynamic_cast<HarddiskInterfaceCard*>(cardManager.GetObj(SLOT7));
    if (!hdCard) return -2;

    const int driveNum = (drive == 2) ? HARDDISK_2 : HARDDISK_1;
    if (!hdCard->Insert(driveNum, diskPath)) {
        LOGE("InsertHardDisk failed for drive %d", drive);
        return -3;
    }
    return 0;
}

JNIEXPORT jint JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeEjectHardDisk(JNIEnv *, jobject, jint drive) {
    std::lock_guard<std::mutex> lifecycle(gLifecycleMutex);
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized) return -1;

    CardManager &cardManager = GetCardMgr();
    if (cardManager.QuerySlot(SLOT7) != CT_GenericHDD) return -2;
    auto *hdCard = dynamic_cast<HarddiskInterfaceCard*>(cardManager.GetObj(SLOT7));
    if (!hdCard) return -2;

    const int driveNum = (drive == 2) ? HARDDISK_2 : HARDDISK_1;
    hdCard->Unplug(driveNum);
    LOGI("Ejected hard disk drive %d", drive);
    return 0;
}

// Make the working disk files on storage match what the emulated machine has
// written so far. AppleWin keeps the current floppy track in memory and only
// writes it back when the head moves to another track, the motor stops or the
// disk is ejected; all image writes then go through buffered stdio. Without
// this, copying a working file elsewhere can miss the most recent writes.
JNIEXPORT jint JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeFlushDisks(JNIEnv *, jobject) {
    if (!gInitialized) return -1;
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized) return -1;

    CardManager &cardManager = GetCardMgr();
    if (cardManager.QuerySlot(SLOT6) == CT_Disk2) {
        auto *disk2Card =
            dynamic_cast<Disk2InterfaceCard *>(cardManager.GetObj(SLOT6));
        if (disk2Card) {
            disk2Card->FlushCurrentTrack(DRIVE_1);
            disk2Card->FlushCurrentTrack(DRIVE_2);
        }
    }
    // Hard-disk blocks are written immediately but still sit in stdio buffers.
    // fflush(nullptr) flushes every open output stream, including both.
    if (fflush(nullptr) != 0) {
        LOGE("nativeFlushDisks: fflush failed (errno=%d)", errno);
        return -2;
    }
    return 0;
}

JNIEXPORT jintArray JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeGetDiskActivity(JNIEnv *env, jobject) {
    if (!gInitialized) return nullptr;
    std::unique_lock<std::mutex> lock(gEmuMutex);
    if (!gInitialized) return nullptr;

    int drive1Status = DISK_STATUS_OFF;
    int drive2Status = DISK_STATUS_OFF;
    int activeDrive = 0;
    int track = 0;

    CardManager &cardManager = GetCardMgr();
    if (cardManager.QuerySlot(SLOT6) == CT_Disk2) {
        auto *disk2Card =
            dynamic_cast<Disk2InterfaceCard *>(cardManager.GetObj(SLOT6));
        if (disk2Card) {
            Disk_Status_e drive1 = DISK_STATUS_OFF;
            Disk_Status_e drive2 = DISK_STATUS_OFF;
            disk2Card->GetLightStatus(&drive1, &drive2);
            // AppleWin reports PROT whenever a WP disk is spinning, even on
            // reads. For LEDs we want activity (R/W), not the WP flag.
            if (drive1 == DISK_STATUS_PROT) drive1 = DISK_STATUS_READ;
            if (drive2 == DISK_STATUS_PROT) drive2 = DISK_STATUS_READ;
            drive1Status = drive1;
            drive2Status = drive2;
            activeDrive = disk2Card->GetCurrentDrive();
            track = disk2Card->GetCurrentTrack();
        }
    }

    const jint values[4] = {
        drive1Status,
        drive2Status,
        activeDrive,
        track
    };
    jintArray out = env->NewIntArray(4);
    if (!out) return nullptr;
    env->SetIntArrayRegion(out, 0, 4, values);
    return out;
}

// AppleWin's save/load catch their own errors and only report them through
// FrameMessageBox(), so a failure used to look like success. Both now run
// with the machine locked, and any reported problem becomes an error code
// with the message in nativeGetLastError().
//
// Returns 0 on success, -1 not running, -2 bad path, -3 AppleWin error,
// -4 the file could not be written.
JNIEXPORT jint JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeSaveState(JNIEnv *env, jobject, jstring jPath) {
    const std::string path = jstringToString(env, jPath);
    if (path.empty()) return -2;
    std::lock_guard<std::mutex> lifecycle(gLifecycleMutex);
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized || !gFrame) return -1;
    setLastError("");

    // Write to a temporary file first: a failed save never leaves a
    // half-written state behind under the real name.
    const std::string temporary = path + ".partial";
    std::remove(temporary.c_str());
    gFrame->clearMessage();
    std::string message;
    try {
        Snapshot_SetFilename(temporary);
        Snapshot_SaveState();
    } catch (const std::exception &e) {
        message = e.what();
    }
    std::string reported;
    if (gFrame->takeMessage(reported) && message.empty()) message = reported;
    if (!message.empty()) {
        LOGE("SaveState failed: %s", message.c_str());
        std::remove(temporary.c_str());
        setLastError(message);
        return -3;
    }
    if (!fileHasContent(temporary) || std::rename(temporary.c_str(), path.c_str()) != 0) {
        LOGE("SaveState: could not write %s (errno=%d)", path.c_str(), errno);
        std::remove(temporary.c_str());
        setLastError("The save state file could not be written");
        return -4;
    }
    return 0;
}

// Returns 0 on success, -1 not running, -2 bad path or file missing,
// -3 AppleWin rejected the state. After -3 AppleWin may have power-cycled
// the machine to undo a partly loaded state.
JNIEXPORT jint JNICALL
Java_com_pocket6502_core_EmulatorBridge_nativeLoadState(JNIEnv *env, jobject, jstring jPath) {
    const std::string path = jstringToString(env, jPath);
    if (path.empty()) return -2;
    std::lock_guard<std::mutex> lifecycle(gLifecycleMutex);
    std::lock_guard<std::mutex> lock(gEmuMutex);
    if (!gInitialized || !gFrame) return -1;
    setLastError("");
    if (!fileHasContent(path)) {
        setLastError("The save state file is missing or empty");
        return -2;
    }

    gFrame->clearMessage();
    std::string message;
    try {
        Snapshot_SetFilename(path);
        Snapshot_LoadState();
    } catch (const std::exception &e) {
        message = e.what();
    }
    std::string reported;
    if (gFrame->takeMessage(reported) && message.empty()) message = reported;
    if (!message.empty()) {
        LOGE("LoadState failed: %s", message.c_str());
        setLastError(message);
        return -3;
    }
    return 0;
}

} // extern "C"
