// The keyboard's keys on their way to a libretro core (behind KeyboardPort):
// pressed and let go from any thread, handed on (lr_key in the engine) on
// the emulator thread, a frame at a time.
//
// A key's code may carry a modifier to hold with it (the C64's "!" is SHIFT
// and 1): key | modifier << 16, as KeyStroke.code makes it. The modifier goes
// down a frame before its key and up a frame after it, as typing's do
// (typing.h says why). A key held twice over (SHIFT on the screen, and a
// stroke's SHIFT) goes up when the last of them lets go. A key stays down,
// and up, for a few frames at least (strokes.c says why), however quickly
// it was pressed and let go; the changes behind it wait.
//
// Threads: strokes_step on the emulator thread; the rest from any thread.
#pragma once

#include <stdbool.h>
#include <stdint.h>

// Where the keys go (lr_key in the engine).
typedef void (*strokes_key_fn)(unsigned key, bool down);

// Before anything else.
void strokes_init(strokes_key_fn press);
// A key's code going down or up.
void strokes_key(uint32_t code, bool down);
// Hands on what's due this frame: call before each lr_run_frame.
void strokes_step(void);
// Drops anything still to hand on, and forgets what's held (the engine's close).
void strokes_close(void);
