#include "strokes.h"

#include <pthread.h>
#include <string.h>

#include "libretro.h"

#define QUEUE 256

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

static void hand_on(change c) {
    if (c.down) {
        if (holds[c.key]++ == 0) press(c.key, true);
    } else if (holds[c.key] > 0 && --holds[c.key] == 0) {
        press(c.key, false);
    }
}

void strokes_step(void) {
    bool changed[RETROK_LAST] = {false};
    pthread_mutex_lock(&lock);
    while (press && count > 0) {
        change *next = &queue[head];
        if (next->wait > 0) {
            next->wait--;
            break;
        }
        // A key changed this frame already waits for the next: a press let go
        // before the frame ran would never be seen down.
        if (changed[next->key]) break;
        changed[next->key] = true;
        hand_on(*next);
        head = (head + 1) % QUEUE;
        count--;
    }
    pthread_mutex_unlock(&lock);
}

void strokes_close(void) {
    pthread_mutex_lock(&lock);
    head = count = 0;
    memset(holds, 0, sizeof holds);
    press = NULL;
    pthread_mutex_unlock(&lock);
}
