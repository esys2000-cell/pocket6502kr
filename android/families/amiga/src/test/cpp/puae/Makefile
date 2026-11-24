# PUAE's core built for the PC, for pcTest: the phone's build
# (src/main/cpp/Android.mk) as a plain makefile, the same source lists and
# flags. In place of the core's own Makefile, which writes its objects into
# the checkout; these go under OBJDIR.
#
# make -f this CORE_DIR=<checkout> POCKET_EXTENSIONS=<folder> OBJDIR=<objects> TARGET=<library>

ifeq ($(wildcard $(CORE_DIR)/Makefile.common),)
  $(error libretro-uae isn't in $(CORE_DIR): run tools/fetch-engines.sh)
endif

INCFLAGS :=
SOURCES_C :=
CFLAGS :=
HAVE_CHD := 1
HAVE_MPEG2 := 1

include $(CORE_DIR)/Makefile.common

OBJECTS := $(patsubst $(CORE_DIR)/%.c,$(OBJDIR)/%.o,$(SOURCES_C))
CFLAGS := -std=gnu99 -O2 -fPIC -MMD -MP -D__LIBRETRO__ -DINLINE=inline -DHAVE_ZLIB -DHAVE_7ZIP -D_7ZIP_ST -DUSE_LIBRETRO_VFS \
          $(filter -DWITH_% -DZSTD_%,$(CFLAGS)) $(INCFLAGS) -I$(POCKET_EXTENSIONS) \
          -Wno-format -Wno-format-security -Wno-unused-result -Wno-stringop-overflow -Wno-free-nonheap-object

$(TARGET): $(OBJECTS)
	$(CC) -shared -o $@ $^ -Wl,--version-script=$(CORE_DIR)/libretro/link.T -Wl,--gc-sections -Wl,--no-undefined -lm -lpthread

$(OBJDIR)/%.o: $(CORE_DIR)/%.c
	@mkdir -p $(@D)
	$(CC) -c -o $@ $< $(CFLAGS)

-include $(OBJECTS:.o=.d)
