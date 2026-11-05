// What the app takes from KEGS's sound (android_sound_driver.c, KEGS's
// sound driver on Android).
#ifndef ANDROID_SOUND_DRIVER_H
#define ANDROID_SOUND_DRIVER_H

// Audio thread: copies up to [frames] stereo frames (L, R int16 pairs)
// into [out]; returns how many it had. The rest of [out] is left alone.
int kegs_audio_read(short *out, int frames);

// How the sound went since the last call (each call starts the next count).
// For finding why sound stutters (IIGS_DESIGN.md section 12): a short read
// is a callback the ring couldn't fill, played partly as silence.
typedef struct {
    unsigned reads;         // audio callbacks
    unsigned short_reads;   // of those, ones the ring ran short for
    unsigned missing;       // frames played as silence in them
    unsigned dropped;       // frames KEGS made that didn't fit (ring full)
    unsigned min_fill;      // fewest frames waiting at a callback
    unsigned fill;          // frames waiting now
    unsigned sound_frames;  // frames KEGS made with something playing
    unsigned silent_frames; // frames KEGS sent as silence (nothing playing)
    unsigned silent_gaps;   // times KEGS went from sound to silence
    unsigned quiet_reads;   // callbacks with no audible sound (left + right
                            // samples span under QUIET_SPAN: flat or silent)
    unsigned dropouts;      // quiet stretches of 10-200 ms between sound: a
                            // short hole in the music, what a stutter sounds like
} KegsAudioStats;
void kegs_audio_take_stats(KegsAudioStats *s);

#endif
