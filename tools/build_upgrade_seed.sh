#!/usr/bin/env bash
# Builds what tools/upgrade.bat installs before this build: the 0.9.0
# release's debug app, and its checks with the upgrade seed added
# (android/app/src/upgradeSeed, plus the files of this build's checks it
# shares: upgrade/Seeded.kt, check/PromptDisk.kt). Built from a checkout of
# the release beside this one (a git worktree), on the engines
# tools/fetch-engines.sh fetched, which 0.9.0 was released on too.
#
#   pocket6502-0.9.0-debug.apk   the app
#   pocket6502-0.9.0-seed.apk    its checks, with UpgradeSeed
#
# Usage: tools/build_upgrade_seed.sh [folder to copy the APKs to]
#   (from anywhere; needs the Android SDK and Gradle's offline cache)

set -euo pipefail

RELEASE="84e1641"   # Merge branch 'feat/release-0.9.0'
REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
CHECKOUT="$REPO_ROOT/android/build/upgrade-seed/0.9.0"
TESTS="app/src/androidTest/java/com/pocket6502"
OUT="${1:-$REPO_ROOT/android/build/upgrade-seed}"

if [[ ! -d "$CHECKOUT" ]]; then
    echo "Checking out 0.9.0 ($RELEASE) into $CHECKOUT"
    git -C "$REPO_ROOT" worktree add --quiet --detach "$CHECKOUT" "$RELEASE"
fi
if [[ "$(git -C "$CHECKOUT" rev-parse --short=7 HEAD)" != "$RELEASE" ]]; then
    echo "$CHECKOUT isn't at $RELEASE; remove it (git worktree remove --force) and run again" >&2
    exit 1
fi
# KEGS is found beside android/ (AppleWin by its full path).
ln -sfn "$REPO_ROOT/KEGS" "$CHECKOUT/KEGS"
cp "$REPO_ROOT/android/local.properties" "$CHECKOUT/android/local.properties"
# The build reads keystore.properties for release signing; a debug build doesn't sign with it.
echo "storeFile=none" > "$CHECKOUT/android/keystore.properties"

echo "Adding the seed to 0.9.0's checks"
rm -rf "$CHECKOUT/android/$TESTS/upgrade"
git -C "$CHECKOUT" checkout --quiet -- android/app/src/androidTest
cp -r "$REPO_ROOT/android/app/src/upgradeSeed/java/com/pocket6502/upgrade" "$CHECKOUT/android/$TESTS/upgrade"
cp "$REPO_ROOT/android/$TESTS/upgrade/Seeded.kt" "$CHECKOUT/android/$TESTS/upgrade/"
mkdir -p "$CHECKOUT/android/$TESTS/check"
cp "$REPO_ROOT/android/$TESTS/check/PromptDisk.kt" "$CHECKOUT/android/$TESTS/check/"

echo "Building (the first build compiles the engines: several minutes)"
(cd "$CHECKOUT/android" && ./gradlew --offline -q :app:assembleExternalAsimovDebug :app:assembleExternalAsimovDebugAndroidTest)

mkdir -p "$OUT"
cat "$CHECKOUT/android/app/build/outputs/apk/externalAsimov/debug/app-external-asimov-debug.apk" > "$OUT/pocket6502-0.9.0-debug.apk"
cat "$CHECKOUT/android/app/build/outputs/apk/androidTest/externalAsimov/debug/app-external-asimov-debug-androidTest.apk" > "$OUT/pocket6502-0.9.0-seed.apk"
echo "Done: pocket6502-0.9.0-debug.apk and pocket6502-0.9.0-seed.apk in $OUT"
