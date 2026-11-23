// The sound stream's tests (sound_stream.h), on the fake phone
// (fake_aaudio.h).
//
//     sound_stream_test <case>
//     sound_stream_test --list
#define _POSIX_C_SOURCE 200809L

#include <stdatomic.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>

#include "fake_aaudio.h"
#include "sound_stream.h"

#define CHECK(cond)                                                     \
    do {                                                                \
        if (!(cond)) {                                                  \
            fprintf(stderr, "%s:%d: failed: %s\n", __FILE__, __LINE__, #cond); \
            exit(1);                                                    \
        }                                                               \
    } while (0)

#define RATE 48000

// The owner: fills every frame with `level`, and counts the frames asked for.
typedef struct {
    int16_t level;
    atomic_int asked;
} owner;

static void fill(void *user, int16_t *out, int32_t frames) {
    owner *o = user;
    for (int32_t i = 0; i < frames * 2; i++) out[i] = o->level;
    atomic_fetch_add(&o->asked, frames);
}

static void sleep_ms(int ms) { nanosleep(&(struct timespec){0, (long)ms * 1000000L}, NULL); }

static void a_stream_opens_paused_at_its_rate(void) {
    owner o = {0};
    sound_stream *s = sound_stream_open("test", RATE, fill, &o);
    CHECK(s);
    CHECK(fake_opened() == 1);
    CHECK(fake_state_of(fake_newest()) == FAKE_OPEN);
    sound_stream_close(s);
    CHECK(fake_state_of(fake_newest()) == FAKE_CLOSED);
}

static void play_and_pause_start_and_pause_the_phone_stream(void) {
    owner o = {0};
    sound_stream *s = sound_stream_open("test", RATE, fill, &o);
    sound_stream_play(s);
    CHECK(fake_state_of(fake_newest()) == FAKE_STARTED);
    sound_stream_pause(s);
    CHECK(fake_state_of(fake_newest()) == FAKE_PAUSED);
    sound_stream_close(s);
}

static void the_phone_plays_what_the_owner_fills(void) {
    owner o = {.level = 1234};
    sound_stream *s = sound_stream_open("test", RATE, fill, &o);
    sound_stream_play(s);
    int16_t out[2 * 64];
    fake_pull(fake_newest(), out, 64);
    CHECK(atomic_load(&o.asked) == 64);
    CHECK(out[0] == 1234 && out[2 * 64 - 1] == 1234);
    sound_stream_close(s);
}

static void a_disconnect_opens_a_new_phone_stream_playing_as_before(void) {
    owner o = {.level = 7};
    sound_stream *s = sound_stream_open("test", RATE, fill, &o);
    sound_stream_play(s);
    AAudioStream *first = fake_newest();
    fake_report(first, AAUDIO_ERROR_DISCONNECTED);
    CHECK(fake_wait_opened(2));
    sleep_ms(50);  // the reopen starts the new one after opening it
    CHECK(fake_state_of(first) == FAKE_CLOSED);
    CHECK(fake_state_of(fake_newest()) == FAKE_STARTED);
    int16_t out[2 * 8];
    fake_pull(fake_newest(), out, 8);
    CHECK(out[0] == 7);
    sound_stream_close(s);
}

static void a_disconnect_while_paused_reopens_paused(void) {
    owner o = {0};
    sound_stream *s = sound_stream_open("test", RATE, fill, &o);
    sound_stream_play(s);
    sound_stream_pause(s);
    fake_report(fake_newest(), AAUDIO_ERROR_DISCONNECTED);
    CHECK(fake_wait_opened(2));
    sleep_ms(50);
    CHECK(fake_state_of(fake_newest()) == FAKE_OPEN);
    sound_stream_close(s);
}

static void two_disconnects_of_one_phone_stream_reopen_once(void) {
    owner o = {0};
    sound_stream *s = sound_stream_open("test", RATE, fill, &o);
    AAudioStream *first = fake_newest();
    fake_report(first, AAUDIO_ERROR_DISCONNECTED);
    fake_report(first, AAUDIO_ERROR_DISCONNECTED);
    CHECK(fake_wait_opened(2));
    sleep_ms(100);
    CHECK(fake_opened() == 2);
    CHECK(fake_state_of(fake_newest()) != FAKE_CLOSED);
    sound_stream_close(s);
}

static void other_errors_dont_reopen(void) {
    owner o = {0};
    sound_stream *s = sound_stream_open("test", RATE, fill, &o);
    fake_report(fake_newest(), AAUDIO_ERROR_TIMEOUT);
    sleep_ms(100);
    CHECK(fake_opened() == 1);
    CHECK(fake_state_of(fake_newest()) != FAKE_CLOSED);
    sound_stream_close(s);
}

static void glitches_count_across_reopens(void) {
    owner o = {0};
    sound_stream *s = sound_stream_open("test", RATE, fill, &o);
    fake_set_xruns(fake_newest(), 3);
    CHECK(sound_stream_glitches(s) == 3);
    fake_report(fake_newest(), AAUDIO_ERROR_DISCONNECTED);
    CHECK(fake_wait_opened(2));
    sleep_ms(50);
    fake_set_xruns(fake_newest(), 2);
    CHECK(sound_stream_glitches(s) == 5);
    sound_stream_close(s);
}

static void a_rate_the_phone_wont_give_opens_nothing(void) {
    owner o = {0};
    fake_give_rate(44100);
    CHECK(sound_stream_open("test", RATE, fill, &o) == NULL);
    CHECK(fake_state_of(fake_newest()) == FAKE_CLOSED);
}

static void no_stream_from_the_phone_opens_nothing(void) {
    owner o = {0};
    fake_refuse_opens(true);
    CHECK(sound_stream_open("test", RATE, fill, &o) == NULL);
    sound_stream_close(NULL);
}

static void after_a_reopen_the_phone_refused_play_asks_again(void) {
    owner o = {0};
    sound_stream *s = sound_stream_open("test", RATE, fill, &o);
    sound_stream_play(s);
    fake_refuse_opens(true);
    fake_report(fake_newest(), AAUDIO_ERROR_DISCONNECTED);
    sleep_ms(100);
    CHECK(fake_opened() == 1);
    CHECK(fake_state_of(fake_newest()) == FAKE_CLOSED);
    sound_stream_pause(s);  // silent meanwhile, and nothing to pause
    CHECK(sound_stream_glitches(s) == 0);
    fake_refuse_opens(false);
    sound_stream_play(s);
    CHECK(fake_opened() == 2);
    CHECK(fake_state_of(fake_newest()) == FAKE_STARTED);
    sound_stream_close(s);
}

static void closing_during_a_reopen_waits_for_it(void) {
    owner o = {0};
    sound_stream *s = sound_stream_open("test", RATE, fill, &o);
    sound_stream_play(s);
    fake_slow_opens(100);
    fake_report(fake_newest(), AAUDIO_ERROR_DISCONNECTED);
    sleep_ms(20);  // the reopen is opening its new stream now
    sound_stream_close(s);
    // Nothing of the stream is left playing, and the sanitizers saw no use after free.
    CHECK(fake_state_of(fake_newest()) == FAKE_CLOSED);
}

static void closing_as_the_phone_disconnects_leaves_nothing_open(void) {
    for (int round = 0; round < 20; round++) {
        fake_reset();
        owner o = {0};
        sound_stream *s = sound_stream_open("test", RATE, fill, &o);
        sound_stream_play(s);
        fake_report(fake_newest(), AAUDIO_ERROR_DISCONNECTED);
        sound_stream_close(s);
        sleep_ms(5);
        for (AAudioStream *newest = fake_newest(); newest; newest = NULL) {
            CHECK(fake_state_of(newest) == FAKE_CLOSED);
        }
    }
}

typedef struct {
    const char *name;
    void (*run)(void);
} test_case;

#define CASE(fn) {#fn, fn}
static const test_case cases[] = {
    CASE(a_stream_opens_paused_at_its_rate),
    CASE(play_and_pause_start_and_pause_the_phone_stream),
    CASE(the_phone_plays_what_the_owner_fills),
    CASE(a_disconnect_opens_a_new_phone_stream_playing_as_before),
    CASE(a_disconnect_while_paused_reopens_paused),
    CASE(two_disconnects_of_one_phone_stream_reopen_once),
    CASE(other_errors_dont_reopen),
    CASE(glitches_count_across_reopens),
    CASE(a_rate_the_phone_wont_give_opens_nothing),
    CASE(no_stream_from_the_phone_opens_nothing),
    CASE(after_a_reopen_the_phone_refused_play_asks_again),
    CASE(closing_during_a_reopen_waits_for_it),
    CASE(closing_as_the_phone_disconnects_leaves_nothing_open),
};

int main(int argc, char **argv) {
    size_t n = sizeof cases / sizeof cases[0];
    if (argc == 2 && strcmp(argv[1], "--list") == 0) {
        for (size_t i = 0; i < n; i++) puts(cases[i].name);
        return 0;
    }
    if (argc != 2) {
        fprintf(stderr, "usage: %s <case> | --list\n", argv[0]);
        return 2;
    }
    for (size_t i = 0; i < n; i++) {
        if (strcmp(argv[1], cases[i].name) == 0) {
            fake_reset();
            cases[i].run();
            fake_reset();
            return 0;
        }
    }
    fprintf(stderr, "no case %s\n", argv[1]);
    return 2;
}
