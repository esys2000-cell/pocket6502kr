#include "strokes.h"

#include <pthread.h>
#include <string.h>

#include "libretro.h"

#define QUEUE 256
// The fewest frames a key stays down, or up, at the core. VICE latches a key
// change up to a frame late, at random, and the C64 reads its keyboard every
// 1/60 s; three frames are read whatever the delay, as typing's are.
#define MIN_FRAMES 3

// A key change to hand on, once `wait` frames have passed with it first in line.
typedef struct {
    uint16_t key;
    bool down;
    uint8_t wait;
} change;

static pthread_mutex_t lock = PTHREAD_MUTEX_INITIALIZER;
static strokes_key_fn press;
static change queue[QUEUE];
static size_t head, count;
// How many of the presses handed on hold each key.
static uint8_t holds[RETROK_LAST];
// Frames stepped, and the first frame each key may next go down or up at the core.
static uint32_t frame;
static uint32_t ready_at[RETROK_LAST];

void strokes_init(strokes_key_fn key_fn) {
    pthread_mutex_lock(&lock);
    press = key_fn;
    pthread_mutex_unlock(&lock);
}

static void push(unsigned key, bool down, uint8_t wait) {
    if (key == 0 || key >= RETROK_LAST || count == QUEUE) return;
    queue[(head + count) % QUEUE] = (change){(uint16_t)key, down, wait};
    count++;
}

void strokes_key(uint32_t code, bool down) {
    unsigned key = code & 0xFFFF, modifier = code >> 16;
    pthread_mutex_lock(&lock);
    if (modifier && down) push(modifier, true, 0);
    push(key, down, modifier && down ? 1 : 0);
    if (modifier && !down) push(modifier, false, 1);
    pthread_mutex_unlock(&lock);
}

// Whether handing `c` on moves its key at the core, not just its count of holds.
static bool moves_key(change c) {
    return c.down ? holds[c.key] == 0 : holds[c.key] == 1;
}

static void hand_on(change c) {
    if (moves_key(c)) {
        press(c.key, c.down);
        ready_at[c.key] = frame + MIN_FRAMES;
    }
    if (c.down) {
        holds[c.key]++;
    } else if (holds[c.key] > 0) {
        holds[c.key]--;
    }
}

void strokes_step(void) {
    pthread_mutex_lock(&lock);
    while (press && count > 0) {
        change *next = &queue[head];
        if (next->wait > 0) {
            next->wait--;
            break;
        }
        // Too soon after its key's last move, it waits, and the changes behind it.
        if (moves_key(*next) && frame < ready_at[next->key]) break;
        hand_on(*next);
        head = (head + 1) % QUEUE;
        count--;
    }
    frame++;
    pthread_mutex_unlock(&lock);
}

void strokes_close(void) {
    pthread_mutex_lock(&lock);
    head = count = 0;
    frame = 0;
    memset(holds, 0, sizeof holds);
    memset(ready_at, 0, sizeof ready_at);
    press = NULL;
    pthread_mutex_unlock(&lock);
}
