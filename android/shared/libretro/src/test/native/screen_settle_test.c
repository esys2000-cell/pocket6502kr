// The settled screen's tests (screen_settle.h).
//
//     screen_settle_test <case>
//     screen_settle_test --list
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include "screen_settle.h"

#define CHECK(cond)                                                     \
    do {                                                                \
        if (!(cond)) {                                                  \
            fprintf(stderr, "%s:%d: failed: %s\n", __FILE__, __LINE__, #cond); \
            exit(1);                                                    \
        }                                                               \
    } while (0)

static const fb_screen STANDARD = {.known = true, .x = 40, .y = 36, .width = 640, .height = 512};
static const fb_screen SHORTER = {.known = true, .x = 40, .y = 36, .width = 640, .height = 400};

static bool is(fb_screen a, fb_screen b) {
    return a.known == b.known && a.x == b.x && a.y == b.y && a.width == b.width && a.height == b.height;
}

static void the_first_screen_known_is_taken_at_once(void) {
    screen_settle settle = {0};
    CHECK(!screen_settle_next(&settle, FB_SCREEN_UNKNOWN).known);
    CHECK(is(screen_settle_next(&settle, STANDARD), STANDARD));
}

static void a_new_screen_is_taken_once_it_has_held(void) {
    screen_settle settle = {0};
    screen_settle_next(&settle, STANDARD);
    for (unsigned i = 1; i < SCREEN_SETTLE_FRAMES; i++) CHECK(is(screen_settle_next(&settle, SHORTER), STANDARD));
    CHECK(is(screen_settle_next(&settle, SHORTER), SHORTER));
}

static void a_screen_that_flickers_back_never_settles(void) {
    screen_settle settle = {0};
    screen_settle_next(&settle, STANDARD);
    for (unsigned i = 0; i < 10 * SCREEN_SETTLE_FRAMES; i++)
        CHECK(is(screen_settle_next(&settle, i % 2 ? STANDARD : SHORTER), STANDARD));
}

static void frames_that_say_nothing_change_nothing(void) {
    screen_settle settle = {0};
    screen_settle_next(&settle, STANDARD);
    for (unsigned i = 0; i < 2 * SCREEN_SETTLE_FRAMES; i++) CHECK(is(screen_settle_next(&settle, FB_SCREEN_UNKNOWN), STANDARD));
}

typedef struct {
    const char *name;
    void (*run)(void);
} test_case;

#define CASE(f) {#f, f}
static const test_case cases[] = {
    CASE(the_first_screen_known_is_taken_at_once),
    CASE(a_new_screen_is_taken_once_it_has_held),
    CASE(a_screen_that_flickers_back_never_settles),
    CASE(frames_that_say_nothing_change_nothing),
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
