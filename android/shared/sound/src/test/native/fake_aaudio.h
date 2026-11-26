// The PC tests' phone (fake_aaudio.c): AAudio's streams as the tests see
// them, and what the tests make the phone do. As AAudio does, an error
// callback runs on a thread of its own, and closing a stream waits for its
// callbacks to return.
#pragma once

#include <aaudio/AAudio.h>
#include <stdbool.h>
#include <stdint.h>

typedef enum { FAKE_OPEN, FAKE_STARTED, FAKE_PAUSED, FAKE_STOPPED, FAKE_CLOSED } fake_state;

// Forgets every stream and setting: before each case.
void fake_reset(void);

// The rate the phone gives a stream, whatever is asked; 0 (the start):
// the rate asked for.
void fake_give_rate(int32_t rate);
// The next opens fail (AAUDIO_ERROR_UNAVAILABLE) while this is on.
void fake_refuse_opens(bool refuse);
// Each open takes this long, so a close can come while one is under way.
void fake_slow_opens(int ms);

// How many streams were opened, the newest of them, and its state.
int fake_opened(void);
AAudioStream *fake_newest(void);
fake_state fake_state_of(AAudioStream *stream);
// Waits up to two seconds for `count` streams to have been opened.
bool fake_wait_opened(int count);

// The phone asks the stream for `frames` stereo frames, into `out`.
void fake_pull(AAudioStream *stream, int16_t *out, int32_t frames);
// The phone reports `error` on the stream, on a thread of its own.
void fake_report(AAudioStream *stream, int32_t error);
// The stream ran short this many times so far.
void fake_set_xruns(AAudioStream *stream, int32_t xruns);
