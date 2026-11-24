#!/usr/bin/env bash
# Fetches the emulators Pocket6502 is built on, at the versions its
# releases use, into the folders the build reads (both git-ignored):
#
#   AppleWin-audetto/   AppleWin, audetto's Linux port (git checkout)
#   KEGS/               KEGS 1.38 (unpacked release zip, so KEGS/src exists)
#   vice-libretro/      VICE's libretro port, the C64 (git checkout)
#   atari800-libretro/  atari800's libretro port, the Atari 8-bit (git checkout)
#   amiberry/           Amiberry, the Amiga's libretro core (git checkout, with
#                       nlohmann/json put where its makefile looks)
#
# A folder that already exists is left as it is, with a warning when it
# isn't the pinned version or a checkout has changes of its own. The
# build uses the emulators' files unmodified, but for the patches in
# tools/patches/<folder>/, which a checkout at its pinned commit gets
# here, each once. These pins are the ones in the README's "Source code"
# table: change both in the same commit.
#
# Usage: tools/fetch-engines.sh   (from anywhere; needs git, curl, unzip, sha256sum)

set -euo pipefail

APPLEWIN_REPO="https://github.com/audetto/AppleWin.git"
APPLEWIN_COMMIT="2045a52d89363005476e670e45df048655edccf7"

VICE_REPO="https://github.com/libretro/vice-libretro.git"
VICE_COMMIT="76cde0b2cc4e52106618f2cc5d9d1112d9205c89"

ATARI800_REPO="https://github.com/libretro/libretro-atari800.git"
ATARI800_COMMIT="4e7fbc73765c1a9670c7506616046ad1d4ccda51"

# Release v8.5.0 (2026-10-27).
AMIBERRY_REPO="https://github.com/BlitterStudio/amiberry.git"
AMIBERRY_COMMIT="2a622d2674c4114d3600c4cda004c857d4878bdf"
# nlohmann/json, which Amiberry's makefile would otherwise download while it
# builds (its NLOHMANN_JSON_VERSION): fetched once here, checked, so a build
# never needs the network.
NLOHMANN_JSON_URL="https://github.com/nlohmann/json/releases/download/v3.11.3/json.hpp"
NLOHMANN_JSON_SHA256="9bea4c8066ef4a1c206b2be5a36302f8926f7fdc6087af5d20b417d0cf103ea6"

KEGS_URL="https://kegs.sourceforge.net/kegs.1.38.zip"
KEGS_SHA256="d54c04cef80cc2d0dbd605210130047c03c5c2a89edc13745b74d16aa97d97ff"
KEGS_ZIP_ROOT="kegs.1.38"

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
APPLEWIN_DIR="$REPO_ROOT/AppleWin-audetto"
KEGS_DIR="$REPO_ROOT/KEGS"
VICE_DIR="$REPO_ROOT/vice-libretro"
VICE_PATCHES="$REPO_ROOT/tools/patches/vice-libretro"
ATARI800_DIR="$REPO_ROOT/atari800-libretro"
ATARI800_PATCHES="$REPO_ROOT/tools/patches/atari800-libretro"
AMIBERRY_DIR="$REPO_ROOT/amiberry"

# <name> <repo> <commit> <folder> [patches folder]: a checkout of <repo>
# at <commit>. Succeeds when it cloned one now; fails when <folder> was
# already there (left as it is, with a warning unless it's the pinned
# commit, with no changes but in the files the patches change).
fetch_checkout() {
    local name="$1" repo="$2" commit="$3" dir="$4" patches="${5:-}"
    if [[ -d "$dir" ]]; then
        if [[ ! -e "$dir/.git" ]]; then
            echo "$name: warning: $dir exists but isn't a git checkout; left as it is" >&2
            return 1
        fi
        local head
        head="$(git -C "$dir" rev-parse HEAD)"
        if [[ "$head" == "$commit" ]]; then
            echo "$name: already at $commit"
        else
            echo "$name: warning: $dir is at $head, not the pinned $commit; left as it is" >&2
        fi
        local own
        own="$(git -C "$dir" diff --name-only HEAD)"
        if [[ -n "$patches" && -n "$own" ]]; then
            own="$(grep -vxF -f <(git -C "$dir" apply --numstat "$patches"/*.patch | cut -f3) <<<"$own" || true)"
        fi
        if [[ -n "$own" ]]; then
            echo "$name: warning: $dir has changes of its own; the build expects its files unmodified" >&2
        fi
        return 1
    fi
    echo "$name: cloning $repo at $commit"
    # Partial clone: history, but file contents only for the commit checked out.
    git clone --quiet --filter=blob:none --no-checkout "$repo" "$dir"
    git -C "$dir" -c advice.detachedHead=false checkout --quiet "$commit"
}

# <name> <commit> <folder> <patches folder>: puts the patches in the
# checkout, in name order, but for those in already. Only at <commit>:
# each patch is made for the pinned version with the patches before it
# in, so a checkout has the series' first ones. The last that reverses
# off it is in, and so is every one before it: an earlier patch whose
# lines a later one changes no longer reverses on its own.
patch_checkout() {
    local name="$1" commit="$2" dir="$3" patches="$4"
    if [[ "$(git -C "$dir" rev-parse HEAD)" != "$commit" ]]; then
        echo "$name: warning: not patched, as $dir isn't at the pinned $commit" >&2
        return
    fi
    local series=("$patches"/*.patch) applied=0 i
    for ((i = ${#series[@]}; i > 0; i--)); do
        if git -C "$dir" apply --reverse --check "${series[i - 1]}" 2>/dev/null; then
            applied=$i
            break
        fi
    done
    for ((i = 0; i < ${#series[@]}; i++)); do
        if ((i < applied)); then
            echo "$name: $(basename "${series[i]}") is in"
        else
            git -C "$dir" apply "${series[i]}"
            echo "$name: applied $(basename "${series[i]}")"
        fi
    done
}

fetch_applewin() {
    fetch_checkout AppleWin "$APPLEWIN_REPO" "$APPLEWIN_COMMIT" "$APPLEWIN_DIR" || return 0
    # The bundled flavour embeds AppleWin's resource/ folder, whose
    # Cousine-Regular.ttf links into this submodule. The other submodules
    # are desktop front ends the Android build doesn't use.
    git -C "$APPLEWIN_DIR" submodule --quiet update --init source/frontends/sdl/imgui/imgui
}

fetch_kegs() {
    if [[ -d "$KEGS_DIR" ]]; then
        if [[ -d "$KEGS_DIR/src" ]]; then
            echo "KEGS: $KEGS_DIR exists; left as it is"
        else
            echo "KEGS: warning: $KEGS_DIR exists but has no src/; left as it is" >&2
        fi
        return
    fi
    local work
    work="$(mktemp -d)"
    trap 'rm -rf "$work"' RETURN
    echo "KEGS: downloading $KEGS_URL"
    curl --fail --silent --show-error --location --output "$work/kegs.zip" "$KEGS_URL"
    echo "$KEGS_SHA256  $work/kegs.zip" | sha256sum --check --quiet
    unzip -q "$work/kegs.zip" -d "$work"
    mv "$work/$KEGS_ZIP_ROOT" "$KEGS_DIR"
    echo "KEGS: unpacked into $KEGS_DIR"
}

fetch_amiberry() {
    if fetch_checkout amiberry "$AMIBERRY_REPO" "$AMIBERRY_COMMIT" "$AMIBERRY_DIR"; then
        # The libretro core's own: libretro-common and libco (its run loop).
        # The third, nativefiledialog, is the desktop app's.
        git -C "$AMIBERRY_DIR" submodule --quiet update --init libretro/libretro-common libretro/libco
    fi
    local json="$AMIBERRY_DIR/libretro/deps/nlohmann/json.hpp"
    if [[ -f "$json" ]]; then
        echo "$NLOHMANN_JSON_SHA256  $json" | sha256sum --check --quiet || echo "amiberry: warning: $json isn't v3.11.3" >&2
        return
    fi
    mkdir -p "$(dirname "$json")"
    curl --fail --silent --show-error --location --output "$json.part" "$NLOHMANN_JSON_URL"
    echo "$NLOHMANN_JSON_SHA256  $json.part" | sha256sum --check --quiet
    mv "$json.part" "$json"
    echo "amiberry: nlohmann/json v3.11.3 in $json"
}

fetch_applewin
fetch_kegs
fetch_checkout vice-libretro "$VICE_REPO" "$VICE_COMMIT" "$VICE_DIR" "$VICE_PATCHES" || true
patch_checkout vice-libretro "$VICE_COMMIT" "$VICE_DIR" "$VICE_PATCHES"
fetch_checkout atari800-libretro "$ATARI800_REPO" "$ATARI800_COMMIT" "$ATARI800_DIR" "$ATARI800_PATCHES" || true
patch_checkout atari800-libretro "$ATARI800_COMMIT" "$ATARI800_DIR" "$ATARI800_PATCHES"
fetch_amiberry
