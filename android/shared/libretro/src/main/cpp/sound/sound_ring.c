#include "sound_ring.h"

#include <stdatomic.h>
#include <stdlib.h>
#include <string.h>

struct sound_ring {
    size_t capacity;  // frames, a power of two
    _Atomic size_t written;  // frames ever written: the writer's alone to change
    _Atomic size_t read;     // frames ever read: the reader's alone to change
    int16_t samples[];
};

sound_ring *sound_ring_new(size_t frames) {
    size_t capacity = 1;
    while (capacity < frames) capacity <<= 1;
    sound_ring *ring = malloc(sizeof *ring + capacity * 2 * sizeof(int16_t));
    if (!ring) return NULL;
    ring->capacity = capacity;
    atomic_init(&ring->written, 0);
    atomic_init(&ring->read, 0);
    return ring;
}

void sound_ring_free(sound_ring *ring) { free(ring); }

size_t sound_ring_write(sound_ring *ring, const int16_t *samples, size_t frames) {
    size_t written = atomic_load_explicit(&ring->written, memory_order_relaxed);
    size_t read = atomic_load_explicit(&ring->read, memory_order_acquire);
    size_t room = ring->capacity - (written - read);
    size_t n = frames < room ? frames : room;
    for (size_t i = 0; i < n; i++) {
        size_t at = ((written + i) & (ring->capacity - 1)) * 2;
        ring->samples[at] = samples[2 * i];
        ring->samples[at + 1] = samples[2 * i + 1];
    }
    atomic_store_explicit(&ring->written, written + n, memory_order_release);
    return n;
}

size_t sound_ring_read(sound_ring *ring, int16_t *out, size_t frames, int volume_percent) {
    size_t read = atomic_load_explicit(&ring->read, memory_order_relaxed);
    size_t written = atomic_load_explicit(&ring->written, memory_order_acquire);
    size_t there = written - read;
    size_t n = frames < there ? frames : there;
    int volume = volume_percent < 0 ? 0 : volume_percent > 100 ? 100 : volume_percent;
    for (size_t i = 0; i < n; i++) {
        size_t at = ((read + i) & (ring->capacity - 1)) * 2;
        out[2 * i] = (int16_t)(ring->samples[at] * volume / 100);
        out[2 * i + 1] = (int16_t)(ring->samples[at + 1] * volume / 100);
    }
    memset(out + 2 * n, 0, (frames - n) * 2 * sizeof(int16_t));
    atomic_store_explicit(&ring->read, read + n, memory_order_release);
    return n;
}
