#!/bin/bash
# Builds a desktop harness against AppleWin's desktop libraries.
#   tools/harness/build.sh                    # autostart_harness (the default)
#   tools/harness/build.sh other_harness      # other_harness.cpp, same libraries
# Output goes to tools/harness/bin/ (not in git). See README.md.
set -e
HERE="$(cd "$(dirname "$0")" && pwd)"
REPO="$(cd "$HERE/../.." && pwd)"
AW="$REPO/AppleWin-audetto"
B="$AW/build"
NAME="${1:-autostart_harness}"

if [ ! -f "$B/source/libappleii.a" ]; then
    echo "AppleWin's desktop build is missing ($B). See README.md, 'One-time setup'." >&2
    exit 1
fi

INC=$(rg -o "CXX_INCLUDES = (.*)" -r '$1' "$B/source/frontends/sdl/CMakeFiles/sa2.dir/flags.make" \
    | tr ' ' '\n' | rg -v "SDL2|imgui|frontends/sdl" | tr '\n' ' ')
LIBS="$B/source/frontends/common2/libcommon2.a $B/source/libappleii.a $B/source/linux/libwindows/libwindows.a \
$B/libyaml/libyaml.a $B/minizip/libminizip.a $B/zlib/libzlib2.a $B/resource/libapple2roms.a"
CPP="$REPO/android/families/apple/src/main/cpp/applewin"

mkdir -p "$HERE/bin"
# The app's own autostart.cpp, not a copy, so the harness always tests what ships.
g++ -O2 -std=gnu++17 -Wno-multichar -DUSE_FILE32API $INC -I"$B/source/frontends/common2" -I"$CPP" \
    "$HERE/$NAME.cpp" "$CPP/autostart.cpp" -o "$HERE/bin/$NAME" \
    -Wl,--start-group $LIBS -Wl,--end-group -lslirp -lglib-2.0 2>&1 | rg -v "warning|note:" | head -30
test -x "$HERE/bin/$NAME" && echo "built $HERE/bin/$NAME"
