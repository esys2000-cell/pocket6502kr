#include "platform.h"

#include <android/log.h>
#include <android/sharedmem.h>

#define TAG "libretro"

void platform_log(lr_log_level level, const char *message) {
    static const int priorities[] = {ANDROID_LOG_DEBUG, ANDROID_LOG_INFO, ANDROID_LOG_WARN, ANDROID_LOG_ERROR};
    __android_log_write(priorities[level], TAG, message);
}

int platform_shared_memory(const char *name, size_t size) { return ASharedMemory_create(name, size); }
