// Android replacement for KEGS src/sound_driver.c (left out in CMake).
//
// KEGS's sound_driver.c needs <sys/soundcard.h> (Linux OSS) and forks a
// child process to play sound. Here KEGS writes into g_sound_shm_addr
// (32K frames of 16-bit stereo, one word32 per frame) and calls
// snddrv_send_sound(real, n) to say "the next n frames are ready" (real=1)
// or "n frames of silence" (real=0). Those frames are copied into a
// single-producer, single-consumer ring that the audio callback drains
// with kegs_audio_read().

#include <stdatomic.h>
#include <stdint.h>
#include <string.h>
#include "kegs_globals.h"
#include "android_sound_driver.h"

int g_preferred_rate = 48000;

#define RING_FRAMES (16 * 1024)   // power of two; about 0.34 s at 48 kHz

static word32 s_ring[RING_FRAMES];
static atomic_uint s_write;       // frames written, wraps
static atomic_uint s_read;        // frames read, wraps
static int s_shm_pos;             // next frame KEGS gives us in g_sound_shm_addr

// What the sound did since the last kegs_audio_take_stats (see the .h).
static atomic_uint s_reads, s_short_reads, s_missing, s_dropped;
static atomic_uint s_min_fill = UINT32_MAX;
static atomic_uint s_sound_frames, s_silent_frames, s_silent_gaps;
static int s_last_real = -1;      // what KEGS sent last: 1 sound, 0 silence (emulator thread)

static void ring_put(word32 frame) {
    unsigned w = atomic_load_explicit(&s_write, memory_order_relaxed);
    unsigned r = atomic_load_explicit(&s_read, memory_order_acquire);
    if (w - r >= RING_FRAMES) {         // full: drop rather than block KEGS
        atomic_fetch_add_explicit(&s_dropped, 1, memory_order_relaxed);
        return;
    }
    s_ring[w & (RING_FRAMES - 1)] = frame;
    atomic_store_explicit(&s_write, w + 1, memory_order_release);
}

void snddrv_init(void) {
    atomic_store(&s_write, 0);
    atomic_store(&s_read, 0);
    s_shm_pos = 0;
    if (g_audio_enable == 0) {
        sound_set_audio_rate(g_preferred_rate);
        return;
    }
    size_t size = SOUND_SHM_SAMP_SIZE * SAMPLE_CHAN_SIZE;
    g_sound_shm_addr = malloc(size);
    memset(g_sound_shm_addr, 0, size);
    sound_set_audio_rate(g_preferred_rate);
}

void snddrv_shutdown(void) {
    // g_sound_shm_addr stays allocated: KEGS has no matching re-init path.
}

void snddrv_send_sound(int real_samps, int size) {
    if (g_audio_enable == 0 || !g_sound_shm_addr) return;
    // A gap: KEGS had nothing playing for a stretch, right after sound.
    if (!real_samps && s_last_real == 1) {
        atomic_fetch_add_explicit(&s_silent_gaps, 1, memory_order_relaxed);
    }
    s_last_real = real_samps ? 1 : 0;
    atomic_fetch_add_explicit(real_samps ? &s_sound_frames : &s_silent_frames,
                              (unsigned)size, memory_order_relaxed);
    for (int i = 0; i < size; i++) {
        ring_put(real_samps ? g_sound_shm_addr[s_shm_pos] : 0);
        if (++s_shm_pos >= SOUND_SHM_SAMP_SIZE) s_shm_pos = 0;
    }
}

// Dropouts (KegsAudioStats): kept by the audio callback, the one reader.
// QUIET_SPAN is in left + right sample units (±65536): about -48 dB.
#define QUIET_SPAN 256
#define DROPOUT_MIN_FRAMES (48000 / 100)    // 10 ms
#define DROPOUT_MAX_FRAMES (48000 / 5)      // 200 ms: longer is a rest, not a hole
static atomic_uint s_quiet_reads, s_dropouts;
static int s_heard_sound;                   // sound since the start or the last quiet stretch
static unsigned s_quiet_run;                // frames in the quiet stretch now

static void note_level(int audible, int frames) {
    if (!audible) {
        atomic_fetch_add_explicit(&s_quiet_reads, 1, memory_order_relaxed);
        s_quiet_run += (unsigned)frames;
        return;
    }
    if (s_heard_sound && s_quiet_run >= DROPOUT_MIN_FRAMES && s_quiet_run <= DROPOUT_MAX_FRAMES) {
        atomic_fetch_add_explicit(&s_dropouts, 1, memory_order_relaxed);
    }
    s_heard_sound = 1;
    s_quiet_run = 0;
}

int kegs_audio_read(short *out, int frames) {
    unsigned r = atomic_load_explicit(&s_read, memory_order_relaxed);
    unsigned w = atomic_load_explicit(&s_write, memory_order_acquire);
    int have = (int)(w - r);
    // Counted here, the one reader: no lock and no logging in the callback.
    atomic_fetch_add_explicit(&s_reads, 1, memory_order_relaxed);
    if ((unsigned)have < atomic_load_explicit(&s_min_fill, memory_order_relaxed)) {
        atomic_store_explicit(&s_min_fill, (unsigned)have, memory_order_relaxed);
    }
    if (have < frames) {
        atomic_fetch_add_explicit(&s_short_reads, 1, memory_order_relaxed);
        atomic_fetch_add_explicit(&s_missing, (unsigned)(frames - have), memory_order_relaxed);
    }
    if (have > frames) have = frames;
    int lo = 32767, hi = -32768;
    for (int i = 0; i < have; i++) {
        word32 f = s_ring[(r + i) & (RING_FRAMES - 1)];
        memcpy(&out[i * 2], &f, sizeof f);   // KEGS packs L,R as native int16s
        int v = out[i * 2] + out[i * 2 + 1];
        if (v < lo) lo = v;
        if (v > hi) hi = v;
    }
    atomic_store_explicit(&s_read, r + have, memory_order_release);
    note_level(have > 0 && hi - lo >= QUIET_SPAN, have);
    return have;
}

void kegs_audio_take_stats(KegsAudioStats *s) {
    s->reads = atomic_exchange(&s_reads, 0);
    s->short_reads = atomic_exchange(&s_short_reads, 0);
    s->missing = atomic_exchange(&s_missing, 0);
    s->dropped = atomic_exchange(&s_dropped, 0);
    unsigned min = atomic_exchange(&s_min_fill, UINT32_MAX);
    s->min_fill = min == UINT32_MAX ? 0 : min;
    s->fill = atomic_load(&s_write) - atomic_load(&s_read);
    s->sound_frames = atomic_exchange(&s_sound_frames, 0);
    s->silent_frames = atomic_exchange(&s_silent_frames, 0);
    s->silent_gaps = atomic_exchange(&s_silent_gaps, 0);
    s->quiet_reads = atomic_exchange(&s_quiet_reads, 0);
    s->dropouts = atomic_exchange(&s_dropouts, 0);
}
