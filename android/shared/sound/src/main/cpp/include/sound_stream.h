// The phone's sound output, for every machine: one stream of 16-bit stereo
// frames at a sample rate, which its owner fills on the audio thread, and
// which goes on through the phone's output changing (headphones, Bluetooth,
// a screen recording that takes the media sound). When the phone
// disconnects the stream, a new one opens on a thread of its own, playing
// or paused as the old one was (sound_stream.c).
//
// What it plays is the owner's: its mixing, volume and mute are in its
// fill function. The stream only carries frames to the phone.
#pragma once

#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

typedef struct sound_stream sound_stream;

// Fills `frames` stereo frames at `out` (2 * `frames` samples), on the
// audio thread, for `owner`. It fills every one: silence where it has
// nothing to play.
typedef void (*sound_stream_fill_fn)(void *owner, int16_t *out, int32_t frames);

// Opens a stream at `sample_rate`, paused. `name` says whose it is in the
// log. Null if the phone gives no stream at that rate: the game then runs
// silent. Any thread.
sound_stream *sound_stream_open(const char *name, int32_t sample_rate,
                                sound_stream_fill_fn fill, void *owner);

// Plays, or pauses. A stream reopened after an output change keeps to the
// last of these. If the phone gave no new stream then, play asks again.
// Any thread.
void sound_stream_play(sound_stream *stream);
void sound_stream_pause(sound_stream *stream);

// How many times the phone ran short of frames (underruns) since the
// stream opened, every reopen included. Any thread.
int32_t sound_stream_glitches(sound_stream *stream);

// Stops and closes it, waiting for a reopen under way. Once it returns,
// `fill` isn't called again and `stream` is gone. Null does nothing.
void sound_stream_close(sound_stream *stream);

#ifdef __cplusplus
}
#endif
