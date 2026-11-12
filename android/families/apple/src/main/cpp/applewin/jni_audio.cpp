// Sound: the DirectSound-style buffers AppleWin writes, the AAudio stream that plays them, mute and volumes.
#include "jni_internal.h"
#include "android_sound_buffer.h"

using namespace pocket6502;

namespace {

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
Java_com_pocket6502_apple_core_AppleWinBridge_nativeSetAudioMuted(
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

JNIEXPORT jint JNICALL
Java_com_pocket6502_apple_core_AppleWinBridge_nativeSetSpeakerVolume(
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
Java_com_pocket6502_apple_core_AppleWinBridge_nativeSetMockingboardVolume(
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

} // extern "C"
