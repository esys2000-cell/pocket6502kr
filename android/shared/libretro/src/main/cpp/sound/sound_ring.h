// Sound from the emulator thread to the device's audio callback: one
// writer, one reader, stereo 16-bit frames, and no lock (an audio callback
// mustn't wait). What doesn't fit is dropped; what isn't there yet is
// played as silence.
#pragma once

#include <stddef.h>
#include <stdint.h>

typedef struct sound_ring sound_ring;

// A ring holding at least `frames` frames; NULL if there's no memory.
sound_ring *sound_ring_new(size_t frames);
void sound_ring_free(sound_ring *ring);

// The writer: puts `frames` frames (interleaved left, right) in; the
// frames taken, the rest dropped.
size_t sound_ring_write(sound_ring *ring, const int16_t *samples, size_t frames);

// The reader: fills `out` with `frames` frames at `volume_percent` (0 for
// muted), silence where the ring ran out; the frames that were sound.
size_t sound_ring_read(sound_ring *ring, int16_t *out, size_t frames, int volume_percent);
