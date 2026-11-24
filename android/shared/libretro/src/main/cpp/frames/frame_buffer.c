#include "frame_buffer.h"

#include <stdatomic.h>
#include <stddef.h>
#include <stdlib.h>
#include <string.h>

// The count lives in memory two processes map: only a lock-free atomic
// works across them.
_Static_assert(ATOMIC_INT_LOCK_FREE == 2, "the frame's count must be lock-free");

#define MAGIC 0x31424650u  // "PFB1"

struct fb_region {
    uint32_t magic;
    uint32_t capacity;  // the pixels' bytes
    _Atomic uint32_t seq;
    _Atomic uint32_t width;
    _Atomic uint32_t height;
    _Atomic uint32_t lights;
    _Atomic uint32_t heads[FB_DRIVES];  // each as packed by pack_head; 0, not known
    uint8_t reserved[40 - 4 * FB_DRIVES];
    uint8_t pixels[];  // RGBA, width * 4 bytes a row
};
// The pixels start on a cache line of their own, whatever the memory's
// alignment beyond the 4 bytes the counts need.
_Static_assert(offsetof(struct fb_region, pixels) == 64, "the header is one cache line");

struct fb_reader {
    const fb_region *region;
    uint8_t *copy;
    uint32_t seen;
    fb_crop seen_crop;  // the crop `seen` was copied with
};

static bool same_crop(fb_crop a, fb_crop b) {
    return a.left == b.left && a.top == b.top && a.right == b.right && a.bottom == b.bottom;
}

size_t fb_region_size(unsigned max_width, unsigned max_height) {
    return sizeof(fb_region) + (size_t)max_width * max_height * 4;
}

fb_region *fb_init(void *memory, size_t size) {
    if (!memory || size < sizeof(fb_region) || size - sizeof(fb_region) > UINT32_MAX) return NULL;
    fb_region *region = memory;
    region->magic = MAGIC;
    region->capacity = (uint32_t)(size - sizeof(fb_region));
    atomic_init(&region->seq, 0);
    atomic_init(&region->width, 0);
    atomic_init(&region->height, 0);
    atomic_init(&region->lights, 0);
    for (unsigned drive = 0; drive < FB_DRIVES; drive++) atomic_init(&region->heads[drive], 0);
    return region;
}

fb_region *fb_attach(void *memory, size_t size) {
    if (!memory || size < sizeof(fb_region)) return NULL;
    fb_region *region = memory;
    if (region->magic != MAGIC || region->capacity > size - sizeof(fb_region)) return NULL;
    return region;
}

// ---- the writer ----

uint8_t *fb_begin_write(fb_region *region, unsigned width, unsigned height) {
    if ((size_t)width * height * 4 > region->capacity) return NULL;
    uint32_t seq = atomic_load_explicit(&region->seq, memory_order_relaxed);
    atomic_store_explicit(&region->seq, seq + 1, memory_order_relaxed);
    // The odd count is seen before anything written after it.
    atomic_thread_fence(memory_order_release);
    atomic_store_explicit(&region->width, width, memory_order_relaxed);
    atomic_store_explicit(&region->height, height, memory_order_relaxed);
    return region->pixels;
}

void fb_end_write(fb_region *region) {
    uint32_t seq = atomic_load_explicit(&region->seq, memory_order_relaxed);
    atomic_store_explicit(&region->seq, seq + 1, memory_order_release);
}

void fb_set_lights(fb_region *region, uint32_t lights) {
    atomic_store_explicit(&region->lights, lights, memory_order_relaxed);
}

// A head in one word, so it's read whole: bit 31 known, bits 8 to 9 the
// side plus one (0, a one-sided drive), bits 0 to 7 the track.
#define HEAD_KNOWN 0x80000000u

static uint32_t pack_head(fb_head head) {
    if (!head.known) return 0;
    uint32_t side = head.side < 0 ? 0 : (uint32_t)(head.side & 1) + 1;
    return HEAD_KNOWN | side << 8 | (head.track & 0xFF);
}

static fb_head unpack_head(uint32_t word) {
    if (!(word & HEAD_KNOWN)) return (fb_head){.known = false, .track = 0, .side = -1};
    uint32_t side = word >> 8 & 3;
    return (fb_head){.known = true, .track = word & 0xFF, .side = side == 0 ? -1 : (int)side - 1};
}

void fb_set_head(fb_region *region, unsigned drive, fb_head head) {
    if (drive < 1 || drive > FB_DRIVES) return;
    atomic_store_explicit(&region->heads[drive - 1], pack_head(head), memory_order_relaxed);
}

// ---- readers ----

fb_reader *fb_reader_open(const fb_region *region) {
    fb_reader *reader = calloc(1, sizeof *reader);
    if (!reader) return NULL;
    reader->copy = malloc(region->capacity ? region->capacity : 1);
    if (!reader->copy) {
        free(reader);
        return NULL;
    }
    reader->region = region;
    return reader;
}

void fb_reader_close(fb_reader *reader) {
    if (!reader) return;
    free(reader->copy);
    free(reader);
}

fb_read_result fb_read(fb_reader *reader, uint8_t *dst, unsigned width, unsigned height, size_t stride, fb_crop crop,
                       bool force, unsigned *frame_width, unsigned *frame_height) {
    const fb_region *region = reader->region;
    uint32_t before = atomic_load_explicit(&region->seq, memory_order_acquire);
    if (before == 0) return FB_NO_NEW_FRAME;
    if (before & 1) return FB_BUSY;
    if (!force && before == reader->seen && same_crop(crop, reader->seen_crop)) return FB_NO_NEW_FRAME;

    unsigned w = atomic_load_explicit(&region->width, memory_order_relaxed);
    unsigned h = atomic_load_explicit(&region->height, memory_order_relaxed);
    size_t bytes = (size_t)w * h * 4;
    bool crop_fits = (size_t)crop.left + crop.right < w && (size_t)crop.top + crop.bottom < h;
    fb_crop used = crop_fits ? crop : (fb_crop){0, 0, 0, 0};
    unsigned shown_w = w - used.left - used.right;
    unsigned shown_h = h - used.top - used.bottom;
    bool fits = shown_w == width && shown_h == height && bytes <= region->capacity;
    if (fits) memcpy(reader->copy, region->pixels, bytes);
    // Everything read above is read before the count is looked at again.
    atomic_thread_fence(memory_order_acquire);
    uint32_t after = atomic_load_explicit(&region->seq, memory_order_relaxed);
    if (after != before) return FB_BUSY;
    *frame_width = shown_w;
    *frame_height = shown_h;
    if (!fits) return FB_WRONG_SIZE;

    const uint8_t *shown = reader->copy + ((size_t)used.top * w + used.left) * 4;
    for (unsigned y = 0; y < shown_h; y++) {
        memcpy(dst + y * stride, shown + (size_t)y * w * 4, (size_t)shown_w * 4);
    }
    reader->seen = before;
    reader->seen_crop = crop;
    return FB_COPIED;
}

uint32_t fb_lights(const fb_reader *reader) {
    return atomic_load_explicit(&reader->region->lights, memory_order_relaxed);
}

fb_head fb_head_of(const fb_reader *reader, unsigned drive) {
    if (drive < 1 || drive > FB_DRIVES) return unpack_head(0);
    return unpack_head(atomic_load_explicit(&reader->region->heads[drive - 1], memory_order_relaxed));
}
