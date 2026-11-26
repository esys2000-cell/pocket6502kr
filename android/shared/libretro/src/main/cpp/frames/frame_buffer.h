// One frame in memory both processes map (SHARED_MODULES_DESIGN.md 9.10):
// the engine process's host writes each frame into it, the app's process
// copies the newest into its bitmap. Nothing here knows who made the memory
// (ASharedMemory on the phone, ordinary memory in the PC tests).
//
// A sequence count guards the frame: odd while the writer is in it, even
// once it's whole. A reader copies the frame into a buffer of its own
// first, and only if the count didn't move meanwhile does it go on to the
// bitmap; otherwise it's FB_BUSY and the reader tries on its next vsync.
// So a bitmap never gets a torn frame, and the writer never waits. One
// writer, any number of readers (each with its own fb_reader).
//
// Beside the frame, the machine's lights (a drive's, a tape's): a word of
// bits, bit n the core's LED n; and where each drive's head is. Each is
// written and read whole, with no count.
#pragma once

#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>

typedef struct fb_region fb_region;

// The bytes a region needs for frames up to `max_width` x `max_height`.
size_t fb_region_size(unsigned max_width, unsigned max_height);
// Makes `memory` (`size` bytes, from fb_region_size) an empty region.
fb_region *fb_init(void *memory, size_t size);
// `memory` as a region another process made with fb_init; NULL if it isn't one.
fb_region *fb_attach(void *memory, size_t size);

// ---- the writer ----

// Where the machine's screen is in a frame: the picture a program draws, the
// border round it left out, in the frame's pixels, as the core reports it
// (pocket_libretro.h's screen window); not `known` when it doesn't.
typedef struct {
    bool known;
    unsigned x, y, width, height;
} fb_screen;

#define FB_SCREEN_UNKNOWN ((fb_screen){.known = false})

// Where to put a `width` x `height` RGBA frame (`width` * 4 bytes a row),
// or NULL if it's bigger than the region holds. Every fb_begin_write that
// isn't NULL is followed by an fb_end_write.
uint8_t *fb_begin_write(fb_region *region, unsigned width, unsigned height);
// The frame begun is whole, its machine's screen at `screen`: readers may
// copy it, cropped to that screen if they ask.
void fb_end_write(fb_region *region, fb_screen screen);
// The lights now on, bit n for LED n.
void fb_set_lights(fb_region *region, uint32_t lights);

// The drives whose heads a region keeps: 1 to FB_DRIVES.
#define FB_DRIVES 4

// Where a drive's head is: its track, and its side on a two-sided drive
// (0 or 1), else -1. Not `known` for a drive the core doesn't report.
typedef struct {
    bool known;
    unsigned track;
    int side;
} fb_head;

// Where `drive`'s head is now; a drive past FB_DRIVES is left out.
void fb_set_head(fb_region *region, unsigned drive, fb_head head);

// ---- readers ----

typedef struct fb_reader fb_reader;

// A reader of `region`, with a buffer as big as the region's frames; NULL
// if there's no memory for one.
fb_reader *fb_reader_open(const fb_region *region);
void fb_reader_close(fb_reader *reader);

// What a read leaves off the frame: a core's border, hidden.
typedef enum {
    FB_CROP_EDGES,      // `left`, `top`, `right` and `bottom` off each edge
    FB_CROP_TO_SCREEN,  // all but the frame's own screen (fb_end_write's); nothing when it isn't known
} fb_crop_kind;

typedef struct {
    fb_crop_kind kind;
    unsigned left, top, right, bottom;
} fb_crop;

typedef enum {
    FB_COPIED,        // the newest frame is in `dst`
    FB_NO_NEW_FRAME,  // nothing since the last copy (or no frame yet)
    FB_WRONG_SIZE,    // the newest frame, cropped, isn't `width` x `height`
    FB_BUSY,          // the writer was in it (or died in it): try again next time
} fb_read_result;

// Copies the newest frame, less `crop`, into `dst` (`width` x `height`,
// `stride` bytes a row) if this reader hasn't had it with that crop yet, or
// even if it has when `force`. A crop that would leave nothing of the frame
// is left off.
// `dst` is only written on FB_COPIED. On FB_COPIED and FB_WRONG_SIZE,
// `*frame_width` x `*frame_height` is the cropped frame's size. Never waits.
fb_read_result fb_read(fb_reader *reader, uint8_t *dst, unsigned width, unsigned height, size_t stride, fb_crop crop,
                       bool force, unsigned *frame_width, unsigned *frame_height);
// The lights the writer last set; none before it set any.
uint32_t fb_lights(const fb_reader *reader);
// Where `drive`'s head last was; not known before the writer set it, or past FB_DRIVES.
fb_head fb_head_of(const fb_reader *reader, unsigned drive);
