// Sound: the DirectSound-style buffers AppleWin writes, the phone's sound stream that plays them, mute and volumes.
#include "jni_internal.h"
#include "android_sound_buffer.h"
#include "sound_stream.h"

using namespace pocket6502;

namespace {

// The phone's sound stream (sound_stream.h), opened with the first sound
// buffer and closed by stopAudio; it goes on by itself through the phone's
// output changing. Under gSoundStreamMutex.
std::mutex gSoundStreamMutex;
sound_stream *gSoundStream = nullptr;

// AppleWin's live sound buffers. Under gAudioMutex.
std::vector<std::weak_ptr<AndroidSoundBuffer>> gAudioBuffers;

constexpr int kChannels = 2;

// The audio thread: every live buffer of AppleWin's (speaker, Mockingboard),
// mixed; silence while muted.
void mixBuffers(void *, int16_t *output, int32_t frames) {
    std::fill(output, output + frames * kChannels, 0);
    if (gAudioMuted.load(std::memory_order_relaxed)) return;

    std::lock_guard<std::mutex> lock(gAudioMutex);
    for (auto it = gAudioBuffers.begin(); it != gAudioBuffers.end();) {
        if (auto buffer = it->lock()) {
            buffer->mixInto(output, frames, SPKR_SAMPLE_RATE, kChannels);
            ++it;
        } else {
            it = gAudioBuffers.erase(it);
        }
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
    std::lock_guard<std::mutex> lock(gSoundStreamMutex);
    if (!gSoundStream) gSoundStream = sound_stream_open("AppleWin", SPKR_SAMPLE_RATE, mixBuffers, nullptr);
    if (gSoundStream) sound_stream_play(gSoundStream);
}

void stopAudio() {
    std::lock_guard<std::mutex> lock(gSoundStreamMutex);
    sound_stream_close(gSoundStream);
    gSoundStream = nullptr;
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
