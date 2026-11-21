#!/usr/bin/env bash
# Builds atari_probe against the app's libretro host (android/shared/libretro).
# The core it drives is pcTest's PC build of libretro-atari800:
#   (cd android && ./gradlew :families:atari:buildPcCore)
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
main="$here/../../../android/shared/libretro/src/main/cpp"
out="$here/build"
mkdir -p "$out"
cc -std=c11 -O2 -Wall -Wextra \
    -I"$main/include" -I"$main/extensions" -I"$main/host" -I"$main/frames" -I"$main/typing" \
    -I"$main/strokes" -I"$main/runner" -I"$main/sound" \
    -o "$out/atari_probe" "$here/atari_probe.c" \
    "$main/host/lr_host.c" "$main/frames/frame_buffer.c" "$main/runner/runner.c" \
    "$main/typing/typing.c" "$main/strokes/strokes.c" -ldl -lpthread
echo "$out/atari_probe"
