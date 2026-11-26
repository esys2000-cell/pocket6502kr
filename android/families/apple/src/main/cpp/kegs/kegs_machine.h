// What Pocket6502 (and the KEGS test app) need on top of the KEGS core, kept out of the
// JNI file so the PC tests (kegs_input_test, kegs_relaunch) run the same
// code. All functions marked "emulator thread" must be called from the one
// thread that runs KEGS; the input functions can be called from any thread.

#ifndef KEGS_MACHINE_H
#define KEGS_MACHINE_H

#include <stdint.h>

// One frame of emulation: run_16ms() without its sleep. Applies queued
// input first. Emulator thread. Returns KEGS's error code (0 = fine).
int kegs_machine_frame(void);

// The frame the app shows, [w] x [h]: with [border], KEGS's whole picture
// (the kimage's a2_width x a2_height, X_A2_WINDOW_WIDTH x X_A2_WINDOW_HEIGHT);
// without it, only the 640x400 screen inside (A2_WINDOW_WIDTH x
// A2_WINDOW_HEIGHT), so it fills the app's picture.
void kegs_machine_frame_size(int border, int *w, int *h);

// That frame, from the picture KEGS drew, into [dst], every pixel opaque.
// Lines in the Apple II modes (text, lo-res, hi-res) are moved
// KEGS_APPLE_II_SHIFT pixels right: KEGS draws their 560 pixels at its
// 32-pixel left border, leaving 112 on the right (video.c), where a real
// IIgs shows even borders; the 40 pixels each side of them are the
// border's colour, with or without [border]. Super hi-res lines, 640 wide,
// are as drawn. Under KEGS's lock (the emulator thread, or while it waits).
#define KEGS_APPLE_II_SHIFT 40
void kegs_machine_copy_frame(uint32_t *dst, int border);

// Call once after kegs_init(): settings this app needs. KEGS swaps Command
// and Option on Linux/Windows for PC keyboards; our key table already puts
// Open Apple (Command) on Left Alt, so the swap is turned off. Emulator thread.
// (kegs_machine_start does this; only the KEGS test app calls it itself.)
void kegs_machine_started(void);

// Start KEGS, once per process, the way Pocket6502 does on the phone (the
// PC tests call this too, so they test the same start):
// - config.kegs at [cfg_path], written with no disks and the battery RAM
//   kept (kegs_machine_write_start_config); KEGS rewrites it later
// - ROM [rom], sound on (android_sound_driver.c buffers it)
// - no status lines: the frame is the 704x462 screen and border
//   (X_A2_WINDOW_WIDTH x X_A2_WINDOW_HEIGHT)
// - pixels R, G, B, A in memory (Android's ARGB_8888 bitmap)
// - the Apple II colours set up (text, lo-res and hi-res are black without)
// Then start a machine with kegs_machine_new. Emulator thread. Returns 0,
// or 1 (can't write config.kegs), 2 (bad arguments), 3 (kegs_init failed).
int kegs_machine_start(const char *cfg_path, const char *rom);

// Start a new machine in the running KEGS, like switching a real IIgs off
// and on: eject all disks, load [rom], fresh RAM, insert [disk] (may be
// NULL) in [slot] drive 1 and [disk2] (may be NULL) in [slot2]: drive 2 if
// that is the same slot, else drive 1 there. Reset. Battery RAM is kept.
// Emulator thread.
void kegs_machine_new(const char *rom, const char *disk, int slot,
                      const char *disk2, int slot2);

// ---- disks (emulator thread, or with it stopped) ----

// Put [path] in [slot] (5: 3.5", 6: 5.25", 7: hard disk) drive [drive]
// (0-based), ejecting what was there.
void kegs_machine_insert(int slot, int drive, const char *path);
// Eject (writing back any changes). Also when the drive's motor is on.
void kegs_machine_eject(int slot, int drive);
void kegs_machine_eject_all(void);
// Runs the IIgs on, a frame at a time with [run_frame] (the caller's own
// frame: input, KEGS, the picture), until a disk write under way ends:
// a flush part way through one breaks it. Up to a second (a disk being
// formatted writes on), or until [run_frame] fails (its value is
// returned). Emulator thread, or with it stopped.
int kegs_machine_finish_disk_write(int (*run_frame)(void));
// Write every changed disk back to its image file, except one still being
// written: KEGS writes that back when its motor stops. After
// kegs_machine_finish_disk_write. Emulator thread, or with it stopped.
void kegs_machine_flush_all(void);
// A disk is in [slot] drive [drive] (0-based).
int kegs_machine_has_disk(int slot, int drive);
// kegs_machine_set_write_protect's failures, as KegsBridge's EMPTY_DRIVE,
// READ_ONLY_FILE and NIB_READ_ONLY (keep the two sides the same).
#define KEGS_WP_EMPTY_DRIVE    (-3)
#define KEGS_WP_READ_ONLY_FILE (-4)   // KEGS opened the file read-only: one it can't write
#define KEGS_WP_NIB_READ_ONLY  (-5)   // a .nib: KEGS only reads them
// WRITE PROTECT the disk in [slot] drive [drive] (0-based), or not. 0 on
// success; a KEGS_WP_ code when the drive is empty, or [on] is 0 but KEGS
// opened the file read-only. Emulator thread.
int kegs_machine_set_write_protect(int slot, int drive, int on);
int kegs_machine_write_protected(int slot, int drive);
// The drive light of [slot] (5: 3.5", 6: 5.25") drive [drive] (0-based),
// as KEGS's own status line shows it. Emulator thread, or with it locked.
typedef struct {
    int light;      // 0 off, 1 reading, 2 writing (KegsDriveLight.of)
    int track;      // where the head is: 5.25" 0-34, 3.5" 0-79 (per side)
    int side;       // 3.5": the head's side, 0 or 1; 5.25" (one side): -1
    int selected;   // the IWM has this drive selected (lit or not)
} KegsDriveLight;
KegsDriveLight kegs_machine_drive_light(int slot, int drive);

// The Control Panel's Startup Slot (0 = scan, 5/6/7), from battery RAM;
// -1 until the ROM has set battery RAM up.
int kegs_machine_startup_slot(void);
// Sets the Startup Slot, as the Control Panel would, and resets so the IIgs
// boots from it. Call after kegs_machine_new and the inserts: with no
// startup slot the ROM scans 7, then 5, and never tries 6 (5.25" disks).
// Fresh battery RAM is set up by the ROM first. Emulator thread.
void kegs_machine_set_startup_slot(int slot);

// The Control Panel's Slot 4, from battery RAM: 1 when it's Your Card,
// where KEGS has a Mockingboard; 0 when it's the built-in mouse port; -1
// until the ROM has set battery RAM up. Emulator thread, or locked.
int kegs_machine_mockingboard(void);
// Sets Slot 4 to Your Card (the Mockingboard) or the built-in mouse port,
// as the Control Panel would. The ROM reads it at power-on only, so it
// takes effect with the next kegs_machine_new, not a reset. Returns 0, or
// -1 before battery RAM is set up. Emulator thread, or locked.
int kegs_machine_set_mockingboard(int on);
// Makes Slot 4 in battery RAM what the running machine uses ($C02D's slot
// 4 bit, which the ROM copied from it at power-on): after a save state
// loads, the setting is the one the saved machine started with, so the
// Control Panel, SYS > AUDIO and the next power-on all agree with the game.
// Emulator thread, or locked.
void kegs_machine_mockingboard_from_slots(void);

// The Mockingboard's volume, 0-100 percent of KEGS's own level; the
// speaker and the Ensoniq are left alone. Returns the percent, or -2
// outside 0-100. Any time (even before KEGS starts); emulator thread, or locked.
int kegs_machine_set_mockingboard_volume(int percent);

// The IIgs's speed as a percent of a stock IIgs (2.8 MHz), as the app's
// speed menu offers it (AppleSpeeds.IIGS). The IIgs has two speeds
// of its own, so below 100 runs at 1.024 MHz (its slow speed) and 100 at
// 2.8 MHz; above 100 is an accelerator card (KEGS's ZipGS) at the nearest
// whole MHz, up to KEGS_MAX_SPEED_PERCENT (8 MHz). The program still picks
// slow or fast itself ($C036); this is the top speed. Returns the percent
// now running, or -2 outside KEGS_MIN..MAX. Emulator thread, or locked.
#define KEGS_MIN_SPEED_PERCENT 37   // 1.024 MHz
#define KEGS_MAX_SPEED_PERCENT 286  // 8 MHz
#define KEGS_STOCK_MHZ 2.8          // 100%: a stock IIgs's fast speed
int kegs_machine_set_speed_percent(int percent);

// INPUT -> WORDS: the text screen, as AppleWin's nativeReadTextScreen gives
// it (AppleTextScreen.from): [flags, columns, 24 x columns bytes as stored].
// flags: KEGS_TEXT_MODE (all text), KEGS_TEXT_MIXED (4 lines under
// graphics), KEGS_TEXT_PAGE2, KEGS_TEXT_ALTCHARSET (the alternate character
// set, with MouseText, is showing); 0 for graphics only and super hi-res, which
// have no text to read. Returns how many ints it wrote, or 0 if [cap] is
// under KEGS_TEXT_SCREEN_MAX. Emulator thread, or locked.
#define KEGS_TEXT_MODE 1
#define KEGS_TEXT_MIXED 2
#define KEGS_TEXT_PAGE2 4
#define KEGS_TEXT_ALTCHARSET 8
#define KEGS_TEXT_MOUSETEXT 16   // always with ALTCHARSET: the IIgs's alternate set has it
#define KEGS_TEXT_ROWS 24
#define KEGS_TEXT_SCREEN_MAX (2 + KEGS_TEXT_ROWS * 80)
int kegs_machine_read_text_screen(int *out, int cap);

// Write config.kegs for a start: the disk lines (same placement as
// kegs_machine_new), plus the battery RAM lines (bram1/bram3) kept from the
// old file so Control Panel settings survive. [disk], [disk2] may be NULL.
// Returns 0 on success.
int kegs_machine_write_start_config(const char *path, const char *disk, int slot,
                                    const char *disk2, int slot2);

// ---- input (any thread) ----

// Press or release an Apple IIgs key (ADB key code, see KEGS adb.c
// g_a2_key_to_ascii). After a press, the next input waits a frame, so a
// press and its release never land in the same frame.
void kegs_machine_key(int a2code, int is_up);

// Type one character (from a soft keyboard): presses and releases the key
// that types it, with Shift if needed. Characters the IIgs keyboard can't
// type are ignored.
void kegs_machine_type(int ch);

// Ctrl-Reset (with Open Apple too when [reboot]: Ctrl-Open Apple-Reset).
void kegs_machine_ctrl_reset(int reboot);

// ---- paste (emulator thread, or with it locked) ----
// Types [keys] ([len] Apple key codes, RETURN as 0x0D) as a paste: the
// program gets the next character only after it takes the last one, as
// AppleWin's paste. Replaces a running paste. Returns [len], or -1 (out of
// memory). Key presses (kegs_machine_apple_key_down) are ignored until it
// ends, so typing can't mix into it.
int kegs_machine_paste(const unsigned char *keys, int len);
// Stops the paste; what the program has taken stays typed.
void kegs_machine_cancel_paste(void);
// Characters the program hasn't taken yet (one on offer now included), or
// -1 when no paste is running.
int kegs_machine_paste_remaining(void);

// ---- touchpad mouse ----

// Touchpad move by dx,dy (640x400 pixels) with the button [down]. Any thread.
void kegs_machine_pad(int dx, int dy, int down);

// Finger touched the pad: before the next move, take the pointer position
// from GS/OS (when its desktop is running) so the pointer doesn't jump.
// Any thread.
void kegs_machine_pad_sync(void);

// Apply queued touchpad input to KEGS. Emulator thread, once per frame,
// before kegs_machine_frame().
void kegs_machine_pad_frame(void);

// For tests: KEGS's pointer position and GS/OS's (Event Manager), both in
// the IIgs's own coordinates. Emulator thread.
void kegs_machine_pointer(int *a2_x, int *a2_y, int *gsos_x, int *gsos_y);

// Android key code (AKEYCODE_*) -> IIgs key code, or -1 if the IIgs has no
// such key. US layout. Pure function.
int kegs_a2code_for_android_key(int android_keycode);

// ---- Pocket6502 key codes (KeyboardPort.keyDown) ----
// The app sends Apple II key codes: ASCII as typed (Shift and Ctrl already
// applied), the arrows as 0x08/0x15/0x0B/0x0A, and these for keys that type
// nothing (KeyInputHandler.kt AppleKeyCodes; AppleWin's kAndroidKey*).
enum {
    APPLE_KEY_REPT = 0x100,         // held: the IIgs repeats by itself
    APPLE_KEY_LEFT_SHIFT = 0x101,
    APPLE_KEY_RIGHT_SHIFT = 0x102,
    APPLE_KEY_CTRL = 0x103,
    APPLE_KEY_RESET = 0x104,        // alone: does nothing, as on the IIgs
    APPLE_KEY_CTRL_RESET = 0x105    // CTRL + RESET
};

// Pocket6502 key code -> IIgs key code, or -1 if there is none. Sets
// [*shift] / [*ctrl] when the key needs Shift / Ctrl held to type it.
// [ctrl_held]: a Ctrl key is held, so 0x08 is Ctrl-H, not Left Arrow
// (the II can't tell them apart; the IIgs can). Pure function.
int kegs_a2code_for_apple_key(int apple_key, int ctrl_held, int *shift, int *ctrl);

// A Pocket6502 key press/release, by press token (any thread). The
// release lets go of exactly what the press pressed, including any Shift
// or Ctrl it added; a Shift/Ctrl held by a modifier key stays down.
void kegs_machine_apple_key_down(long long token, int apple_key);
void kegs_machine_apple_key_up(long long token);
// Lets go of every key pressed through kegs_machine_apple_key_down.
void kegs_machine_release_all_keys(void);
// Caps Lock locked down (on) or up (off), like the IIgs's locking key.
void kegs_machine_set_caps_lock(int on);
// Open Apple (bit 0) and Solid Apple (bit 1) held as the Command and Option
// keys (any thread). Apart from the joystick buttons below.
void kegs_machine_set_apple_keys(int mask);

// ---- joystick (any thread; read by our joystick_update) ----
// [x], [y] in -1..1 (0 = centre); buttons bit 0 = button 0, bit 1 = button 1.
void kegs_machine_set_paddle_axes(float x, float y);
void kegs_machine_set_paddle_buttons(int mask);
// The values above, for joystick_update(). Emulator thread.
void kegs_machine_joystick(int *x, int *y, int *buttons);

// IIgs key codes used by the app's buttons.
enum {
    KEGS_A2_RETURN = 0x24, KEGS_A2_ESC = 0x35, KEGS_A2_CTRL = 0x36,
    KEGS_A2_COMMAND = 0x37, KEGS_A2_SHIFT = 0x38, KEGS_A2_OPTION = 0x3a,
    KEGS_A2_LEFT = 0x3b, KEGS_A2_RIGHT = 0x3c, KEGS_A2_DOWN = 0x3d,
    KEGS_A2_UP = 0x3e, KEGS_A2_RESET = 0x7f
};

#endif
