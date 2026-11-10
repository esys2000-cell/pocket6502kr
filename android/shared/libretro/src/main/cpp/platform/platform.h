// What the engine process needs from the system it runs on: Android's on
// the phone (platform_android.c), Linux's in the PC tests
// (platform_linux.c). Sound is sound_out.h's, for the same reason.
#pragma once

#include <stddef.h>

#include "lr_host.h"

// Writes the host's or the core's message to the system's log.
void platform_log(lr_log_level level, const char *message);
// A file descriptor for `size` bytes of memory another process can map
// (the frames'), or -1 with errno set.
int platform_shared_memory(const char *name, size_t size);
