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
#pragma once

#include <stdint.h>

#define FAKE_WIDTH 16
#define FAKE_HEIGHT 8
// Its pixels are half as wide again as they're tall: its geometry's
// aspect ratio is FAKE_WIDTH * FAKE_PIXEL_ASPECT / FAKE_HEIGHT.
#define FAKE_PIXEL_ASPECT 1.5
#define FAKE_FPS 50.0
#define FAKE_SAMPLE_RATE 44100.0
// Sound frames per video frame, each sample the frame's number.
#define FAKE_SAMPLES_PER_FRAME 882
#define FAKE_PORTS 4
#define FAKE_MAX_KEYS 64
#define FAKE_MAX_DISKS 8
// Its option: FAKE_OPTION, "red" by default, or "green".
#define FAKE_OPTION "fake_colour"
#define FAKE_CRASH "crash"
#define FAKE_DRIVE_LIGHT 1

typedef struct {
    uint16_t code;  // a RETROK_ code
    uint8_t down;
    uint8_t unused;
    uint32_t frame;  // the frame it arrived before
} fake_key;

typedef struct {
    uint32_t frames;                       // retro_run calls
    uint32_t resets;                       // retro_reset calls
    uint32_t port_device[FAKE_PORTS];      // retro_set_controller_port_device's last word
    uint16_t joypad[FAKE_PORTS];           // the buttons read on the last frame (only a JOYPAD port is read)
    char option[16];                       // FAKE_OPTION's value, as last read
    uint32_t n_keys;
    fake_key keys[FAKE_MAX_KEYS];
} fake_ram;
