# libretro-atari800's core (the Atari 400/800, XL and XE), from the checkout
# tools/fetch-engines.sh makes, with our patches (tools/patches/
# atari800-libretro). In place of the core's
# jni/Android.mk, whose library is libretro.so, a name other cores have too;
# this one is named for the machine, which the engine process opens by name.
#
# The source lists are the core's own (Makefile.common). The flags are its
# jni/Android.mk's, but for FRONTEND_SUPPORTS_RGB565: without it the core
# gives XRGB8888, as on the PC.
#
# The host's extensions to libretro.h (POCKET_EXTENSIONS, its folder with
# pocket_libretro.h alone) are on the include path for our patches.
#
# ATARI800_SRC, the checkout, and POCKET_EXTENSIONS come from build.gradle.kts.

LOCAL_PATH := $(call my-dir)

CORE_DIR := $(ATARI800_SRC)
ifeq ($(wildcard $(CORE_DIR)/Makefile.common),)
  $(error libretro-atari800 isn't in $(CORE_DIR): run tools/fetch-engines.sh)
endif

INCFLAGS :=
SOURCES_C :=

include $(CORE_DIR)/Makefile.common

include $(CLEAR_VARS)
LOCAL_MODULE    := atari800_libretro_android
LOCAL_SRC_FILES := $(SOURCES_C)
LOCAL_CFLAGS    := -D__LIBRETRO__ $(INCFLAGS) -I$(POCKET_EXTENSIONS) -O2
LOCAL_LDFLAGS   := -Wl,-version-script=$(CORE_DIR)/link.T
LOCAL_LDLIBS    := -llog
include $(BUILD_SHARED_LIBRARY)
