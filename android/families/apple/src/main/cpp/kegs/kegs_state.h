// Save states for the IIgs: the whole machine to a file and back
// (KEGS_SAVE_STATES.md). KEGS's own files are untouched; this reads and
// writes the globals they export.
//
// Both run on the emulator thread between two kegs_machine_frame calls,
// where a frame has ended: KEGS has drawn it and its video caches are
// empty, so nothing half-done is left to save.
#ifndef KEGS_STATE_H
#define KEGS_STATE_H

#ifdef __cplusplus
extern "C" {
#endif

// 0 if saved. The file is written beside [path] and renamed over it once
// complete, so a save cut short never replaces a good one.
int kegs_state_save(const char *path);

// 0 if loaded. The machine must be the one saved: same ROM and RAM size,
// started with kegs_machine_new. The file is checked whole before
// anything changes, so a refused load leaves the machine running as it was.
int kegs_state_load(const char *path);

// Why the last save or load failed, for the app to show.
const char *kegs_state_error(void);

#ifdef __cplusplus
}
#endif

#endif
