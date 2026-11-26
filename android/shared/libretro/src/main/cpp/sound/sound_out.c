#include "sound_out.h"

#include <math.h>
#include <stdatomic.h>
#include <stdint.h>

#include "sound_ring.h"
#include "sound_stream.h"

// About a tenth of a second of sound waits at most: more is dropped, so
// the sound never lags the picture by more.
#define RING_SECONDS 0.1

// Both live from open to close; the phone's stream goes on through output
// changes by itself (sound_stream.h).
static sound_ring *ring;
static sound_stream *stream;
static atomic_int volume = 100;
static atomic_bool muted;

// The audio thread: the ring's frames, at the volume; silence where it ran out.
static void play(void *owner, int16_t *out, int32_t frames) {
    int percent = atomic_load(&muted) ? 0 : atomic_load(&volume);
    sound_ring_read(owner, out, (size_t)frames, percent);
}

bool sound_out_open(double sample_rate) {
    ring = sound_ring_new((size_t)(sample_rate * RING_SECONDS));
    if (!ring) return false;
    stream = sound_stream_open("libretro", (int32_t)lround(sample_rate), play, ring);
    if (!stream) {
        sound_out_close();
        return false;
    }
    sound_stream_play(stream);
    return true;
}

// The stream first: once it's closed, nothing reads the ring.
void sound_out_close(void) {
    sound_stream_close(stream);
    stream = NULL;
    sound_ring_free(ring);
    ring = NULL;
}

void sound_out_write(const int16_t *samples, size_t frames) {
    if (ring) sound_ring_write(ring, samples, frames);
}

void sound_out_set_volume(int percent) { atomic_store(&volume, percent); }
void sound_out_set_muted(bool on) { atomic_store(&muted, on); }
