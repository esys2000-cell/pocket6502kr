// sound_out.h for the PC tests, which have no device to play to: the
// core's samples are dropped, as when a phone's output can't be opened.
#include "sound_out.h"

bool sound_out_open(double sample_rate) {
    (void)sample_rate;
    return false;
}

void sound_out_close(void) {}

void sound_out_write(const int16_t *samples, size_t frames) {
    (void)samples;
    (void)frames;
}

void sound_out_set_volume(int percent) { (void)percent; }

void sound_out_set_muted(bool muted) { (void)muted; }
