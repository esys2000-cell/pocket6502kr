// The sound ring's tests (sound_ring.h).
//
//     sound_ring_test <case>
//     sound_ring_test --list
#define _POSIX_C_SOURCE 200809L

#include <pthread.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include "sound_ring.h"

#define CHECK(cond)                                                     \
    do {                                                                \
        if (!(cond)) {                                                  \
            fprintf(stderr, "%s:%d: failed: %s\n", __FILE__, __LINE__, #cond); \
            exit(1);                                                    \
        }                                                               \
    } while (0)

// `frames` frames counting up from `from`: left n, right -n.
static void count(int16_t *samples, size_t frames, int from) {
    for (size_t i = 0; i < frames; i++) {
        samples[2 * i] = (int16_t)(from + (int)i);
        samples[2 * i + 1] = (int16_t)-(from + (int)i);
    }
}

static void frames_come_out_in_order_round_the_ring(void) {
    sound_ring *ring = sound_ring_new(8);
    int16_t in[12], out[12];
    int next = 1;
    for (int round = 0; round < 5; round++) {  // past the end of the ring, and round again
        count(in, 6, next);
        CHECK(sound_ring_write(ring, in, 6) == 6);
        CHECK(sound_ring_read(ring, out, 6, 100) == 6);
        CHECK(memcmp(in, out, sizeof(int16_t) * 12) == 0);
        next += 6;
    }
    sound_ring_free(ring);
}

static void what_doesnt_fit_is_dropped(void) {
    sound_ring *ring = sound_ring_new(8);
    int16_t in[20], out[20];
    count(in, 10, 1);
    CHECK(sound_ring_write(ring, in, 10) == 8);
    CHECK(sound_ring_read(ring, out, 10, 100) == 8);
    CHECK(out[2 * 7] == 8);
    sound_ring_free(ring);
}

static void what_isnt_there_yet_is_silence(void) {
    sound_ring *ring = sound_ring_new(8);
    int16_t in[4], out[12];
    memset(out, 0x55, sizeof out);
    count(in, 2, 1);
    sound_ring_write(ring, in, 2);
    CHECK(sound_ring_read(ring, out, 6, 100) == 2);
    for (int i = 4; i < 12; i++) CHECK(out[i] == 0);
    sound_ring_free(ring);
}

static void the_volume_is_applied_as_its_read(void) {
    sound_ring *ring = sound_ring_new(8);
    int16_t in[4] = {1000, -1000, 200, -200}, out[4];
    sound_ring_write(ring, in, 2);
    sound_ring_read(ring, out, 1, 50);
    CHECK(out[0] == 500 && out[1] == -500);
    sound_ring_read(ring, out, 1, 0);  // muted
    CHECK(out[0] == 0 && out[1] == 0);
    sound_ring_free(ring);
}

// A writer and a reader on their own threads: every frame arrives, in order.
enum { TOTAL = 200000, CHUNK = 64 };
static sound_ring *shared;

static void *writer(void *unused) {
    (void)unused;
    int16_t in[CHUNK * 2];
    for (int sent = 0; sent < TOTAL;) {
        int n = TOTAL - sent < CHUNK ? TOTAL - sent : CHUNK;
        count(in, (size_t)n, sent);
        sent += (int)sound_ring_write(shared, in, (size_t)n);
    }
    return NULL;
}

static void a_writer_and_reader_together_lose_nothing_that_fits(void) {
    shared = sound_ring_new(1024);
    pthread_t thread;
    CHECK(pthread_create(&thread, NULL, writer, NULL) == 0);
    int16_t out[CHUNK * 2];
    for (int got = 0; got < TOTAL;) {
        size_t n = sound_ring_read(shared, out, CHUNK, 100);
        for (size_t i = 0; i < n; i++) CHECK(out[2 * i] == (int16_t)(got + (int)i));
        got += (int)n;
    }
    pthread_join(thread, NULL);
    sound_ring_free(shared);
}

typedef struct {
    const char *name;
    void (*run)(void);
} test_case;

#define CASE(f) {#f, f}
static const test_case cases[] = {
    CASE(frames_come_out_in_order_round_the_ring),
    CASE(what_doesnt_fit_is_dropped),
    CASE(what_isnt_there_yet_is_silence),
    CASE(the_volume_is_applied_as_its_read),
    CASE(a_writer_and_reader_together_lose_nothing_that_fits),
};

int main(int argc, char **argv) {
    size_t n = sizeof cases / sizeof cases[0];
    if (argc == 2 && strcmp(argv[1], "--list") == 0) {
        for (size_t i = 0; i < n; i++) puts(cases[i].name);
        return 0;
    }
    for (size_t i = 0; argc == 2 && i < n; i++) {
        if (strcmp(cases[i].name, argv[1]) == 0) {
            cases[i].run();
            return 0;
        }
    }
    fprintf(stderr, "usage: %s <case> | --list\n", argv[0]);
    return 2;
}
