// Pocket6502's extensions to libretro.h: what a core patched for the app
// (tools/patches/<core>/) gives the host beyond libretro's own interfaces.
// The host (lr_host.c) and those cores both include this one file, so the
// two sides can't drift apart. Each extension is an environment call in
// libretro's range for frontends' own (RETRO_ENVIRONMENT_PRIVATE), made by
// the core the way it hands over its disk control: once, in retro_init or
// retro_set_environment. A core that doesn't make it hasn't the extension.
//
// This folder holds only this file: a core's build adds it to its include
// path, and the "libretro.h" below is then the core's own, not the host's.
#pragma once

#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>

#include "libretro.h"

// ---- the tape deck ----
// A machine's cassette deck with its keys, as a player presses them: a core
// with a deck hands its control over with POCKET_ENVIRONMENT_SET_TAPE_CONTROL
// (data: a const struct pocket_tape_control *, copied by the host).

#define POCKET_ENVIRONMENT_SET_TAPE_CONTROL (1 | RETRO_ENVIRONMENT_PRIVATE)

// The deck's keys. STOP lets every other key up; RESET_COUNTER zeroes the counter.
enum pocket_tape_key {
    POCKET_TAPE_STOP = 0,
    POCKET_TAPE_PLAY = 1,
    POCKET_TAPE_FORWARD = 2,
    POCKET_TAPE_REWIND = 3,
    POCKET_TAPE_RESET_COUNTER = 4,
};

// What the deck's doing: the key down, or none; EMPTY with no tape in, when its keys do nothing.
enum pocket_tape_motion {
    POCKET_TAPE_STOPPED = 0,
    POCKET_TAPE_PLAYING = 1,
    POCKET_TAPE_FORWARDING = 2,
    POCKET_TAPE_REWINDING = 3,
    POCKET_TAPE_RECORDING = 4,
    POCKET_TAPE_EMPTY = 5,
};

// Called on the core's thread, between frames, as every other core call.
struct pocket_tape_control {
    // Presses `key` (enum pocket_tape_key); false when the deck has no tape in.
    bool (*press)(unsigned key);
    // What the deck's doing now (enum pocket_tape_motion).
    unsigned (*motion)(void);
    // The deck's counter now, 0 to 999, as the machine's own shows it.
    unsigned (*counter)(void);
    // Puts the cassette recorded in the file at `path` into the deck, taking
    // out any other, as a player would during play: the machine runs on,
    // and no key is pressed. False when the deck can't take it.
    bool (*insert)(const char *path);
    // Takes the cassette out, the deck's keys let up.
    void (*eject)(void);
};

// ---- sectors read as given ----
// A disk drive's sectors read as the frontend says, without changing the
// disk: a start that has the machine's DOS load another file than its own
// start-up file. A core with drives hands this over with
// POCKET_ENVIRONMENT_SET_DISK_READS (data: a const struct
// pocket_disk_reads *, copied by the host).

#define POCKET_ENVIRONMENT_SET_DISK_READS (2 | RETRO_ENVIRONMENT_PRIVATE)

// Called on the core's thread, between frames, as every other core call.
struct pocket_disk_reads {
    // From now until the disk in `drive` (1, the first) is taken out or
    // swapped, a read of its `sector` gives `bytes` (`size` of them, the
    // sector's own size) instead of what the disk holds. The disk isn't
    // changed; a write to the sector ends it, and a reset keeps it. False
    // when the drive has no disk the core can do this with, or the sector
    // isn't on it or isn't that size.
    bool (*read_as)(unsigned drive, unsigned sector, const uint8_t *bytes, size_t size);
};

// ---- the drives' heads ----
// Where each disk drive's head is, for the frontend's drive light: a core
// with drives hands this over with POCKET_ENVIRONMENT_SET_DRIVE_HEADS
// (data: a const struct pocket_drive_heads *, copied by the host).

#define POCKET_ENVIRONMENT_SET_DRIVE_HEADS (3 | RETRO_ENVIRONMENT_PRIVATE)

// Called on the core's thread, between frames, as every other core call.
struct pocket_drive_heads {
    // The track the head of `drive` (1, the first) is on, in the machine's
    // own numbering (a 1541's 1 to 35, an Amiga's cylinders 0 to 79), and
    // the side it reads on a two-sided drive (0 or 1), else -1. False when
    // the core has no such drive.
    bool (*head)(unsigned drive, unsigned *track, int *side);
};

// Where the machine's screen is in the frames the core hands over: the
// picture a program draws, the border round it left out, as the core works
// it out (an Amiga's display window, which each game opens as it likes).
// The frontend crops to it when the border is hidden, so the core always
// hands over its whole frame.
#define POCKET_ENVIRONMENT_SET_SCREEN_WINDOW (4 | RETRO_ENVIRONMENT_PRIVATE)

// Called on the core's thread, between frames, as every other core call.
struct pocket_screen_window {
    // The screen in the frame the last retro_run handed over: its left and
    // top edges and its size, in that frame's pixels. False when the frame
    // says nothing of it (nothing was drawn).
    bool (*window)(unsigned *x, unsigned *y, unsigned *width, unsigned *height);
};
