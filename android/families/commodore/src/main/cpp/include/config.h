/*
 * vice-libretro's include/config.h, without the ROMs built in. Theirs
 * defines USE_EMBEDDED outright, which compiles the C64's ROMs and the
 * core's palettes into the library; the app reads the user's own ROMs
 * from the system folder instead. This folder comes first on the include
 * path (Android.mk), so every #include "config.h" finds this file.
 */
#ifndef POCKET_VICE_CONFIG_H
#define POCKET_VICE_CONFIG_H

#include_next <config.h>
#undef USE_EMBEDDED

#endif
