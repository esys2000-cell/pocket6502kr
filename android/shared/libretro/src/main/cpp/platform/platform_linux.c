#define _GNU_SOURCE

#include "platform.h"

#include <stdio.h>
#include <sys/mman.h>
#include <unistd.h>

void platform_log(lr_log_level level, const char *message) {
    static const char *const names[] = {"debug", "info", "warn", "error"};
    fprintf(stderr, "[libretro %s] %s\n", names[level], message);
}

int platform_shared_memory(const char *name, size_t size) {
    int fd = memfd_create(name, MFD_CLOEXEC);
    if (fd < 0) return -1;
    if (ftruncate(fd, (off_t)size) != 0) {
        close(fd);
        return -1;
    }
    return fd;
}
