// A pretend libretro core for the host's tests. It keeps what it's been
// given in its RAM (RETRO_MEMORY_SYSTEM_RAM), which a test reads through
// lr_system_ram, and it is that RAM which a save state holds.
//
// Its game is a text file, one disk image's name per line; a first line of
// "refuse" makes it refuse the game. Inserting a file named FAKE_CRASH
// crashes it, as a real core's bug would. Its drive light, LED
// FAKE_DRIVE_LIGHT, is on while the tray is shut, set each frame it changes.
// As vice-libretro does, it finishes starting a game in its first frame,
// which counts frames from 0 again.
//
// It has a tape deck (pocket_libretro.h), with a tape in when its game
// lists FAKE_TAPE, or once one is put in during play (any file): its counter moves FAKE_TAPE_PLAY_STEP a frame playing,
// FAKE_TAPE_WIND_STEP winding, and rewinding stops it at 0.
//
// Its drive's head (pocket_libretro.h) is on track FAKE_HEAD_TRACK(frame)
// while the tray is shut, the frame's number as in its RAM; a one-sided
// drive, drive 1 only.
//
// Its drive reads a sector as given (pocket_libretro.h): its disks have
// FAKE_SECTORS of FAKE_SECTOR_SIZE bytes, drive 1 only, while the tray is
// shut; the last one given is in its RAM.
//
// Its memory map (SET_MEMORY_MAPS) has three address spaces: "IO", the
// FAKE_IO_SIZE bytes FAKE_IO_BYTE from FAKE_IO_START; "MIR", whose
// FAKE_MIRROR_SIZE bytes FAKE_MIRROR_BYTE are at FAKE_MIRROR_START and
// again every FAKE_MIRROR_SIZE bytes up to FAKE_MIRROR_END, as a chip
// with its top address lines not wired is; and "DIS", the same bytes from
// FAKE_DISCONNECTED_START with an address line disconnected in between.
#pragma once

#include <stdint.h>

#define FAKE_WIDTH 16
#define FAKE_HEIGHT 8
// Its pixels are half as wide again as they're tall: its geometry's
// aspect ratio is FAKE_WIDTH * FAKE_PIXEL_ASPECT / FAKE_HEIGHT.
#define FAKE_PIXEL_ASPECT 1.5
#define FAKE_FPS 50.0
#define FAKE_TRACKS 40
#define FAKE_HEAD_TRACK(frame) ((frame) % FAKE_TRACKS)
#define FAKE_SAMPLE_RATE 44100.0
// Sound frames per video frame, each sample the frame's number.
#define FAKE_SAMPLES_PER_FRAME 882
#define FAKE_PORTS 4
// The ports it reads a mouse on, as vice-libretro reads one per joystick port.
#define FAKE_MOUSE_PORTS 2
#define FAKE_MAX_KEYS 64
#define FAKE_MAX_DISKS 8
// Its option: FAKE_OPTION, "red" by default, or "green".
#define FAKE_OPTION "fake_colour"
#define FAKE_CRASH "crash"
#define FAKE_DRIVE_LIGHT 1
#define FAKE_TAPE "tape"
#define FAKE_TAPE_PLAY_STEP 1
#define FAKE_TAPE_WIND_STEP 5
#define FAKE_SECTORS 720
#define FAKE_SECTOR_SIZE 128
#define FAKE_IO_START 0xd000
#define FAKE_IO_SIZE 0x10
#define FAKE_IO_BYTE(i) ((uint8_t)(0x40 + (i)))
#define FAKE_MIRROR_START 0x8000
#define FAKE_MIRROR_END 0xbfff
#define FAKE_MIRROR_SIZE 0x100
#define FAKE_MIRROR_BYTE(i) ((uint8_t)(0xff - (i)))
#define FAKE_DISCONNECTED_START 0x4000

typedef struct {
    uint16_t code;  // a RETROK_ code
    uint8_t down;
    uint8_t unused;
    uint32_t frame;  // the frame it arrived before
} fake_key;

// FakeCore.Ram (testFixtures) reads this by offset: add fields only at the end.
typedef struct {
    uint32_t frames;                       // retro_run calls
    uint32_t resets;                       // retro_reset calls
    uint32_t port_device[FAKE_PORTS];      // retro_set_controller_port_device's last word
    uint16_t joypad[FAKE_PORTS];           // the buttons read on the last frame (only a JOYPAD port is read)
    char option[16];                       // FAKE_OPTION's value, as last read
    uint32_t n_keys;
    fake_key keys[FAKE_MAX_KEYS];
    int16_t mouse_x[FAKE_MOUSE_PORTS];     // the mouse's move read on the last frame, on ports 0 and 1
    int16_t mouse_y[FAKE_MOUSE_PORTS];
    uint8_t mouse_buttons[FAKE_MOUSE_PORTS];  // and its buttons: bit 0 left, 1 right, 2 middle
    int32_t mouse_x_all[FAKE_MOUSE_PORTS];    // every move read since the game loaded
    int32_t mouse_y_all[FAKE_MOUSE_PORTS];
    int16_t analog[FAKE_PORTS][2][2];      // each stick's position read on the last frame, [port][stick][x, y] (only a JOYPAD port is read)
    char system_dir[128];                  // the system folder, read as the game loaded through the pointer retro_init was given
    uint32_t sector_read_as;               // the last sector its drive was given to read as given, or 0
    uint8_t sector_bytes[FAKE_SECTOR_SIZE];  // and what it reads as
    uint32_t frames_fast_forwarded;        // frames on which the frontend said it was fast-forwarding (GET_FASTFORWARDING)
} fake_ram;
// Where FakeCore.Ram reads frames_fast_forwarded (fake_core.c checks it).
#define FAKE_RAM_FAST_FORWARDED 884
