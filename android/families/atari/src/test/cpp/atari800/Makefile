# libretro-atari800's core built for the PC, for pcTest: the phone's build
# (src/main/cpp/Android.mk) as a plain makefile, the same source lists and
# flags. In place of the core's own Makefile, which writes its objects next
# to its sources, in the checkout; these go under OBJDIR.
#
# make -f this CORE_DIR=<checkout> POCKET_EXTENSIONS=<folder> OBJDIR=<objects> TARGET=<library>

ifeq ($(wildcard $(CORE_DIR)/Makefile.common),)
  $(error libretro-atari800 isn't in $(CORE_DIR): run tools/fetch-engines.sh)
endif

INCFLAGS :=
SOURCES_C :=

include $(CORE_DIR)/Makefile.common

OBJECTS := $(patsubst $(CORE_DIR)/%.c,$(OBJDIR)/%.o,$(SOURCES_C))
CFLAGS := -D__LIBRETRO__ $(INCFLAGS) -I$(POCKET_EXTENSIONS) -O2 -fPIC -MMD -MP

$(TARGET): $(OBJECTS)
	$(CC) -shared -o $@ $^ -Wl,--version-script=$(CORE_DIR)/link.T -Wl,--no-undefined -lm

$(OBJDIR)/%.o: $(CORE_DIR)/%.c
	@mkdir -p $(@D)
	$(CC) -c -o $@ $< $(CFLAGS)

-include $(OBJECTS:.o=.d)
