# vice-libretro's x64sc core (the C64, cycle exact), from the checkout
# tools/fetch-engines.sh makes, its files unmodified. In place of the
# core's jni/Android.mk, for two reasons:
#
# - Its library is libretro.so, a name other cores have too; this one is
#   named for the machine, which the engine process opens by name.
# - Our include/config.h comes first, so no ROMs are built in.
# - The host's extensions to libretro.h (POCKET_EXTENSIONS, its folder with
#   pocket_libretro.h alone) are on the include path for our patches.
#
# The source lists are the core's own (Makefile.common). The flags are its
# jni/Android.mk's and jni/Application.mk's; the C++ runtime is the app's
# shared one (the pocket.android.native convention plugin).
#
# VICE_SRC, the checkout, and POCKET_EXTENSIONS come from build.gradle.kts.

LOCAL_PATH := $(call my-dir)

CORE_DIR := $(VICE_SRC)
ifeq ($(wildcard $(CORE_DIR)/Makefile.common),)
  $(error vice-libretro isn't in $(CORE_DIR): run tools/fetch-engines.sh)
endif

EMUTYPE := x64sc
COMMONFLAGS :=
INCFLAGS :=

# Makefile.common asks git for the version in the folder make runs in,
# which is ours: the checkout's own commit instead, so the core says its
# version and our commits don't change its flags.
override GIT_VERSION := " $(shell git -C $(CORE_DIR) rev-parse --short HEAD 2>/dev/null || echo unknown)"

include $(CORE_DIR)/Makefile.common

COREFLAGS := -DCORE_NAME=\"$(EMUTYPE)\" \
  -D__LIBRETRO__ \
  -DUSE_LIBRETRO_VFS \
  -DANDROID \
  -I$(LOCAL_PATH)/include \
  $(INCFLAGS) $(COMMONFLAGS) \
  -I$(POCKET_EXTENSIONS) \
  -DHAVE_INET_ATON \
  -DHAVE_7ZIP -D_7ZIP_ST \
  -DHAVE_CXX11 \
  -D_INTTYPES_H

include $(CLEAR_VARS)
LOCAL_MODULE       := vice_x64sc_libretro_android
LOCAL_SRC_FILES    := $(SOURCES_C) $(SOURCES_CXX)
LOCAL_CFLAGS       := $(COREFLAGS) -Ofast -Wno-error=format-security
LOCAL_CPPFLAGS     := $(COREFLAGS)
LOCAL_LDFLAGS      := -Wl,-version-script=$(CORE_DIR)/libretro/link.T
LOCAL_LDLIBS       := -llog -ldl
LOCAL_CPP_FEATURES := exceptions
include $(BUILD_SHARED_LIBRARY)
