// A libretro frontend: opens a core library at run time (dlopen), answers
// what it asks for, and keeps its newest frame, its sound and the input it
// reads. Portable C (Linux and Android), so the same host runs in the PC
// tests and on the phone.
//
// One core and one game per process: libretro's callbacks carry no
// context, and cores don't reliably reset between games (vice-libretro
// doesn't start a second game loaded into a running core, and doesn't free
// its machine on retro_deinit). A new game gets a new process.
//
// Threads: everything runs on one emulator thread but lr_key,
// lr_set_joypad, lr_move_mouse and lr_set_mouse_buttons, which may be
// called from any thread. Frames are read from
// their region (frame_buffer.h), not through the host.
#pragma once

#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>

#include "frame_buffer.h"
#include "pocket_libretro.h"

// What a host call did. The bridge turns these into named results.
typedef enum {
    LR_OK = 0,
    LR_NO_CORE,         // the core library couldn't be opened
    LR_NOT_A_CORE,      // it opened, but isn't a libretro core this host speaks to
    LR_UNREADABLE,      // the game's file couldn't be read
    LR_REFUSED,         // the core said no (its log says why)
    LR_ALREADY_LOADED,  // the process has had its one game
    LR_NO_SUCH_DISK,    // a disk index past the game's list
} lr_result;

typedef enum { LR_LOG_DEBUG, LR_LOG_INFO, LR_LOG_WARN, LR_LOG_ERROR } lr_log_level;
typedef void (*lr_log_fn)(lr_log_level level, const char *message);
// Interleaved stereo 16-bit samples, `frames` of them, at lr_sample_rate().
typedef void (*lr_audio_fn)(const int16_t *samples, size_t frames);

// A core option, e.g. "vice_c64_model" = "C64 PAL".
typedef struct {
    const char *key;
    const char *value;
} lr_option;

typedef struct {
    const char *core_path;     // the core library
    const char *system_dir;    // the core's ROMs and data; copied by lr_open
    const char *save_dir;      // what the core writes; copied by lr_open
    lr_log_fn log;             // required
    lr_audio_fn audio;         // may be NULL: sound is dropped
    // The options the machine starts with; copied by lr_open. A core reads
    // its options in retro_init, and some only take effect when the game
    // loads, so these are the place for them (lr_set_options changes them
    // during play).
    const lr_option *options;
    size_t n_options;
} lr_config;

// Opens the core and calls retro_init: LR_OK, LR_NO_CORE or LR_NOT_A_CORE.
lr_result lr_open(const lr_config *config);
// Loads the process's one game: LR_OK, LR_UNREADABLE, LR_REFUSED or
// LR_ALREADY_LOADED.
lr_result lr_load_game(const char *path);
// After lr_load_game: the machine's frame rate and sample rate.
double lr_fps(void);
double lr_sample_rate(void);
// The width over the height of one of the frame's pixels on the machine's
// screen, as the core's geometry says; 1 when it says nothing of its shape.
double lr_pixel_aspect(void);
void lr_run_frame(void);
// A paused machine's picture drawn again, to show a change to it (a core
// option): one frame run with its sound dropped and no keys handed over,
// from the state the machine paused in, which is put back after it, so the
// machine doesn't move on; only the frame drawn stays. That state is saved
// in memory at the pause's first redraw and kept until the machine runs
// again (lr_run_frame), since a core may put a state back only as its next
// frame starts (PUAE does: "Actual restore is deferred until m68k_go()").
// A core that can't save its state moves on by the frame. Not counted in
// lr_frames_run.
void lr_redraw_in_place(void);
// How many frames the core has run (lr_run_frame) since the game loaded.
uint64_t lr_frames_run(void);
// Runs the game's first frame if it hasn't run yet. A core may finish
// starting its game there (vice-libretro resets the machine to autostart
// it), undoing a state loaded before.
void lr_finish_start(void);
// The machine's reset (retro_reset).
void lr_reset(void);
// Changes options the core declared during play, all of them or none; the
// core is told before its next frame, and does what it does with a change
// (vice-libretro plugs in another joystick port device). LR_OK, or
// LR_REFUSED, changing nothing, when a key is one the core never declared.
lr_result lr_set_options(const lr_option *options, size_t n);
void lr_close(void);

// ---- frames: written as RGBA (Android's ARGB_8888 bitmap layout) ----

// After lr_load_game: the bytes a frame region needs for the core's
// biggest frame.
size_t lr_frame_region_size(void);
// Where each frame goes from now on (fb_init'd, lr_frame_region_size
// bytes); until there's one, frames are dropped. The caller owns it; the
// host writes to it until lr_close or the next lr_set_frame_region.
void lr_set_frame_region(fb_region *region);
// The core's lights now, bit n its LED n (RETRO_ENVIRONMENT_GET_LED_INTERFACE),
// as they're also kept beside each frame.
uint32_t lr_lights(void);
// What the host answers a core that asks whether the frontend is
// fast-forwarding (RETRO_ENVIRONMENT_GET_FASTFORWARDING): true while frames
// run back to back, as they do for a load (runner.h), so a core that keeps
// time of its own stops waiting. Emulator thread; false until set.
void lr_set_fast_forwarding(bool on);

// ---- media: the core's disk control (one tray, a list of images) ----

// How many images the game has (a playlist's entries); 0 if the core has
// no disk control.
unsigned lr_disk_count(void);
// The image in the tray, or -1.
int lr_disk_index(void);
// Opens the tray, selects image `index` and closes it: LR_OK,
// LR_NO_SUCH_DISK or LR_REFUSED.
lr_result lr_insert_disk(unsigned index);
// Puts the file at `path` in the tray, as a new image at the list's end, or
// as the image the list already holds for it: LR_OK, LR_UNREADABLE or
// LR_REFUSED (the core can't add images).
lr_result lr_insert_file(const char *path);
// Opens the tray, leaving it empty: LR_OK or LR_REFUSED.
lr_result lr_eject(void);
// The image's label (or "" if the core gives none) into `out`.
void lr_disk_label(unsigned index, char *out, size_t size);

// ---- the tape deck: the core's, when it has one (pocket_libretro.h) ----

// The core handed over a tape deck.
bool lr_has_tape_deck(void);
// Presses the deck's `key`: LR_OK, or LR_REFUSED when the core has no deck
// or no tape in it.
lr_result lr_press_tape_key(enum pocket_tape_key key);
// What the deck's doing and its counter (0 to 999) now; false, setting
// neither, when the core has no deck.
bool lr_tape_deck(enum pocket_tape_motion *motion, unsigned *counter);
// Puts the cassette recorded in the file at `path` into the deck, during
// play: LR_OK, LR_UNREADABLE, or LR_REFUSED when the core has no deck or
// it can't take the file.
lr_result lr_insert_tape(const char *path);
// Takes the cassette out of the deck: LR_OK, or LR_REFUSED with no deck.
lr_result lr_eject_tape(void);

// ---- sectors read as given: the core's, when it can (pocket_libretro.h) ----

// From now until the disk in `drive` (1, the first) changes, its `sector`
// reads as `bytes` (`size`, the sector's own size); the disk isn't changed.
// LR_OK, or LR_REFUSED when the core can't, or not for that drive's disk
// or sector.
lr_result lr_read_sector_as(unsigned drive, unsigned sector, const uint8_t *bytes, size_t size);

// ---- save states ----
// A core may run its machine briefly to make one (vice-libretro does).

size_t lr_state_size(void);
// LR_OK or LR_REFUSED.
lr_result lr_save_state(void *data, size_t size);
lr_result lr_load_state(const void *data, size_t size);

// The machine's RAM (RETRO_MEMORY_SYSTEM_RAM), or NULL; read on the
// emulator thread between frames.
const uint8_t *lr_system_ram(size_t *size);

// Copies `size` bytes from `address` on in the address space named `space`
// ("" for the one without a name) of the core's memory map
// (RETRO_ENVIRONMENT_SET_MEMORY_MAPS) into `out`: LR_OK, or LR_REFUSED
// when a byte isn't in the map. On the emulator thread between frames.
lr_result lr_read_memory(const char *space, size_t address, uint8_t *out, size_t size);

// ---- input ----

// A key (a RETROK_ code) went down or up; delivered before the next frame.
void lr_key(unsigned retrok, bool down);
// The pressed RetroPad buttons of `port` (bit n = RETRO_DEVICE_ID_JOYPAD_n).
void lr_set_joypad(unsigned port, uint16_t buttons);
// Where `port`'s RetroPad's analog `stick` (RETRO_DEVICE_INDEX_ANALOG_LEFT
// or _RIGHT) is held, across and down, each -32768 to 32767.
void lr_set_analog(unsigned port, unsigned stick, int16_t x, int16_t y);

// The machine's one mouse (RETRO_DEVICE_MOUSE, on port 0). Moves add up
// until the core's next input poll, which gives it them as that frame's.
void lr_move_mouse(int dx, int dy);
// The mouse buttons held: LR_MOUSE_ bits. A button pressed and let go
// between two polls is held for the frame after, so a quick tap clicks.
void lr_set_mouse_buttons(unsigned held);
#define LR_MOUSE_LEFT 1u
#define LR_MOUSE_RIGHT 2u
#define LR_MOUSE_MIDDLE 4u
