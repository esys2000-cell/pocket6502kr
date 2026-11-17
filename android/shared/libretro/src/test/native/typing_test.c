// Typing's tests (typing.h).
//
//     typing_test <case>
//     typing_test --list
#define _POSIX_C_SOURCE 200809L

#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include "libretro.h"
#include "typing.h"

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
    for (unsigned i = 0; i < n; i++, frame++) typing_step();
}

static bool was(size_t i, unsigned at, unsigned key, bool down) {
    return i < n_changes && changes[i].frame == at && changes[i].key == key && changes[i].down == down;
}

// A table like a family's: 'a' and 'b' are keys of their own, '!' is SHIFT
// and 1, and '~' the machine hasn't got.
static void start_typing(const char *text) {
    static typing_stroke table[TYPING_TABLE_SIZE];
    table['a'] = (typing_stroke){RETROK_a, 0};
    table['b'] = (typing_stroke){RETROK_b, 0};
    table['!'] = (typing_stroke){RETROK_1, RETROK_LSHIFT};
    typing_init(table, record);
    CHECK(typing_start((const uint8_t *)text, strlen(text)) == (int)strlen(text));
}

static void a_key_is_held_three_frames_then_two_frames_gap(void) {
    start_typing("ab");
    frames(20);
    CHECK(n_changes == 4);
    CHECK(was(0, 0, RETROK_a, true));
    CHECK(was(1, 3, RETROK_a, false));
    CHECK(was(2, 5, RETROK_b, true));
    CHECK(was(3, 8, RETROK_b, false));
}

static void a_modifier_goes_down_a_frame_before_its_key_and_up_a_frame_after(void) {
    start_typing("!a");
    frames(20);
    CHECK(n_changes == 6);
    CHECK(was(0, 0, RETROK_LSHIFT, true));
    CHECK(was(1, 1, RETROK_1, true));
    CHECK(was(2, 4, RETROK_1, false));
    CHECK(was(3, 5, RETROK_LSHIFT, false));
    CHECK(was(4, 7, RETROK_a, true));
    CHECK(was(5, 10, RETROK_a, false));
}

static void a_byte_the_machine_cant_type_is_skipped(void) {
    start_typing("~a");
    frames(10);
    CHECK(n_changes == 2);
    CHECK(was(0, 0, RETROK_a, true));
}

static void remaining_counts_down_and_is_minus_one_when_done(void) {
    CHECK(typing_remaining() == -1);
    start_typing("ab");
    CHECK(typing_remaining() == 2);
    frames(1);  // a down
    CHECK(typing_remaining() == 2);
    frames(3);  // a up
    CHECK(typing_remaining() == 1);
    frames(20);
    CHECK(typing_remaining() == -1);
}

static void cancelling_lets_go_of_the_key_thats_down(void) {
    start_typing("!ab");
    frames(2);  // SHIFT and 1 down
    typing_cancel();
    frames(20);
    CHECK(n_changes == 4);
    CHECK(changes[2].key == RETROK_1 && !changes[2].down);
    CHECK(changes[3].key == RETROK_LSHIFT && !changes[3].down);
    CHECK(typing_remaining() == -1);
}

static void a_new_paste_replaces_whats_left_once_the_stroke_under_way_ends(void) {
    start_typing("aa");
    frames(1);  // the first a down
    CHECK(typing_start((const uint8_t *)"b", 1) == 1);
    frames(20);
    CHECK(n_changes == 4);
    CHECK(was(1, 3, RETROK_a, false));
    CHECK(was(2, 5, RETROK_b, true));
}

typedef struct {
    const char *name;
    void (*run)(void);
} test_case;

#define CASE(f) {#f, f}
static const test_case cases[] = {
    CASE(a_key_is_held_three_frames_then_two_frames_gap),
    CASE(a_modifier_goes_down_a_frame_before_its_key_and_up_a_frame_after),
    CASE(a_byte_the_machine_cant_type_is_skipped),
    CASE(remaining_counts_down_and_is_minus_one_when_done),
    CASE(cancelling_lets_go_of_the_key_thats_down),
    CASE(a_new_paste_replaces_whats_left_once_the_stroke_under_way_ends),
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
            typing_close();
            return 0;
        }
    }
    fprintf(stderr, "usage: %s <case> | --list\n", argv[0]);
    return 2;
}
