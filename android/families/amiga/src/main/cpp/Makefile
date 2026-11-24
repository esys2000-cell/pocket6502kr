# Amiberry's libretro core (the Amiga), from the checkout tools/fetch-engines.sh
# makes, built for the phone or the PC with nothing written into the
# checkout: Amiberry's own makefile writes each object beside its source.
#
# The source lists, flags and link come from its makefile (libretro/Makefile),
# included here; only where the objects go is ours, and one flag:
#
# - -O2, not its -O3: at -O3 drawing.cpp alone is 22 MB (a line routine for
#   every mode and chip setting, unrolled), at -O2 9.5 MB, and the whole core
#   29 MB instead of 44, as fast or faster on a phone (SHARED_MODULES_DESIGN.md
#   17.1: Speedball 2's match, 584% of real speed flat out against 310%).
#
#   make -C <checkout>/libretro -f <this> OBJDIR=<dir> OUT=<library> platform=<p>
#
# Run in the checkout's libretro folder (-C): its makefile's paths are relative
# to it. platform is its own: unix (the PC) or android-arm64 (the phone, with
# ANDROID_NDK_ROOT). make decides what to rebuild (-MMD's dependency files).

ifeq ($(wildcard Makefile),)
  $(error run in Amiberry's libretro folder (make -C <checkout>/libretro): run tools/fetch-engines.sh)
endif
ifeq ($(OBJDIR),)
  $(error OBJDIR, where the objects go, isn't set)
endif
ifeq ($(OUT),)
  $(error OUT, the library to make, isn't set)
endif

include Makefile

FLAGS := $(filter-out -O3,$(FLAGS)) -O2

# Each object under OBJDIR at its source's place in the checkout.
CHECKOUT := $(abspath ..)
POCKET_OBJECTS := $(patsubst $(CHECKOUT)/%,$(OBJDIR)/%,$(abspath $(OBJECTS)))

.DEFAULT_GOAL := $(OUT)

$(OUT): $(POCKET_OBJECTS)
	@mkdir -p $(@D)
	$(CXX) $(INCFLAGS) $(FLAGS) -o $@ $^ $(LDFLAGS)

$(OBJDIR)/%.o: $(CHECKOUT)/%.cpp
	@mkdir -p $(@D)
	$(CXX) $(INCFLAGS) $(FLAGS) -MMD -MP -std=gnu++17 -c -o $@ $<

$(OBJDIR)/%.o: $(CHECKOUT)/%.c
	@mkdir -p $(@D)
	$(CC) $(INCFLAGS) $(FLAGS) -MMD -MP -std=gnu99 -c -o $@ $<

-include $(POCKET_OBJECTS:.o=.d)
