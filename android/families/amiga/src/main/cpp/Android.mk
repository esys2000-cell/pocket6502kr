# PUAE's core (the Amiga), from the checkout tools/fetch-engines.sh makes
# (libretro-uae/). In place of the core's jni/Android.mk, whose library is
# libretro.so, a name other cores have too; this one is named for the
# machine, which the engine process opens by name.
#
# The source lists are the core's own (Makefile.common), with the CD32's
# extras it adds (CHD images, MPEG video) and only the feature switches of
# the flags it adds (its GIT_VERSION asks git in the folder make runs in,
# ours); the other flags are its Makefile's for every platform, at -O2 as
# the other cores here, and jni/include for what Android's C library lacks
# (sys/timeb.h). The host's extensions to libretro.h (POCKET_EXTENSIONS,
# its folder with pocket_libretro.h alone) are on the include path for our
# patches (tools/patches/libretro-uae).
#
# PUAE_SRC, the checkout, and POCKET_EXTENSIONS come from build.gradle.kts.

LOCAL_PATH := $(call my-dir)

CORE_DIR := $(PUAE_SRC)
ifeq ($(wildcard $(CORE_DIR)/Makefile.common),)
  $(error libretro-uae isn't in $(CORE_DIR): run tools/fetch-engines.sh)
endif

INCFLAGS :=
SOURCES_C :=
CFLAGS :=
HAVE_CHD := 1
HAVE_MPEG2 := 1

include $(CORE_DIR)/Makefile.common

include $(CLEAR_VARS)
LOCAL_MODULE    := puae_libretro_android
LOCAL_SRC_FILES := $(SOURCES_C)
LOCAL_CFLAGS    := -std=gnu99 -O2 -DANDROID -D__LIBRETRO__ -DINLINE=inline -DHAVE_ZLIB -DHAVE_7ZIP -D_7ZIP_ST -DUSE_LIBRETRO_VFS \
                   $(filter -DWITH_% -DZSTD_%,$(CFLAGS)) $(INCFLAGS) -I$(CORE_DIR)/jni/include -I$(POCKET_EXTENSIONS)
LOCAL_LDFLAGS   := -Wl,-version-script=$(CORE_DIR)/libretro/link.T -Wl,--gc-sections
LOCAL_LDLIBS    := -llog -lm
LOCAL_DISABLE_FORMAT_STRING_CHECKS := true
include $(BUILD_SHARED_LIBRARY)
