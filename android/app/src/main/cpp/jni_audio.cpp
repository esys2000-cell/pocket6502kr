// Sound: the DirectSound-style buffers AppleWin writes, the AAudio stream that plays them, mute and volumes.
#include "jni_internal.h"

using namespace pocket6502;

namespace {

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

std::mutex gAudioStreamMutex;
std::vector<std::weak_ptr<AndroidSoundBuffer>> gAudioBuffers;
AAudioStream *gAudioStream = nullptr;
std::atomic<bool> gAudioRestartPending{false};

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

} // anonymous namespace

namespace pocket6502 {

std::mutex gAudioMutex;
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

std::shared_ptr<SoundBuffer> createAndroidSoundBuffer(
    uint32_t bufferSize, uint32_t sampleRate, int channels, const char *voiceName) {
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

} // namespace pocket6502

extern "C" {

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

} // extern "C"
