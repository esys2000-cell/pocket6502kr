// The engine process's sound: the core's samples go into a sound ring on
// the emulator thread, and the device's audio callback (AAudio) plays them
// at the volume and mute set from any thread (sound_out.c). When the
// phone's output changes, a new stream takes over. The PC tests
// have no device, and drop them (sound_out_silent.c).
#pragma once

#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>

// Opens and starts the device's output at `sample_rate`, and keeps it
// playing through output changes until closed; false if it can't (the game
// then runs silent).
bool sound_out_open(double sample_rate);
void sound_out_close(void);
// The core's samples (lr_audio_fn): emulator thread.
void sound_out_write(const int16_t *samples, size_t frames);
void sound_out_set_volume(int percent);
void sound_out_set_muted(bool muted);
