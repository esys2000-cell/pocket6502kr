// The shared frame's tests (frame_buffer.h).
//
//     frame_buffer_test <case>
//     frame_buffer_test --list
#define _POSIX_C_SOURCE 200809L

#include <pthread.h>
#include <stdatomic.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>

#include "frame_buffer.h"

#define CHECK(cond)                                                     \
    do {                                                                \
        if (!(cond)) {                                                  \
            fprintf(stderr, "%s:%d: failed: %s\n", __FILE__, __LINE__, #cond); \
            exit(1);                                                    \
        }                                                               \
    } while (0)

enum { W = 4, H = 2 };

static const fb_crop WHOLE = {FB_CROP_EDGES, 0, 0, 0, 0};

static fb_region *region_for(unsigned w, unsigned h, void **memory) {
    size_t size = fb_region_size(w, h);
    *memory = malloc(size);
    fb_region *region = fb_init(*memory, size);
    CHECK(region != NULL);
    return region;
}

// A whole frame of `value` bytes.
static void write_frame(fb_region *region, unsigned w, unsigned h, uint8_t value) {
    uint8_t *out = fb_begin_write(region, w, h);
    CHECK(out != NULL);
    memset(out, value, (size_t)w * h * 4);
    fb_end_write(region, FB_SCREEN_UNKNOWN);
}

static void another_process_finds_the_region_and_nothing_else(void) {
    void *memory;
    fb_region *region = region_for(W, H, &memory);
    CHECK(fb_attach(memory, fb_region_size(W, H)) == region);
    CHECK(fb_attach(memory, 8) == NULL);
    static uint8_t zeros[256];
    CHECK(fb_attach(zeros, sizeof zeros) == NULL);
    free(memory);
}

static void a_frame_is_copied_once_unless_forced(void) {
    void *memory;
    fb_region *region = region_for(W, H, &memory);
    fb_reader *reader = fb_reader_open(region);
    uint8_t bitmap[W * H * 4];
    unsigned w = 0, h = 0;
    CHECK(fb_read(reader, bitmap, W, H, W * 4, WHOLE, true, &w, &h) == FB_NO_NEW_FRAME);

    write_frame(region, W, H, 7);
    CHECK(fb_read(reader, bitmap, W, H, W * 4, WHOLE, false, &w, &h) == FB_COPIED);
    CHECK(w == W && h == H && bitmap[0] == 7 && bitmap[sizeof bitmap - 1] == 7);
    CHECK(fb_read(reader, bitmap, W, H, W * 4, WHOLE, false, &w, &h) == FB_NO_NEW_FRAME);
    memset(bitmap, 0, sizeof bitmap);
    CHECK(fb_read(reader, bitmap, W, H, W * 4, WHOLE, true, &w, &h) == FB_COPIED);
    CHECK(bitmap[0] == 7);
    fb_reader_close(reader);
    free(memory);
}

static void each_reader_has_the_frame_once(void) {
    void *memory;
    fb_region *region = region_for(W, H, &memory);
    fb_reader *screen = fb_reader_open(region), *snapshot = fb_reader_open(region);
    uint8_t bitmap[W * H * 4];
    unsigned w, h;
    write_frame(region, W, H, 1);
    CHECK(fb_read(screen, bitmap, W, H, W * 4, WHOLE, false, &w, &h) == FB_COPIED);
    CHECK(fb_read(snapshot, bitmap, W, H, W * 4, WHOLE, false, &w, &h) == FB_COPIED);
    fb_reader_close(screen);
    fb_reader_close(snapshot);
    free(memory);
}

static void a_wrong_sized_bitmap_is_told_the_frames_size(void) {
    void *memory;
    fb_region *region = region_for(W, H, &memory);
    fb_reader *reader = fb_reader_open(region);
    write_frame(region, W - 1, H, 3);
    uint8_t bitmap[W * H * 4] = {0};
    unsigned w = 0, h = 0;
    CHECK(fb_read(reader, bitmap, W, H, W * 4, WHOLE, false, &w, &h) == FB_WRONG_SIZE);
    CHECK(w == W - 1 && h == H);
    CHECK(bitmap[0] == 0);
    fb_reader_close(reader);
    free(memory);
}

// Each pixel's four bytes its number in the frame, row by row.
static void write_numbered_frame(fb_region *region, unsigned w, unsigned h) {
    uint8_t *out = fb_begin_write(region, w, h);
    CHECK(out != NULL);
    for (size_t i = 0; i < (size_t)w * h; i++) memset(out + i * 4, (int)i, 4);
    fb_end_write(region, FB_SCREEN_UNKNOWN);
}

static void a_cropped_read_copies_the_inside_and_tells_its_size(void) {
    enum { FW = 6, FH = 5, CW = 3, CH = 2, STRIDE = CW * 4 + 4 };
    void *memory;
    fb_region *region = region_for(FW, FH, &memory);
    fb_reader *reader = fb_reader_open(region);
    write_numbered_frame(region, FW, FH);
    const fb_crop crop = {FB_CROP_EDGES, 1, 2, 2, 1};
    uint8_t bitmap[CH * STRIDE];
    unsigned w = 0, h = 0;
    CHECK(fb_read(reader, bitmap, FW, FH, FW * 4, crop, false, &w, &h) == FB_WRONG_SIZE);
    CHECK(w == CW && h == CH);
    memset(bitmap, 0xEE, sizeof bitmap);
    CHECK(fb_read(reader, bitmap, CW, CH, STRIDE, crop, false, &w, &h) == FB_COPIED);
    CHECK(w == CW && h == CH);
    for (unsigned y = 0; y < CH; y++) {
        for (unsigned x = 0; x < CW; x++) CHECK(bitmap[y * STRIDE + x * 4] == (2 + y) * FW + 1 + x);
        CHECK(bitmap[y * STRIDE + CW * 4] == 0xEE);
    }
    fb_reader_close(reader);
    free(memory);
}

static void a_crop_that_would_leave_nothing_is_left_off(void) {
    void *memory;
    fb_region *region = region_for(W, H, &memory);
    fb_reader *reader = fb_reader_open(region);
    write_numbered_frame(region, W, H);
    uint8_t bitmap[W * H * 4];
    unsigned w = 0, h = 0;
    CHECK(fb_read(reader, bitmap, W, H, W * 4, (fb_crop){FB_CROP_EDGES, W / 2, 0, W / 2, 0}, false, &w, &h) == FB_COPIED);
    CHECK(w == W && h == H && bitmap[0] == 0 && bitmap[sizeof bitmap - 1] == W * H - 1);
    CHECK(fb_read(reader, bitmap, W, H, W * 4, (fb_crop){FB_CROP_EDGES, W / 2, 0, W / 2, 0}, false, &w, &h) == FB_NO_NEW_FRAME);
    fb_reader_close(reader);
    free(memory);
}

// The border shown or hidden while the core is paused: the frame it left
// is read again, cropped the new way, with no new frame from the core.
static void a_frame_is_new_again_to_a_reader_with_another_crop(void) {
    void *memory;
    fb_region *region = region_for(W, H, &memory);
    fb_reader *reader = fb_reader_open(region);
    write_numbered_frame(region, W, H);
    const fb_crop crop = {FB_CROP_EDGES, 1, 0, 1, 0};
    uint8_t bitmap[W * H * 4];
    unsigned w = 0, h = 0;
    CHECK(fb_read(reader, bitmap, W, H, W * 4, WHOLE, false, &w, &h) == FB_COPIED);
    CHECK(fb_read(reader, bitmap, W, H, W * 4, crop, false, &w, &h) == FB_WRONG_SIZE);
    CHECK(w == W - 2 && h == H);
    CHECK(fb_read(reader, bitmap, W - 2, H, W * 4, crop, false, &w, &h) == FB_COPIED);
    CHECK(bitmap[0] == 1);
    CHECK(fb_read(reader, bitmap, W - 2, H, W * 4, crop, false, &w, &h) == FB_NO_NEW_FRAME);
    CHECK(fb_read(reader, bitmap, W, H, W * 4, WHOLE, false, &w, &h) == FB_COPIED);
    CHECK(bitmap[0] == 0);
    fb_reader_close(reader);
    free(memory);
}

static void a_frame_bigger_than_the_region_is_refused(void) {
    void *memory;
    fb_region *region = region_for(W, H, &memory);
    CHECK(fb_begin_write(region, W + 1, H) == NULL);
    CHECK(fb_begin_write(region, W, H + 1) == NULL);
    free(memory);
}

// The writer dies inside a frame (its process crashed): readers say busy,
// leave the bitmap alone, and don't wait.
static void a_frame_being_written_is_busy_and_the_bitmap_untouched(void) {
    void *memory;
    fb_region *region = region_for(W, H, &memory);
    fb_reader *reader = fb_reader_open(region);
    write_frame(region, W, H, 1);
    uint8_t *out = fb_begin_write(region, W, H);
    memset(out, 2, W * H * 4);
    uint8_t bitmap[W * H * 4] = {0};
    unsigned w, h;
    CHECK(fb_read(reader, bitmap, W, H, W * 4, WHOLE, true, &w, &h) == FB_BUSY);
    CHECK(bitmap[0] == 0);
    fb_end_write(region, FB_SCREEN_UNKNOWN);
    CHECK(fb_read(reader, bitmap, W, H, W * 4, WHOLE, false, &w, &h) == FB_COPIED);
    CHECK(bitmap[0] == 2);
    fb_reader_close(reader);
    free(memory);
}

// ---- a writer and a reader together: never a torn frame ----

// A frame as big as a real core's, so a copy takes long enough to be caught.
// Between frames the writer rests, as a core does while it emulates, so
// the reader finds whole frames as well as ones being written.
enum { BIG_W = 384, BIG_H = 272, FRAMES = 2000, REST_NS = 200000 };

static fb_region *shared;
static atomic_bool writing;

static void *writer(void *unused) {
    (void)unused;
    for (unsigned n = 1; n <= FRAMES; n++) {
        uint8_t *out = fb_begin_write(shared, BIG_W, BIG_H);
        for (size_t i = 0; i < (size_t)BIG_W * BIG_H * 4; i++) out[i] = (uint8_t)n;
        fb_end_write(shared, FB_SCREEN_UNKNOWN);
        nanosleep(&(struct timespec){0, REST_NS}, NULL);
    }
    atomic_store(&writing, false);
    return NULL;
}

static void a_reader_never_sees_a_torn_frame(void) {
    void *memory;
    shared = region_for(BIG_W, BIG_H, &memory);
    fb_reader *reader = fb_reader_open(shared);
    static uint8_t bitmap[BIG_W * BIG_H * 4];
    atomic_store(&writing, true);
    pthread_t thread;
    CHECK(pthread_create(&thread, NULL, writer, NULL) == 0);
    unsigned copied = 0, busy = 0;
    while (atomic_load(&writing)) {
        unsigned w, h;
        fb_read_result r = fb_read(reader, bitmap, BIG_W, BIG_H, BIG_W * 4, WHOLE, false, &w, &h);
        if (r == FB_BUSY) busy++;
        if (r != FB_COPIED) continue;
        copied++;
        for (size_t i = 1; i < sizeof bitmap; i++) CHECK(bitmap[i] == bitmap[0]);
    }
    pthread_join(thread, NULL);
    // The test only means something if the two really did run together.
    CHECK(copied > 10);
    CHECK(busy > 0);
    fb_reader_close(reader);
    free(memory);
}

// A frame cut to its screen: the one written with it (fb_end_write), each
// frame its own; the whole frame when its screen isn't known, or doesn't fit.
static void a_frame_is_cut_to_its_own_screen(void) {
    enum { FW = 6, FH = 4 };
    void *memory;
    fb_region *region = region_for(FW, FH, &memory);
    fb_reader *reader = fb_reader_open(region);
    const fb_crop to_screen = {FB_CROP_TO_SCREEN, 0, 0, 0, 0};
    uint8_t bitmap[FW * FH * 4];
    unsigned w = 0, h = 0;

    uint8_t *out = fb_begin_write(region, FW, FH);
    for (unsigned i = 0; i < FW * FH; i++) memset(out + i * 4, (uint8_t)i, 4);  // each pixel its index
    fb_end_write(region, (fb_screen){.known = true, .x = 1, .y = 1, .width = 4, .height = 2});
    CHECK(fb_read(reader, bitmap, 4, 2, 4 * 4, to_screen, false, &w, &h) == FB_COPIED);
    CHECK(w == 4 && h == 2);
    CHECK(bitmap[0] == 1 * FW + 1);            // the screen's top left: pixel (1, 1)
    CHECK(bitmap[(1 * 4 + 3) * 4] == 2 * FW + 4);  // its bottom right: pixel (4, 2)

    write_frame(region, FW, FH, 9);  // a frame whose screen isn't known: whole
    CHECK(fb_read(reader, bitmap, FW, FH, FW * 4, to_screen, false, &w, &h) == FB_COPIED);
    CHECK(w == FW && h == FH);

    out = fb_begin_write(region, FW, FH);
    fb_end_write(region, (fb_screen){.known = true, .x = 4, .y = 0, .width = 4, .height = 4});  // past the frame's edge
    CHECK(fb_read(reader, bitmap, FW, FH, FW * 4, to_screen, false, &w, &h) == FB_COPIED);
    CHECK(w == FW && h == FH);
    (void)out;

    fb_reader_close(reader);
    free(memory);
}

typedef struct {
    const char *name;
    void (*run)(void);
} test_case;

#define CASE(f) {#f, f}
static void the_lights_are_read_as_last_set_whatever_the_frame(void) {
    void *memory;
    fb_region *region = region_for(W, H, &memory);
    fb_reader *reader = fb_reader_open(fb_attach(memory, fb_region_size(W, H)));
    CHECK(fb_lights(reader) == 0);
    fb_set_lights(region, 1u << 2 | 1u << 1);
    CHECK(fb_lights(reader) == (1u << 2 | 1u << 1));
    CHECK(fb_begin_write(region, W, H) != NULL);  // a frame half written doesn't hide them
    fb_set_lights(region, 1u << 2);
    CHECK(fb_lights(reader) == 1u << 2);
    fb_end_write(region, FB_SCREEN_UNKNOWN);
    fb_reader_close(reader);
    free(memory);
}

static void each_drives_head_is_read_as_last_set_and_none_is_known_before(void) {
    void *memory;
    fb_region *region = region_for(W, H, &memory);
    fb_reader *reader = fb_reader_open(fb_attach(memory, fb_region_size(W, H)));
    for (unsigned drive = 1; drive <= FB_DRIVES; drive++) CHECK(!fb_head_of(reader, drive).known);

    fb_set_head(region, 1, (fb_head){.known = true, .track = 18, .side = -1});  // a one-sided drive
    fb_set_head(region, 2, (fb_head){.known = true, .track = 79, .side = 1});   // a two-sided one
    fb_head one = fb_head_of(reader, 1), two = fb_head_of(reader, 2);
    CHECK(one.known && one.track == 18 && one.side == -1);
    CHECK(two.known && two.track == 79 && two.side == 1);
    fb_set_head(region, 2, (fb_head){.known = true, .track = 0, .side = 0});
    two = fb_head_of(reader, 2);
    CHECK(two.known && two.track == 0 && two.side == 0);

    fb_set_head(region, 1, (fb_head){.known = false});
    CHECK(!fb_head_of(reader, 1).known);
    fb_set_head(region, FB_DRIVES + 1, (fb_head){.known = true, .track = 5, .side = -1});  // past the last: left out
    CHECK(!fb_head_of(reader, FB_DRIVES + 1).known);
    CHECK(!fb_head_of(reader, 0).known);
    CHECK(fb_lights(reader) == 0);  // the heads leave the lights alone
    fb_reader_close(reader);
    free(memory);
}

static const test_case cases[] = {
    CASE(another_process_finds_the_region_and_nothing_else),
    CASE(a_frame_is_copied_once_unless_forced),
    CASE(each_reader_has_the_frame_once),
    CASE(a_wrong_sized_bitmap_is_told_the_frames_size),
    CASE(a_cropped_read_copies_the_inside_and_tells_its_size),
    CASE(a_crop_that_would_leave_nothing_is_left_off),
    CASE(a_frame_is_new_again_to_a_reader_with_another_crop),
    CASE(a_frame_bigger_than_the_region_is_refused),
    CASE(a_frame_being_written_is_busy_and_the_bitmap_untouched),
    CASE(a_reader_never_sees_a_torn_frame),
    CASE(the_lights_are_read_as_last_set_whatever_the_frame),
    CASE(each_drives_head_is_read_as_last_set_and_none_is_known_before),
    CASE(a_frame_is_cut_to_its_own_screen),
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
