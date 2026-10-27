# Desktop harness

Runs Pocket6502's emulator code on the PC (WSL), with no phone and no screen,
so changes to START A PROGRAM can be checked on many disks in seconds.

`autostart_harness.cpp` boots one disk image with AppleWin's desktop
libraries and runs the app's own `android/app/src/main/cpp/autostart.cpp`
the way the app does: arm it once the machine is built, call `afterFrame()`
after every frame. The build always uses that file, not a copy, so a result
here is a result for what ships.

## One-time setup

The harness links against AppleWin's desktop build in
`AppleWin-audetto/build/` (its own checkout, not in this repo's git). If that
folder is missing:

```bash
cd AppleWin-audetto
mkdir -p build && cd build
cmake .. -DCMAKE_BUILD_TYPE=RELEASE -DBUILD_SA2=ON \
         -DBUILD_APPLEN=OFF -DBUILD_QAPPLE=OFF -DBUILD_LIBRETRO=OFF
make -j"$(nproc)"
```

Those are the options the existing build used (from its `CMakeCache.txt`).
`build.sh` reads the include paths from that build, and needs `g++` and `rg`
(ripgrep), plus `libslirp` and `glib-2.0`, which AppleWin's build needs anyway.

## Build

```bash
tools/harness/build.sh
```

Writes `tools/harness/bin/autostart_harness` (`bin/` is not in git). Rebuild
after changing `autostart.cpp`.

## Run

```bash
tools/harness/bin/autostart_harness DISK NAME TYPE
```

| Argument | Meaning |
|---|---|
| `DISK` | A disk image (`.dsk`, `.do`, `.po`, …), booted in drive 1 as an Apple IIe |
| `NAME` | The file to start, exactly as in the DOS 3.3 catalog (at most 30 characters) |
| `TYPE` | Its type letter: `A` (Applesoft), `I` (Integer BASIC), `B` (binary), `T` (text) |

Environment settings:

| Setting | Meaning |
|---|---|
| `SPEED=3.9` | Emulation speed multiplier (default 1.0). The app's fastest speed is 3.9 |
| `SCREEN=8` | After the result, run 8 more seconds, then print the video mode, the CPU's PC and the 40-column text screen (blank lines left out) |

It runs at most 60 emulated seconds; START itself gives up after 10.

### What it prints

The first line is `autostart::Result` (see `autostart.h`):

| Result | Meaning |
|---|---|
| `STARTED` | DOS 3.3 loaded and used our name: the file was started |
| `GAVE_UP` | No standard DOS 3.3 seen in 10 seconds: the disk booted normally (a loader disk, e.g. Beautiful Boot) |
| `NOT_USED` | Our name was written, but DOS never ran it |
| `ARM-FAILED` | Bad `NAME` or `TYPE` |

`frames=` is how many 1/60 s frames that took. `io_restored=1` means the
slot 6 I/O entry was put back as it should be (`0` is a bug).

### Examples

```bash
# A standard DOS 3.3 compilation: starts
SCREEN=4 tools/harness/bin/autostart_harness "Atom 20 and other games.dsk" "OIL BARON" A
# STARTED frames=324 io_restored=1

# A Beautiful Boot loader disk: no DOS 3.3, boots into its own menu
SCREEN=4 tools/harness/bin/autostart_harness \
  autobahn_burnout_formula1racer_intlgranprix_nightdriver_spyhunter.dsk AUTOBAHN B
# GAVE_UP frames=600 io_restored=1
```

Both disks are in Asimov's `images/games/file_based/` folder; the paths are
in `tools/asimov/asimov_games.json`.

## History

Rebuilt 2026-10-27 from the chat where START A PROGRAM was built (the copy in
`/tmp/autostart` was lost when WSL restarted). That chat also had variants for
sweeping many disks and saving hi-res screens; only this one was rebuilt.
