// What the KEGS test app needs on top of the KEGS core, kept out of the
// JNI file so the PC tests (kegs_input_test, kegs_relaunch) run the same
// code. All functions marked "emulator thread" must be called from the one
// thread that runs KEGS; the input functions can be called from any thread.

#ifndef KEGS_MACHINE_H
#define KEGS_MACHINE_H

// One frame of emulation: run_16ms() without its sleep. Applies queued
// input first. Emulator thread. Returns KEGS's error code (0 = fine).
int kegs_machine_frame(void);

// Call once after kegs_init(): settings this app needs. KEGS swaps Command
// and Option on Linux/Windows for PC keyboards; our key table already puts
// Open Apple (Command) on Left Alt, so the swap is turned off. Emulator thread.
void kegs_machine_started(void);

// Start a new machine in the running KEGS, like switching a real IIgs off
// and on: eject all disks, load [rom], fresh RAM, insert [disk] (may be
// NULL) in [slot] drive 1 and [disk2] (may be NULL) in [slot2]: drive 2 if
// that is the same slot, else drive 1 there. Reset. Battery RAM is kept.
// Emulator thread.
void kegs_machine_new(const char *rom, const char *disk, int slot,
                      const char *disk2, int slot2);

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

// IIgs key codes used by the app's buttons.
enum {
    KEGS_A2_RETURN = 0x24, KEGS_A2_ESC = 0x35, KEGS_A2_CTRL = 0x36,
    KEGS_A2_COMMAND = 0x37, KEGS_A2_SHIFT = 0x38, KEGS_A2_OPTION = 0x3a,
    KEGS_A2_LEFT = 0x3b, KEGS_A2_RIGHT = 0x3c, KEGS_A2_DOWN = 0x3d,
    KEGS_A2_UP = 0x3e, KEGS_A2_RESET = 0x7f
};

#endif
