#!/usr/bin/env bash
# Fetches the emulators Pocket6502 is built on, at the versions its
# releases use, into the folders the build reads (both git-ignored):
#
#   AppleWin-audetto/   AppleWin, audetto's Linux port (git checkout)
#   KEGS/               KEGS 1.38 (unpacked release zip, so KEGS/src exists)
#
# A folder that already exists is left as it is, with a warning when it
# isn't the pinned version. These pins are the ones in the README's
# "Source code" table: change both in the same commit.
#
# Usage: tools/fetch-engines.sh   (from anywhere; needs git, curl, unzip, sha256sum)

set -euo pipefail

APPLEWIN_REPO="https://github.com/audetto/AppleWin.git"
APPLEWIN_COMMIT="2045a52d89363005476e670e45df048655edccf7"

KEGS_URL="https://kegs.sourceforge.net/kegs.1.38.zip"
KEGS_SHA256="d54c04cef80cc2d0dbd605210130047c03c5c2a89edc13745b74d16aa97d97ff"
KEGS_ZIP_ROOT="kegs.1.38"

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
APPLEWIN_DIR="$REPO_ROOT/AppleWin-audetto"
KEGS_DIR="$REPO_ROOT/KEGS"

fetch_applewin() {
    if [[ -d "$APPLEWIN_DIR" ]]; then
        if [[ ! -e "$APPLEWIN_DIR/.git" ]]; then
            echo "AppleWin: warning: $APPLEWIN_DIR exists but isn't a git checkout; left as it is" >&2
            return
        fi
        local head
        head="$(git -C "$APPLEWIN_DIR" rev-parse HEAD)"
        if [[ "$head" == "$APPLEWIN_COMMIT" ]]; then
            echo "AppleWin: already at $APPLEWIN_COMMIT"
        else
            echo "AppleWin: warning: $APPLEWIN_DIR is at $head, not the pinned $APPLEWIN_COMMIT; left as it is" >&2
        fi
        return
    fi
    echo "AppleWin: cloning $APPLEWIN_REPO at $APPLEWIN_COMMIT"
    # Partial clone: history, but file contents only for the commit checked out.
    git clone --quiet --filter=blob:none --no-checkout "$APPLEWIN_REPO" "$APPLEWIN_DIR"
    git -C "$APPLEWIN_DIR" -c advice.detachedHead=false checkout --quiet "$APPLEWIN_COMMIT"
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

fetch_applewin
fetch_kegs
