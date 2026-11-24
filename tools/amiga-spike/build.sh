#!/usr/bin/env bash
# Builds the Amiga spike (SHARED_MODULES_DESIGN.md section 17): PUAE's
# libretro core and runner.c, for the PC or the phone (arm64).
#
#   tools/amiga-spike/build.sh pc        -> build/amiga-spike/pc/
#   tools/amiga-spike/build.sh android   -> build/amiga-spike/android/
#
# Needs libretro-uae/ (tools/fetch-engines.sh). The core is built by the
# Amiga module's own build scripts, so the spike measures the core the app
# ships: its PC makefile (src/test/cpp/puae/Makefile) for the PC, its
# Android.mk through the NDK's ndk-build for the phone. The android folder
# is what amiga-spike.bat pushes to the phone: the runner, the core and an
# empty system folder for the player's Kickstarts. A spike tool: not part
# of the app.
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
PUAE="$REPO_ROOT/libretro-uae"
MODULE="$REPO_ROOT/android/families/amiga"
LIBRETRO_H="$REPO_ROOT/android/shared/libretro/src/main/cpp/include"
EXTENSIONS="$REPO_ROOT/android/shared/libretro/src/main/cpp/extensions"
TARGET="${1:-}"
NDK="${ANDROID_NDK_ROOT:-$HOME/android-sdk/ndk/29.0.14206865}"
LLVM="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin"
# The app's oldest Android (Android 8), as the module builds for.
API=26

[[ -f "$PUAE/Makefile.common" ]] || { echo "no libretro-uae/: run tools/fetch-engines.sh" >&2; exit 1; }
OUT="$REPO_ROOT/build/amiga-spike/$TARGET"
WORK="$REPO_ROOT/build/amiga-spike/work-$TARGET"
mkdir -p "$OUT/system"

case "$TARGET" in
    pc)
        CORE=puae_libretro.so
        make -s -j"$(nproc)" -f "$MODULE/src/test/cpp/puae/Makefile" CORE_DIR="$PUAE" POCKET_EXTENSIONS="$EXTENSIONS" OBJDIR="$WORK/objects" \
            TARGET="$WORK/$CORE" >"$OUT/core-build.log" 2>&1 || { tail -20 "$OUT/core-build.log"; exit 1; }
        strip -o "$OUT/$CORE" "$WORK/$CORE"
        gcc -O2 -std=c11 -Wall -Wextra -I "$LIBRETRO_H" -o "$OUT/runner" "$REPO_ROOT/tools/amiga-spike/runner.c" \
            -ldl -Wl,--no-as-needed -lm
        ;;
    android)
        CORE=libpuae_libretro_android.so
        "$NDK/ndk-build" -j"$(nproc)" NDK_PROJECT_PATH=null APP_BUILD_SCRIPT="$MODULE/src/main/cpp/Android.mk" \
            APP_ABI=arm64-v8a APP_PLATFORM="android-$API" PUAE_SRC="$PUAE" POCKET_EXTENSIONS="$EXTENSIONS" \
            NDK_OUT="$WORK/obj" NDK_LIBS_OUT="$WORK/libs" >"$OUT/core-build.log" 2>&1 \
            || { tail -20 "$OUT/core-build.log"; exit 1; }
        cp "$WORK/libs/arm64-v8a/$CORE" "$OUT/$CORE"
        "$LLVM/aarch64-linux-android$API-clang" -O2 -std=c11 -Wall -Wextra -I "$LIBRETRO_H" -o "$OUT/runner" \
            "$REPO_ROOT/tools/amiga-spike/runner.c" -ldl -lm
        cp "$REPO_ROOT/tools/amiga-spike/amiga-spike.bat" "$OUT/"
        ;;
    *) echo "usage: $0 pc|android" >&2; exit 2 ;;
esac
echo "built $OUT"
ls -la "$OUT"
