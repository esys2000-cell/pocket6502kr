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
#include <string.h>
#include "defc.h"
#include "sound.h"

extern int g_audio_enable;
extern word32 *g_sound_shm_addr;

int g_preferred_rate = 48000;

#define RING_FRAMES (16 * 1024)   // power of two; about 0.34 s at 48 kHz

static word32 s_ring[RING_FRAMES];
static atomic_uint s_write;       // frames written, wraps
static atomic_uint s_read;        // frames read, wraps
static int s_shm_pos;             // next frame KEGS gives us in g_sound_shm_addr

static void ring_put(word32 frame) {
    unsigned w = atomic_load_explicit(&s_write, memory_order_relaxed);
    unsigned r = atomic_load_explicit(&s_read, memory_order_acquire);
    if (w - r >= RING_FRAMES) return;   // full: drop rather than block KEGS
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
    for (int i = 0; i < size; i++) {
        ring_put(real_samps ? g_sound_shm_addr[s_shm_pos] : 0);
        if (++s_shm_pos >= SOUND_SHM_SAMP_SIZE) s_shm_pos = 0;
    }
}

// Audio thread: copies up to [frames] stereo frames (L, R int16 pairs)
// into [out]; returns how many it had. The rest of [out] is left alone.
int kegs_audio_read(short *out, int frames) {
    unsigned r = atomic_load_explicit(&s_read, memory_order_relaxed);
    unsigned w = atomic_load_explicit(&s_write, memory_order_acquire);
    int have = (int)(w - r);
    if (have > frames) have = frames;
    for (int i = 0; i < have; i++) {
        word32 f = s_ring[(r + i) & (RING_FRAMES - 1)];
        memcpy(&out[i * 2], &f, sizeof f);   // KEGS packs L,R as native int16s
    }
    atomic_store_explicit(&s_read, r + have, memory_order_release);
    return have;
}
