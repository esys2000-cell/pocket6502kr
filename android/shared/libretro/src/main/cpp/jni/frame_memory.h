// The frames' memory as the app process maps it (frames_jni.c), with one
// reader for the screen (the render thread) and one for snapshots (the
// control thread), so neither takes the other's frames.
#pragma once

#include <stddef.h>

#include "frame_buffer.h"

typedef struct {
    void *memory;
    size_t size;
    fb_reader *screen;
    fb_reader *snapshot;
} frame_memory;
