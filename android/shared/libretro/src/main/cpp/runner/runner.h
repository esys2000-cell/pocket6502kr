// The engine process's emulator thread: runs the core's frames at its rate
// times the speed, typing a step before each, and does what other threads
// ask of the core between frames. With fast loading on, while a loading
// light is on, it runs them back to back instead, as fast as the device
// goes. The host (lr_host.h) is this thread's alone: everything else
// reaches it through runner_call.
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
// machine's own speed. 0 for none.
void runner_set_loading_lights(uint32_t lights);
// SYS → FAST LOADING: loads run back to back, or at the speed; off until set.
void runner_set_fast_loading(bool on);
// Who keeps a frame's time. The host, for most cores: the thread waits for
// each frame's turn at the core's rate times the speed. The core, for one
// that waits inside retro_run until its frame is due: the thread runs its
// frames back to back and the core's waits set the pace, as two clocks
// would fight. Either way, a load with fast loading on runs flat out, and
// the core is told it's fast-forwarding (lr_set_fast_forwarding), so one
// that keeps its own time stops waiting. The values are FramePacing's
// (FramePacing.kt). The host's until set.
typedef enum { RUNNER_PACED_BY_HOST = 0, RUNNER_PACED_BY_CORE = 1 } runner_pacing;
void runner_set_pacing(runner_pacing pacing);
// Frames are running back to back for a loading light. Emulator thread:
// the core's sound arrives on it, during the frame.
bool runner_loading(void);
// Runs `job` on the emulator thread between frames and waits for it to
// finish; runs it on the caller's thread when the emulator thread isn't
// running. Any thread; one job at a time.
void runner_call(runner_job job, void *context);
