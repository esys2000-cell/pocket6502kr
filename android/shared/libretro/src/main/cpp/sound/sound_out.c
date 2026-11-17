#include "sound_out.h"

#include <aaudio/AAudio.h>
#include <android/log.h>
#include <math.h>
#include <stdatomic.h>

#include "sound_ring.h"

#define TAG "libretro"
// About a tenth of a second of sound waits at most: more is dropped, so
// the sound never lags the picture by more.
#define RING_SECONDS 0.1

static sound_ring *ring;
static AAudioStream *stream;
static atomic_int volume = 100;
static atomic_bool muted;

static aaudio_data_callback_result_t play(AAudioStream *s, void *user, void *audio, int32_t frames) {
    (void)s;
    (void)user;
    int percent = atomic_load(&muted) ? 0 : atomic_load(&volume);
    sound_ring_read(ring, audio, (size_t)frames, percent);
    return AAUDIO_CALLBACK_RESULT_CONTINUE;
}

bool sound_out_open(double sample_rate) {
    ring = sound_ring_new((size_t)(sample_rate * RING_SECONDS));
    if (!ring) return false;
    AAudioStreamBuilder *builder;
    if (AAudio_createStreamBuilder(&builder) != AAUDIO_OK) return false;
    AAudioStreamBuilder_setFormat(builder, AAUDIO_FORMAT_PCM_I16);
    AAudioStreamBuilder_setChannelCount(builder, 2);
    AAudioStreamBuilder_setSampleRate(builder, (int32_t)lround(sample_rate));
    AAudioStreamBuilder_setPerformanceMode(builder, AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
    AAudioStreamBuilder_setDataCallback(builder, play, NULL);
    aaudio_result_t opened = AAudioStreamBuilder_openStream(builder, &stream);
    AAudioStreamBuilder_delete(builder);
    if (opened != AAUDIO_OK || AAudioStream_requestStart(stream) != AAUDIO_OK) {
        __android_log_print(ANDROID_LOG_WARN, TAG, "no sound: %s", AAudio_convertResultToText(opened));
        sound_out_close();
        return false;
    }
    return true;
}

void sound_out_close(void) {
    if (stream) {
        AAudioStream_requestStop(stream);
        AAudioStream_close(stream);
        stream = NULL;
    }
    sound_ring_free(ring);
    ring = NULL;
}

void sound_out_write(const int16_t *samples, size_t frames) {
    if (ring) sound_ring_write(ring, samples, frames);
}

void sound_out_set_volume(int percent) { atomic_store(&volume, percent); }
void sound_out_set_muted(bool on) { atomic_store(&muted, on); }
