#include "typing.h"

#include <pthread.h>
#include <stdlib.h>
#include <string.h>

// Frames a key is held, and frames between one stroke and the next.
#define HOLD_FRAMES 3
#define GAP_FRAMES 2

// A stroke's steps, a frame or more each.
typedef enum { IDLE, MODIFIER_DOWN, KEY_DOWN, KEY_UP } step;

static pthread_mutex_t lock = PTHREAD_MUTEX_INITIALIZER;
static typing_stroke table[TYPING_TABLE_SIZE];
static typing_key_fn press;
static uint8_t *queue;
static size_t queued, next;
static typing_stroke held;
static step now = IDLE;
static int frames_left;

void typing_init(const typing_stroke strokes[TYPING_TABLE_SIZE], typing_key_fn key_fn) {
    pthread_mutex_lock(&lock);
    memcpy(table, strokes, sizeof table);
    press = key_fn;
    pthread_mutex_unlock(&lock);
}

int typing_start(const uint8_t *keys, size_t count) {
    uint8_t *copy = malloc(count ? count : 1);
    if (!copy) return -1;
    memcpy(copy, keys, count);
    pthread_mutex_lock(&lock);
    free(queue);
    queue = copy;
    queued = count;
    next = 0;
    pthread_mutex_unlock(&lock);
    return (int)count;
}

void typing_cancel(void) {
    pthread_mutex_lock(&lock);
    free(queue);
    queue = NULL;
    queued = next = 0;
    pthread_mutex_unlock(&lock);
}

int typing_remaining(void) {
    pthread_mutex_lock(&lock);
    size_t left = queued - next + (now != IDLE ? 1 : 0);
    pthread_mutex_unlock(&lock);
    return left > 0 ? (int)left : -1;
}

// The next queued byte the machine has a key for; key 0 when none is left.
static typing_stroke next_stroke(void) {
    while (next < queued) {
        typing_stroke s = table[queue[next++]];
        if (s.key) return s;
    }
    return (typing_stroke){0, 0};
}

static void press_key(void) {
    press(held.key, true);
    now = KEY_DOWN;
    frames_left = HOLD_FRAMES;
}

// One frame on, under the lock.
static void advance(void) {
    if (frames_left > 0 && --frames_left > 0) return;
    switch (now) {
    case IDLE:
        held = next_stroke();
        if (!held.key) return;
        if (held.modifier) {
            press(held.modifier, true);
            now = MODIFIER_DOWN;
            frames_left = 1;
        } else {
            press_key();
        }
        return;
    case MODIFIER_DOWN:
        press_key();
        return;
    case KEY_DOWN:
        press(held.key, false);
        if (held.modifier) {
            now = KEY_UP;
            frames_left = 1;
            return;
        }
        break;
    case KEY_UP:
        press(held.modifier, false);
        break;
    }
    now = IDLE;
    frames_left = GAP_FRAMES;
}

void typing_step(void) {
    pthread_mutex_lock(&lock);
    if (press) advance();
    pthread_mutex_unlock(&lock);
}

void typing_close(void) {
    pthread_mutex_lock(&lock);
    free(queue);
    queue = NULL;
    queued = next = 0;
    now = IDLE;
    frames_left = 0;
    memset(table, 0, sizeof table);
    press = NULL;
    pthread_mutex_unlock(&lock);
}
