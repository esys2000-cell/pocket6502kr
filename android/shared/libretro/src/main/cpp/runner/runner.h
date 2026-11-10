// The engine process's emulator thread: runs the core's frames at its rate
// times the speed, typing a step before each, and does what other threads
// ask of the core between frames. The host (lr_host.h) is this thread's
// alone: everything else reaches it through runner_call.
//
// Paused, it runs no frames but still does what it's asked (a save state
// is made while the machine is paused).
#pragma once

#include <stdbool.h>

typedef void (*runner_job)(void *context);

// Starts the thread, after lr_load_game. Paused or not, and at the speed,
// as last set.
void runner_start(void);
// Ends the thread, waiting for it; does nothing if it isn't running.
void runner_stop(void);
void runner_set_paused(bool paused);
// Percent of the core's own rate.
void runner_set_speed(int percent);
// Runs `job` on the emulator thread between frames and waits for it to
// finish; runs it on the caller's thread when the emulator thread isn't
// running. Any thread; one job at a time.
void runner_call(runner_job job, void *context);
