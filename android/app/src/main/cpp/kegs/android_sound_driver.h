// What the app takes from KEGS's sound (android_sound_driver.c, KEGS's
// sound driver on Android).
#ifndef ANDROID_SOUND_DRIVER_H
#define ANDROID_SOUND_DRIVER_H

// Audio thread: copies up to [frames] stereo frames (L, R int16 pairs)
// into [out]; returns how many it had. The rest of [out] is left alone.
int kegs_audio_read(short *out, int frames);

#endif
