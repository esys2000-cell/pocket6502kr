# Desktop harness

Runs Pocket6502's emulator code on the PC (WSL), with no phone and no screen,
so changes to START A PROGRAM can be checked on many disks in seconds.

`autostart_harness.cpp` boots one disk image with AppleWin's desktop
libraries and runs the app's own `android/families/apple/src/main/cpp/applewin/autostart.cpp`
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
in `tools/asimov/appleii/asimov_games.json`.

## Direct start: `direct_harness`

`direct_harness.cpp` tests starting a binary (`B`) file **without DOS**
(`START_WITHOUT_DOS.md`), for loader disks like Beautiful Boot where the
normal START gives up. It reads the file from the DOS 3.3 catalog (VTOC at
track 17, then the file's track/sector lists) and hands it to the app's own
`autostart::startDirect()`, which runs to the boot sector (`$0801`), loads
the file instead and jumps to it. `build.sh` links the app's
`autostart.cpp`, so this tests what ships.

```bash
tools/harness/build.sh direct_harness
tools/harness/bin/direct_harness DISK NAME [SECONDS]   # default 8
```

It prints `JUMPED address=… length=…` (or why not: `NOT-IN-CATALOG`,
`NOT-BINARY`, `BAD-HEADER`), then after `SECONDS` the video mode, the PC and
the text screen. Memory is saved to `bin/direct.mem` (or `DUMP=/abs/path`);
`hgr.py` turns a hi-res page of it into a PNG:

```bash
python3 tools/harness/hgr.py tools/harness/bin/direct.mem 1 shot.png   # 2 = page 2
```

Video mode bits (AppleWin `Video.h`): `0x04` hi-res, `0x20` page 2, `0x40` text.

| Setting | Meaning |
|---|---|
| `ENHANCED=1` | An enhanced IIe (65C02), the app's default model, instead of the IIe |
| `MENUKEY=C` | The reference run: no direct start. Boot the disk as it is and press `C` after 5 seconds, as a person would in its menu, and print what the disk's loader leaves when it jumps to the file (`LOADER-JUMP …`; `ZP=1` adds page 0, `PAGES=1` pages 2 and 3). If a direct start looks wrong, compare it with this |
| `TRACE=1` | Print the program counter and a checksum of the screen memory every second: a changing checksum means the game is running |
| `SAVE=FILE` | After the run, save a state to `FILE` (an absolute path) |
| `LOAD=FILE` | Instead of a direct start, load the state in `FILE` into the fresh boot, as the app does, and print the program counter and screen checksum every second. Pair it with `SAVE=` to check that a direct-started game survives a save state |
| `AUDIO=direct` or `AUDIO=boot` | Play the sound through the app's own sound buffer (`android_sound_buffer.h`), at real-time pace, after a direct start (`direct`) or a plain boot (`boot`). Prints the loudness every 100 ms and writes `AUDIO_WAV` (default `/tmp/a.wav`). `AUDIO_TRACE=1` adds the cycles and AppleWin's speed correction every 6 frames. Not modelled: on a phone the sound also plays while the direct start runs (~200 ms there, a few ms here) |

Beautiful Boot's menu letters follow the catalog's order (A = first file).

Keep downloaded test disks in `tools/harness/disks/`: it's ignored by git and,
unlike `/tmp`, survives a reboot.

### Checking many disks

The test `StartWithoutDosTest.realDisks` runs the app's Kotlin reader over a
folder of disks and writes `android/families/apple/build/without-dos.txt` (disk, file,
address and length it would start without DOS, or `-`):

```bash
cd android && POCKET6502_DISKS=/path/to/disks \
  ./gradlew :families:apple:testExternalDebugUnitTest --tests '*StartWithoutDosTest*'
```

Compare it with `direct_harness` on the same files: both should pick the
same files with the same address and length.

## History

Rebuilt 2026-10-27 from the chat where START A PROGRAM was built (the copy in
`/tmp/autostart` was lost when WSL restarted). That chat also had variants for
sweeping many disks and saving hi-res screens; only this one was rebuilt.

`direct_harness` was added the same day. On the two Beautiful Boot disks
all 12 binaries start. Spy Hunter's screen stops at the same `pc` when it's
picked from the disk's own menu, so that's the disk in this emulator, not the
direct start. The full sweep of Asimov's `file_based` folder (346 binary
files on 94 loader disks) is in `START_WITHOUT_DOS.md`, "Tested".
