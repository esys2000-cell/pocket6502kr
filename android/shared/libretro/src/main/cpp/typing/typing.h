// Typing text into a libretro core (behind PastePort): each of the
// keyboard's bytes becomes the key the family's table gives it, held for a
// few frames, since a machine that scans its keyboard once a frame misses a
// key pressed and let go between two frames.
//
// A stroke's modifier (SHIFT, say) goes down a frame before its key and up
// a frame after it: a core may hand a frame's key changes to its machine in
// RETROK order (vice-libretro does), so a key and its modifier in the same
// frame can reach the machine key first, unmodified.
//
// Threads: typing_step on the emulator thread; the rest from any thread.
#pragma once

#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>

// The keys for one of the keyboard's bytes: `key` (a RETROK code, 0 if the
// machine can't type it) with `modifier` (a RETROK code, or 0) held around it.
typedef struct {
    uint16_t key;
    uint16_t modifier;
} typing_stroke;

#define TYPING_TABLE_SIZE 256

// Where typing's keys go (lr_key in the engine).
typedef void (*typing_key_fn)(unsigned key, bool down);

// The family's table, a stroke for each byte, and where keys go; copied.
// Before anything else.
void typing_init(const typing_stroke table[TYPING_TABLE_SIZE], typing_key_fn press);
// Types `keys` in place of anything still to type; a stroke under way
// finishes first. The count taken, or -1 if there's no memory for them.
int typing_start(const uint8_t *keys, size_t count);
// Stops typing; a key that's down is let go on the next steps.
void typing_cancel(void);
// The keys not yet typed (the one under way among them), or -1 when typing
// has finished or was never started.
int typing_remaining(void);
// Moves typing on by one frame: call before each lr_run_frame.
void typing_step(void);
// Lets go of the table and anything queued (the engine's close).
void typing_close(void);
