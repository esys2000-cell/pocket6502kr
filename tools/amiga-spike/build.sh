#!/usr/bin/env bash
# Builds the Amiga spike (SHARED_MODULES_DESIGN.md section 17): Amiberry's
# libretro core and runner.c, for the PC or the phone (arm64).
#
#   tools/amiga-spike/build.sh pc        -> build/amiga-spike/pc/
#   tools/amiga-spike/build.sh android   -> build/amiga-spike/android/
#
# Needs amiberry/ (tools/fetch-engines.sh). Amiberry's makefile writes its
# objects beside its sources, so the core is built in a copy under build/
# and amiberry/ stays as fetched. The android folder is what
# amiga-spike.bat pushes to the phone: the runner, the core (stripped),
# AROS and WHDLoad's boot files. A spike tool: not part of the app.
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
AMIBERRY="$REPO_ROOT/amiberry"
TARGET="${1:-}"
NDK="${ANDROID_NDK_ROOT:-$HOME/android-sdk/ndk/29.0.14206865}"
LLVM="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin"

[[ -d "$AMIBERRY/libretro" ]] || { echo "no amiberry/: run tools/fetch-engines.sh" >&2; exit 1; }
case "$TARGET" in
    pc) PLATFORM=unix; CORE=amiberry_libretro.so; CC=(gcc); STRIP=(strip) ;;
    android) PLATFORM=android-arm64; CORE=amiberry_libretro_android.so
             CC=("$LLVM/aarch64-linux-android28-clang"); STRIP=("$LLVM/llvm-strip") ;;
    *) echo "usage: $0 pc|android" >&2; exit 2 ;;
esac

OUT="$REPO_ROOT/build/amiga-spike/$TARGET"
WORK="$REPO_ROOT/build/amiga-spike/work-$TARGET"
mkdir -p "$OUT"
# The copy keeps its objects between runs, so a second build only relinks.
rsync -a --exclude .git "$AMIBERRY/" "$WORK/"
make -C "$WORK/libretro" -j"$(nproc)" platform="$PLATFORM" ANDROID_NDK_ROOT="$NDK" >"$OUT/core-build.log" 2>&1 \
    || { tail -20 "$OUT/core-build.log"; exit 1; }
"${STRIP[@]}" -o "$OUT/$CORE" "$WORK/libretro/$CORE"
"${CC[@]}" -O2 -std=c11 -Wall -Wextra -I "$AMIBERRY/libretro" -o "$OUT/runner" "$REPO_ROOT/tools/amiga-spike/runner.c" -ldl

# The system folder the core reads: AROS (Kickstart's stand-in) and
# WHDLoad's boot files. The player's own Kickstart ROMs go here too.
mkdir -p "$OUT/system"
cp "$AMIBERRY"/roms/aros-rom.bin "$AMIBERRY"/roms/aros-ext.bin "$OUT/system/"
rsync -a "$AMIBERRY/whdboot/" "$OUT/system/whdboot/"
[[ "$TARGET" == android ]] && cp "$REPO_ROOT/tools/amiga-spike/amiga-spike.bat" "$OUT/"
echo "built $OUT"
ls -la "$OUT"
