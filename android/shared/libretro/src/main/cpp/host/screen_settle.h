// The screen a frame is cropped to when the border is hidden, from where the
// core reports its screen frame by frame (pocket_libretro.h's screen window).
// A game's window can change a line from one frame to the next (a line more
// drawn, a raster effect), and a picture that jumped in size with it would
// shake: a new screen is taken only once it has held for SCREEN_SETTLE_FRAMES
// frames in a row. The first one known is taken at once; a frame that says
// nothing changes nothing.
#pragma once

#include "frame_buffer.h"

// Half a second of a PAL machine's frames.
#define SCREEN_SETTLE_FRAMES 25

// Zeroed, it's where a game starts: no screen known yet.
typedef struct {
    fb_screen settled;    // the screen frames are cropped to
    fb_screen candidate;  // a different one seen lately
    unsigned held;        // frames in a row `candidate` was seen
} screen_settle;

// The screen to crop a frame to after the core reported `seen` for it.
fb_screen screen_settle_next(screen_settle *settle, fb_screen seen);
