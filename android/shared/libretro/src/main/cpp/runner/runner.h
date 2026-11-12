// The engine process's emulator thread: runs the core's frames at its rate
// times the speed, typing a step before each, and does what other threads
// ask of the core between frames. During a load that's to be fast, it runs
// them back to back instead, as fast as the device goes. The host
// (lr_host.h) is this thread's alone: everything else reaches it through
// runner_call.
//
// Paused, it runs no frames but still does what it's asked (a save state
// is made while the machine is paused).
#pragma once

#include <stdbool.h>
#include <stdint.h>

typedef void (*runner_job)(void *context);

// Starts the thread, after lr_load_game. Paused or not, and at the speed,
// as last set.
void runner_start(void);
// Ends the thread, waiting for it; does nothing if it isn't running.
void runner_stop(void);
void runner_set_paused(bool paused);
// Percent of the core's own rate.
void runner_set_speed(int percent);
// The core's lights (bit n its LED n, lr_lights) that are on while it
// loads from media, a tape's say: no one need wait through a load at the
// machine's own speed. 0 for none. For the game just loaded: its first
// load starts now.
void runner_set_loading_lights(uint32_t lights);

// Which loads run back to back (SYS → FAST LOADING). The first load is
// over once the machine has run RUNNER_FIRST_LOAD_QUIET_S of its own time
// with no loading light on. Values as HostCodes.kt's FAST_LOADING_.
typedef enum {
    RUNNER_NO_LOAD_FAST = 0,
    RUNNER_FIRST_LOAD_FAST = 1,
    RUNNER_EVERY_LOAD_FAST = 2
} runner_fast_loading;
#define RUNNER_FIRST_LOAD_QUIET_S 30
// Until it's called, no load is fast.
void runner_set_fast_loading(runner_fast_loading loads);

// Frames are running back to back for a loading light. Emulator thread:
// the core's sound arrives on it, during the frame.
bool runner_loading(void);
// Runs `job` on the emulator thread between frames and waits for it to
// finish; runs it on the caller's thread when the emulator thread isn't
// running. Any thread; one job at a time.
void runner_call(runner_job job, void *context);
