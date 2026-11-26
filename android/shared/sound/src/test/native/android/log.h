// The PC tests' Android log: to stderr when SOUND_TEST_VERBOSE is set.
#pragma once

#include <stdarg.h>
#include <stdio.h>
#include <stdlib.h>

enum { ANDROID_LOG_INFO = 4, ANDROID_LOG_WARN = 5 };

static inline int __android_log_print(int priority, const char *tag, const char *format, ...) {
    (void)priority;
    if (!getenv("SOUND_TEST_VERBOSE")) return 0;
    va_list args;
    va_start(args, format);
    fprintf(stderr, "%s: ", tag);
    int n = vfprintf(stderr, format, args);
    fputc('\n', stderr);
    va_end(args);
    return n;
}
