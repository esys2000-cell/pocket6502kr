// The keys' strokes' tests (strokes.h).
//
//     strokes_test <case>
//     strokes_test --list
#define _POSIX_C_SOURCE 200809L

#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include "libretro.h"
#include "strokes.h"

#define CHECK(cond)                                                     \
    do {                                                                \
        if (!(cond)) {                                                  \
            fprintf(stderr, "%s:%d: failed: %s\n", __FILE__, __LINE__, #cond); \
            exit(1);                                                    \
        }                                                               \
    } while (0)

// What reached the core: each key change, and the frame it came before.
typedef struct {
    unsigned frame, key;
    bool down;
} change;

static change changes[64];
static size_t n_changes;
static unsigned frame;

static void record(unsigned key, bool down) {
    CHECK(n_changes < sizeof changes / sizeof changes[0]);
    changes[n_changes++] = (change){frame, key, down};
}

static void frames(unsigned n) {
    for (unsigned i = 0; i < n; i++, frame++) strokes_step();
}

static bool was(size_t i, unsigned at, unsigned key, bool down) {
    return i < n_changes && changes[i].frame == at && changes[i].key == key && changes[i].down == down;
}

// "!" as a C64 keyboard's code: 1 with SHIFT held.
static const uint32_t BANG = RETROK_1 | (uint32_t)RETROK_LSHIFT << 16;

static void a_key_goes_down_and_up_in_the_frames_it_was_pressed_and_let_go_in(void) {
    strokes_init(record);
    strokes_key(RETROK_a, true);
    frames(3);
    strokes_key(RETROK_a, false);
    frames(3);
    CHECK(n_changes == 2);
    CHECK(was(0, 0, RETROK_a, true));
    CHECK(was(1, 3, RETROK_a, false));
}

static void a_modifier_goes_down_a_frame_before_its_key_and_up_a_frame_after(void) {
    strokes_init(record);
    strokes_key(BANG, true);
    frames(3);
    strokes_key(BANG, false);
    frames(3);
    CHECK(n_changes == 4);
    CHECK(was(0, 0, RETROK_LSHIFT, true));
    CHECK(was(1, 1, RETROK_1, true));
    // 1 went down at frame 1, so it can go up at frame 4 at the soonest.
    CHECK(was(2, 4, RETROK_1, false));
    CHECK(was(3, 5, RETROK_LSHIFT, false));
}

static void a_key_held_twice_goes_up_when_the_last_lets_go(void) {
    strokes_init(record);
    strokes_key(RETROK_LSHIFT, true);
    frames(1);
    strokes_key(BANG, true);
    frames(2);
    strokes_key(BANG, false);
    frames(4);
    CHECK(n_changes == 3);
    CHECK(was(0, 0, RETROK_LSHIFT, true));
    CHECK(was(1, 2, RETROK_1, true));
    CHECK(was(2, 5, RETROK_1, false));
    strokes_key(RETROK_LSHIFT, false);
    frames(1);
    CHECK(n_changes == 4);
    CHECK(was(3, 7, RETROK_LSHIFT, false));
}

static void keys_keep_their_order(void) {
    strokes_init(record);
    strokes_key(BANG, true);
    strokes_key(RETROK_a, true);
    frames(3);
    CHECK(n_changes == 3);
    CHECK(was(0, 0, RETROK_LSHIFT, true));
    CHECK(was(1, 1, RETROK_1, true));
    CHECK(was(2, 1, RETROK_a, true));
}

static void a_quick_press_stays_down_and_up_three_frames(void) {
    strokes_init(record);
    strokes_key(RETROK_6, true);
    strokes_key(RETROK_6, false);
    strokes_key(RETROK_6, true);
    strokes_key(RETROK_6, false);
    frames(10);
    CHECK(n_changes == 4);
    CHECK(was(0, 0, RETROK_6, true));
    CHECK(was(1, 3, RETROK_6, false));
    CHECK(was(2, 6, RETROK_6, true));
    CHECK(was(3, 9, RETROK_6, false));
}

static void a_quick_press_holds_back_the_keys_after_it(void) {
    strokes_init(record);
    strokes_key(RETROK_p, true);
    strokes_key(RETROK_p, false);
    strokes_key(RETROK_r, true);
    strokes_key(RETROK_r, false);
    frames(7);
    CHECK(n_changes == 4);
    CHECK(was(0, 0, RETROK_p, true));
    CHECK(was(1, 3, RETROK_p, false));
    CHECK(was(2, 3, RETROK_r, true));
    CHECK(was(3, 6, RETROK_r, false));
}

static void a_code_thats_no_key_is_dropped(void) {
    strokes_init(record);
    strokes_key(0, true);
    strokes_key(RETROK_LAST, true);
    frames(3);
    CHECK(n_changes == 0);
}

static void closing_forgets_whats_held_and_queued(void) {
    strokes_init(record);
    strokes_key(RETROK_LSHIFT, true);
    frames(1);
    strokes_key(RETROK_a, true);
    strokes_close();
    strokes_init(record);
    frames(2);
    CHECK(n_changes == 1);
    strokes_key(RETROK_LSHIFT, true);
    frames(1);
    CHECK(n_changes == 2);
    CHECK(was(1, 3, RETROK_LSHIFT, true));
}

typedef struct {
    const char *name;
    void (*run)(void);
} test_case;

#define CASE(f) {#f, f}
static const test_case cases[] = {
    CASE(a_key_goes_down_and_up_in_the_frames_it_was_pressed_and_let_go_in),
    CASE(a_modifier_goes_down_a_frame_before_its_key_and_up_a_frame_after),
    CASE(a_key_held_twice_goes_up_when_the_last_lets_go),
    CASE(keys_keep_their_order),
    CASE(a_quick_press_stays_down_and_up_three_frames),
    CASE(a_quick_press_holds_back_the_keys_after_it),
    CASE(a_code_thats_no_key_is_dropped),
    CASE(closing_forgets_whats_held_and_queued),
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
            strokes_close();
            return 0;
        }
    }
    fprintf(stderr, "usage: %s <case> | --list\n", argv[0]);
    return 2;
}
