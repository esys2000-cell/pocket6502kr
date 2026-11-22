#include "sound_out.h"

#include <aaudio/AAudio.h>
#include <android/log.h>
#include <math.h>
#include <pthread.h>
#include <stdatomic.h>
#include <stdint.h>

#include "sound_ring.h"

#define TAG "libretro"
// About a tenth of a second of sound waits at most: more is dropped, so
// the sound never lags the picture by more.
#define RING_SECONDS 0.1

// The ring lives from open to close. The stream doesn't always: when the
// phone's output changes (headphones, Bluetooth, a screen recording that
// takes the media sound), AAudio disconnects it, and a thread of its own
// opens a new one on the same ring. `stream` and `generation` are under
// `stream_lock`; `generation` counts the streams opened, so a reopen for a
// stream already replaced or closed does nothing.
static sound_ring *ring;
static double ring_rate;
static pthread_mutex_t stream_lock = PTHREAD_MUTEX_INITIALIZER;
static AAudioStream *stream;
static uintptr_t generation;
static atomic_int volume = 100;
static atomic_bool muted;

static aaudio_data_callback_result_t play(AAudioStream *s, void *user, void *audio, int32_t frames) {
    (void)s;
    (void)user;
    int percent = atomic_load(&muted) ? 0 : atomic_load(&volume);
    sound_ring_read(ring, audio, (size_t)frames, percent);
    return AAUDIO_CALLBACK_RESULT_CONTINUE;
}

static void lost(AAudioStream *s, void *user, aaudio_result_t error);

// Opens and starts a stream playing the ring. Under stream_lock.
static bool start_stream(void) {
    AAudioStreamBuilder *builder;
    if (AAudio_createStreamBuilder(&builder) != AAUDIO_OK) return false;
    generation++;
    AAudioStreamBuilder_setFormat(builder, AAUDIO_FORMAT_PCM_I16);
    AAudioStreamBuilder_setChannelCount(builder, 2);
    AAudioStreamBuilder_setSampleRate(builder, (int32_t)lround(ring_rate));
    AAudioStreamBuilder_setPerformanceMode(builder, AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
    AAudioStreamBuilder_setDataCallback(builder, play, NULL);
    AAudioStreamBuilder_setErrorCallback(builder, lost, (void *)generation);
    aaudio_result_t result = AAudioStreamBuilder_openStream(builder, &stream);
    AAudioStreamBuilder_delete(builder);
    if (result == AAUDIO_OK) result = AAudioStream_requestStart(stream);
    if (result != AAUDIO_OK) {
        __android_log_print(ANDROID_LOG_WARN, TAG, "no sound: %s", AAudio_convertResultToText(result));
        if (stream) AAudioStream_close(stream);
        stream = NULL;
        return false;
    }
    // Which path the phone gave the stream: a reopened one can get another.
    __android_log_print(ANDROID_LOG_INFO, TAG,
        "sound stream %lu: %d Hz, %s, %s, burst %d frames, buffer %d of %d frames",
        (unsigned long)generation, AAudioStream_getSampleRate(stream),
        AAudioStream_getPerformanceMode(stream) == AAUDIO_PERFORMANCE_MODE_LOW_LATENCY ? "low latency" : "normal latency",
        AAudioStream_getSharingMode(stream) == AAUDIO_SHARING_MODE_EXCLUSIVE ? "exclusive" : "shared",
        AAudioStream_getFramesPerBurst(stream), AAudioStream_getBufferSizeInFrames(stream),
        AAudioStream_getBufferCapacityInFrames(stream));
    return true;
}

// Under stream_lock. Closing waits for the stream's callback to return, so
// the ring has one reader at a time.
static void stop_stream(void) {
    if (!stream) return;
    AAudioStream_requestStop(stream);
    AAudioStream_close(stream);
    stream = NULL;
}

// The stream of generation [lost_generation] went: a new one, unless it
// was already replaced or the sound was closed.
static void *reopen(void *lost_generation) {
    pthread_mutex_lock(&stream_lock);
    if (stream && generation == (uintptr_t)lost_generation) {
        stop_stream();
        start_stream();
    }
    pthread_mutex_unlock(&stream_lock);
    return NULL;
}

// AAudio's own thread, which mustn't close the stream: a new thread does.
static void lost(AAudioStream *s, void *user, aaudio_result_t error) {
    (void)s;
    __android_log_print(ANDROID_LOG_WARN, TAG, "sound stream error: %s", AAudio_convertResultToText(error));
    if (error != AAUDIO_ERROR_DISCONNECTED) return;
    pthread_t thread;
    if (pthread_create(&thread, NULL, reopen, user) == 0) pthread_detach(thread);
}

bool sound_out_open(double sample_rate) {
    ring = sound_ring_new((size_t)(sample_rate * RING_SECONDS));
    if (!ring) return false;
    ring_rate = sample_rate;
    pthread_mutex_lock(&stream_lock);
    bool started = start_stream();
    pthread_mutex_unlock(&stream_lock);
    if (!started) sound_out_close();
    return started;
}

void sound_out_close(void) {
    pthread_mutex_lock(&stream_lock);
    stop_stream();
    pthread_mutex_unlock(&stream_lock);
    sound_ring_free(ring);
    ring = NULL;
}

void sound_out_write(const int16_t *samples, size_t frames) {
    if (ring) sound_ring_write(ring, samples, frames);
}

void sound_out_set_volume(int percent) { atomic_store(&volume, percent); }
void sound_out_set_muted(bool on) { atomic_store(&muted, on); }
