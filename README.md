# Pocket6502

<p align="center">
  <img src="mockups/pocket6502.png" width="192" alt="Pocket6502 icon">
</p>

<p align="center">
  <strong>A native Android emulator for the Apple II, Commodore 64, Atari 8-bit and Amiga</strong><br>
  Built on <a href="https://github.com/audetto/AppleWin">AppleWin-audetto</a>, <a href="https://kegs.sourceforge.net/">KEGS</a>, <a href="https://github.com/libretro/vice-libretro">VICE</a>, <a href="https://github.com/libretro/libretro-atari800">atari800</a> and <a href="https://github.com/libretro/libretro-uae">PUAE</a> · GPLv3
</p>

---

## What this is

This is an Android wrapper put around the excellent AppleWin emulator (more specifically, audetto's Linux variant; thank you [@audetto](https://github.com/audetto)). There are no more Apple II emulators on the Play Store. Some existed in the past but I always struggled with the way they presented the keyboard input system. This got me frustrated and I decided to fix it.

This emulator was built with one goal in mind - to address the lack of a good input system for the Apple II on Android touch screen devices. The Apple II was unique in that a lot of games require hybrid input (keyboard + joystick). Rendering a keyboard + joystick combination while maintaining the aspect-ratio of an Apple II screen was challenging but I think I've managed to put something together that you will find useful.

Thank you for trying out this emulator.

## Some highlights

- **Four families of computers** - the Apple II, II Plus, IIe and Enhanced IIe (AppleWin) and the Apple IIgs (KEGS); the Commodore 64, C64 NTSC and C64C (VICE); the Atari 400/800, 800XL and 130XE, PAL and NTSC (atari800, with AltirraOS built in); and the Amiga A500 and A1200, PAL and NTSC (PUAE)
- **Input made for touch screens** - SPLIT keeps the game's screen whole with keys down both sides, FULL slides in the machine's own keyboard, and WORDS types whole commands from word lists (English, and each machine's BASIC and disk commands, AmigaDOS among them)
- **Custom input profiles** - place keys, D-pads, joysticks, fire buttons, a mouse touchpad and a paddle dial where you like, with built-in profiles for joysticks, paddles, mice, game controllers and well-known games
- **Controllers and real keyboards** - game controllers, and USB or Bluetooth keyboards and mice, as each machine's own
- **Disk library with title cards** - your disks grouped into one card per game, with clean names, boot disks and missing disks from the Asimov archive's and Atarimania's lists; search, A-Z jump, and pictures you take from the game screen
- **Online libraries** - browse and download Apple II games from the Asimov mirror and Atari 8-bit games from Atarimania (optional flavor)
- **Save states** - save and resume your exact progress at any point, with full settings capture (model, speed, audio, video mode, viewport, input layout)
- **Resume after Android closes the app** - picks up the last session where you left it
- **Drives, tapes and cartridges** - swap disks mid-game from the drive lights on the toolbar, tape decks with their own keys, WRITE PROTECT, and FAST LOADING
- **Paste text** - types a copied BASIC program or text into the machine
- **High-performance rendering** - OpenGL ES on a dedicated render thread, paced to the display, with CRT, scanline and LCD shaders, and a resizable viewport
- **ROM management** - your own ROMs from a folder, each found by its size and SHA-256

## Build

Requires:
- JDK 17
- Android Studio or Gradle CLI
- Android NDK r29+
- CMake 3.22+
- git, curl, unzip and sha256sum, to fetch the emulators

The emulators' sources are not in this repository. `tools/fetch-engines.sh`
puts the exact versions listed under [Source code](#source-code) into
`AppleWin-audetto/`, `KEGS/`, `vice-libretro/`, `atari800-libretro/` and
`libretro-uae/`, with our patches in `tools/patches/`. Then build the app:

```bash
tools/fetch-engines.sh
cd android
./gradlew assembleExternalOnlineDebug
```

The APK is
`android/apps/pocket6502/build/outputs/apk/externalOnline/debug/pocket6502-external-online-debug.apk`.
`ExternalOnline` is the Google Play version: you bring the ROMs, and the
online libraries are in. A debug build is signed with Android's debug key,
so it installs as it is (`adb install`), and its app id ends in `.dev`, so
it sits beside the Play version instead of replacing it.

The other flavours:

```bash
./gradlew assembleExternalOfflineDebug   # External ROMs, no network
./gradlew assembleBundledOnlineDebug     # Bundled ROMs + online libraries
./gradlew assembleBundledOfflineDebug    # Bundled ROMs, no network
```

To build a release as published, check out its commit from the table under
[Source code](#source-code) first.

## Architecture

```
android/
├── build-logic/       Convention plugins: pocket.android.app, .library, .compose, .native
├── shared/            Machine-neutral modules (com.rainbowdev.pocket.<module>); their tests
│   │                  run on the Orb, a fake machine in core's test fixtures
│   ├── core/          The machine contracts (Engine, MachineModel, AppConfig...),
│   │                  MachineController (the one control thread), settings stores, formats
│   ├── design/        Theme, components and the hint engine every screen is built with
│   ├── media/         Media slots, working copies and write-back, disk formats
│   ├── roms/          ROM specs and checks, ROM SETUP
│   ├── input/         Keyboards, SPLIT, the mouse and touchpad, joystick response, haptics
│   ├── saves/         Save states, bookmarks, the session, CONTINUE, EXPORT FILES
│   ├── library/       The game library, title cards, programs on a disk, the online library slot
│   ├── online/        The online libraries' browser and downloads; only an online flavour has it
│   ├── words/         INPUT → WORDS, with the English word list
│   ├── controls/      Custom input profiles: editor, strips, controllers, built-in profiles
│   └── ui/            MachineFamily, PocketApplication, PocketActivity, EmulatorViewModel,
│                      the game screen, toolbar, overlays, shaders and the GL renderer
├── families/
│   ├── apple/         The Apple II family (com.pocket6502): models, ROMs, keyboards, disks,
│   │                  catalogues, built-in profiles, and both engines' native code (cpp/)
│   ├── apple-asimov/  Asimov, the Apple family's online archive, for the browser in online/
│   ├── atari-online/  Atarimania, the Atari family's online archive, listed from our index
│   ├── commodore/     The Commodore family (com.rainbowdev.pocket.commodore): the C64 on
│   │                  vice-libretro, built here with an Android.mk of ours
│   └── atari/         The Atari family (com.rainbowdev.pocket.atari): the 800XL, 130XE and
│                      400/800 on libretro-atari800, with AltirraOS built in
└── apps/
    └── pocket6502/    The app: its Application, Activity, palette and font, hint texts,
                       settings migration steps
```

Each module's `build.gradle.kts` names the modules it uses, so Gradle holds the boundaries:
a module sees only what's below it.

```
Kotlin/Compose UI ←→ EmulatorViewModel ←→ MachineController ←→ Engine (AppleEngines)
                                              ↙                 ↘
              AppleWinBridge (II, II+, IIe)              KegsBridge (IIgs)
                     ↕                                         ↕
   libpocket6502.so: jni_*.cpp (lifecycle,         libkegs.so: jni_kegs.c, Android sound
   input, audio, frame, disks) over AppleWin-      and joystick drivers, save states
   audetto                                         (kegs_state.c) over KEGS 1.38;
                                                   loaded only when the IIgs is chosen
```

The disk catalog is two assets read as one:
`families/apple/src/main/assets/disk_catalog.json` (Apple II games, built by
`tools/asimov/appleii/build_catalog.py`) and `iigs_catalog.json` (IIgs games, by
`tools/asimov/appleiigs/build_catalog.py`, with the ROM each needs from `rom_test.py`), each
built from a crawl of the Asimov archive and checked with its `check_catalog.py`.
They hold only names, disk labels, boot disks and ROM marks: no disk images or artwork.

## Tests

```bash
# JVM unit tests: the shared modules, the Apple family and the app.
./gradlew testDebugUnitTest testExternalDebugUnitTest testExternalOnlineDebugUnitTest

# Native tests (keyboard state, and the IIgs engine: input, disks, relaunch, save states).
# Needs KEGS/; the IIgs tests also need your own ROMs and disks (listed in
# families/apple/src/test/cpp/kegs/CMakeLists.txt) and show as skipped without them.
cmake -S families/apple/src/test/cpp -B build/native-tests -G Ninja
cmake --build build/native-tests
ctest --test-dir build/native-tests --output-on-failure

# The libretro host's C, with the sanitizers (shared/libretro's fake core).
shared/libretro/src/test/native/run-tests.sh

# The libretro engine's own native code built for the PC and run in the JVM,
# a JVM per test class (the tests marked PcHostTest).
./gradlew pcTest
```

Most rules live in plain Kotlin classes behind small interfaces, so the JVM tests use
in-memory fakes rather than Android or the emulator.

The on-device smoke test (`apps/pocket6502/src/androidTest/.../LaunchSmokeTest.kt`) starts the app,
rebuilds the screen and checks the render thread pauses and resumes. Build both APKs with
`./gradlew assembleExternalOnlineDebug assembleExternalOnlineDebugAndroidTest`, put them next
to `adb` with `tools/smoke.bat`, and run it. It installs over the existing app, so saves and
settings are kept (Gradle's `connectedAndroidTest` uninstalls the app and wipes them).

## License

This project is licensed under the **GNU General Public License v3.0**.

The Apple II, II Plus and IIe emulation is derived from [AppleWin](https://github.com/audetto/AppleWin), which is GPLv2 "or any later version". The Apple IIgs emulation is [KEGS](https://kegs.sourceforge.net/) by Kent Dickey, which is GPLv3; the app as a whole is therefore GPLv3. The C64 emulation is [VICE](https://vice-emu.sourceforge.io/), through its libretro port [vice-libretro](https://github.com/libretro/vice-libretro), which is GPLv2 "or any later version". The Atari 8-bit emulation is [atari800](https://atari800.github.io/), through its libretro port [libretro-atari800](https://github.com/libretro/libretro-atari800), which is GPLv2 "or any later version"; it builds in AltirraOS and Altirra BASIC, Copyright (C) 2008-2018 Avery Lee, under an all-permissive licence. The Amiga emulation is PUAE, the UAE Amiga emulator as libretro's port [libretro-uae](https://github.com/libretro/libretro-uae), which is under the GNU GPL with no version named (its `COPYING` is GPLv2's text and its files state no version), so any version may be used (GPLv2 section 9), and this app uses it under GPLv3. The libretro API header (`libretro.h`), Copyright (C) 2010-2024 The RetroArch team, is under the MIT licence.

See [LICENSE](LICENSE) for the full text.

## Source code

The complete source code of every Pocket6502 release (what GPLv3 calls the
Corresponding Source) is this repository at the commit that release was
built from, plus the emulators below that it includes, at the exact
versions listed. Our changes to AppleWin and KEGS are files in this
repository that replace or wrap theirs, so their own files are used
unmodified. vice-libretro, libretro-atari800 and libretro-uae are built
with patches of ours, listed below.

| Release | Built from commit |
|---|---|
| 0.9.0 (versionCode 28) | `2cee53de22bdd02140c5e6b739014e6d19f51b10` |
| 0.9.1 (versionCode 29) | `6f8de8f28847d7bf04eaf7d7c23f636b8599c78f` |
| 0.10.0 (versionCode 30) | `8dde16c7ee28703f158c4d7bafd93ee859980241` |
| 0.11.0 (versionCode 33) | `b4db447b635c2a4f159c6ffaceb65992e058f048` |
| 0.11.1 (versionCode 34) | `8da7f09aafad306cb196956b0fe424b2836e95a6` |
| 0.12.0 (versionCode 35) | `d5cd7b667de869464dbdfddea5f64c58444e4dd2` |
| 0.12.1 (versionCode 36) | `5d6590299c4ee85abaa8f154af39152c4bc14f0c` |
| 0.13.0 (versionCode 37) | `2ae4d1cbb387967a44dcd496fc281d6ec5aea726` |
| 0.13.1 (versionCode 38) | `01e838cd2f2d7179e4e83c960132ea4a9426ef02` |

| Part | Version | Where |
|---|---|---|
| Pocket6502 (app, Android glue, build scripts) | the release's commit, in the table above | this repository |
| AppleWin (audetto's Linux port) | commit `2045a52d89363005476e670e45df048655edccf7` | [github.com/audetto/AppleWin](https://github.com/audetto/AppleWin), checked out as `AppleWin-audetto/` |
| KEGS | 1.38, `kegs.1.38.zip`, sha256 `d54c04cef80cc2d0dbd605210130047c03c5c2a89edc13745b74d16aa97d97ff` | [kegs.sourceforge.net](https://kegs.sourceforge.net/), unpacked as `KEGS/` |
| vice-libretro (VICE's libretro port; the C64, from 0.10.0) | commit `76cde0b2cc4e52106618f2cc5d9d1112d9205c89` | [github.com/libretro/vice-libretro](https://github.com/libretro/vice-libretro), checked out as `vice-libretro/` |
| libretro-atari800 (atari800's libretro port; the Atari 8-bit, from 0.12.0) | commit `4e7fbc73765c1a9670c7506616046ad1d4ccda51` | [github.com/libretro/libretro-atari800](https://github.com/libretro/libretro-atari800), checked out as `atari800-libretro/` |
| libretro-uae (PUAE 5.3.1; the Amiga, from 0.13.0) | commit `d366f77c60e5a5f059f129cc3773d3048306083b` | [github.com/libretro/libretro-uae](https://github.com/libretro/libretro-uae), checked out as `libretro-uae/` |

0.9.0 and 0.9.1 were built from a local AppleWin checkout one commit past `2045a52d`.
That commit changes only `source/frontends/sdl/sdlframe.cpp`, AppleWin's
desktop front end, which the Android build doesn't compile, so building
from `2045a52d` gives the same app.

To build: clone this repository, run `tools/fetch-engines.sh` (it fetches
AppleWin, vice-libretro, libretro-atari800 and libretro-uae at the commits above and KEGS 1.38, checking
the zip's SHA-256), then build as described under [Build](#build).

vice-libretro is built with patches of ours, in
`tools/patches/vice-libretro/`, which the script applies in name order:

Each patch file starts with a longer explanation in plain English. In
short:

- `0001-io-memory-descriptors.patch` lets the app find the C64's screen
  text. A program can move the text anywhere in memory, and two chip
  registers (the video chip's and an input/output chip's) say where it
  is. The core didn't let the app read those registers; now it does.
  INPUT → WORDS uses this to suggest words from the screen.
- `0002-command-line-model-stays.patch` stops the C64 restarting when a
  setting changes during a game, such as plugging a mouse into a port.
  The core wrongly thought the C64 model had changed every time any
  setting did.
- `0003-mouse-buttons-follow-their-port.patch` stops the joystick's fire
  button clicking the 1351 mouse when the two are in different ports.
  A mouse now takes its buttons only from its own port's controller.
- `0004-a-device-in-each-port.patch` lets each of the C64's two joystick
  ports hold its own device (a joystick, paddles, the 1351 mouse) or
  nothing, as on a real C64 and as SYS → CONTROL PORTS sets them. Before,
  only one port could hold anything but a joystick, and a joystick
  stopped working next to paddles.
- `0005-paddles-on-a-stick.patch` lets the app set a paddle to an exact
  position, from 0 to 255, through a controller's stick, which is how
  the strips' DIAL turns it. The paddles then no longer use the mouse,
  so the 1351 can be plugged in beside them.
- `0006-palettes-without-roms.patch` builds VICE's colour palettes into
  the core without Commodore's ROMs, which the app doesn't ship, so
  VIEW → VIDEO's choices (Colodore, Pepto, VICE, amber, green) really
  change the colours. Before, every palette looked the same.
- `0007-a-tape-deck-for-the-frontend.patch` gives the C64's tape recorder
  its keys and counter, for the TAPE menu: PLAY, STOP, REWIND, FORWARD
  and the counter, and lets a tape go in during play as a cassette does.
- `0008-where-drive-8s-head-is.patch` tells the app which track drive 8's
  head is on, for the drive pill.
- `0009-a-nib-dump-runs-write-protected.patch` write-protects the copy
  VICE makes of a `.nib` disk dump. A game's saves went into that copy
  and were lost, though the game was told they had worked; now it is
  told the disk is write-protected, as a real 1541 would.
- `0010-a-nib-dump-on-the-command-line-runs.patch` lets a `.nib` dump
  start: the app names a game's disk on the core's command line, and a
  dump there wasn't converted, so the C64 never started.

libretro-atari800 is built with patches of ours too, in
`tools/patches/atari800-libretro/`:

- `0001-hold-start-until-the-beep.patch` lets a tape boot by itself on
  every model and OS. The core holds START at power-on and then presses
  a key for you, but it let go after the OS had read the keys twice:
  AltirraOS's 400/800 OS reads them once, and Atari's own XL OS takes
  START only at its second look, a second in. Now START is held until the
  OS beeps for the tape, as a player holds it, and OPTION (BASIC off) for
  a second.
- `0002-report-the-tape-light.patch` tells the app when the tape is
  playing, through libretro's LED interface, as VICE does for its
  datasette. The app runs the emulator flat out while it is, so a tape
  loads in seconds rather than minutes.
- `0003-start-empty-from-an-empty-list.patch` lets the machine start with
  nothing in it, at its OS or its BASIC. The app hands the core a list of
  files (`.m3u`), and an empty one crashed it; it now starts the machine
  bare, as it does with no file at all.
- `0004-reset-keeps-the-disk-in-the-drive.patch` makes a reset switch the
  Atari off and on with the disk that's in its drive now, as the real
  machine does. It put the game's first disk back, even after another
  was swapped in, and didn't restart a machine started with nothing in it.
- `0005-the-atari-keys-shift-and-ctrl.patch` makes SHIFT and CTRL with the
  Atari's own keys do what they do on the real keyboard: SHIFT and `<`
  clears the screen, SHIFT and `>` inserts a line, CTRL and `-` moves the
  cursor up, SHIFT and BACK S deletes the line. The core typed the PC's
  characters for some of them. Either Shift or Ctrl key now counts.
- `0006-start-on-the-chosen-tv.patch` starts an NTSC Atari as one. The core
  set the machine up as PAL and switched at its first frame, so an NTSC
  400/800 given Atari's ROMs chose a PAL one's OS.
- `0007-a-memory-map-for-the-frontend.patch` lets the app read the Atari's
  screen for WORDS: the core now describes its memory to the app, the
  CPU's 64K and the video chip ANTIC's registers, as VICE does the C64's.
- `0008-the-tape-runs-on-the-machines-own-clock.patch` lets a PAL Atari
  read tapes: the core timed every tape by the NTSC Atari's faster CPU
  clock, so a PAL one's OS read it wrong (BOOT ERROR).
- `0009-a-tape-deck-for-the-frontend.patch` gives the Atari's tape
  recorder its keys and counter, for the TAPE menu: PLAY, STOP, REWIND,
  FORWARD, and a counter that counts the take-up reel's turns. As on the
  410 and 1010, the Atari powers the recorder's motor, so the tape moves,
  winding too, only when the Atari has the motor on.
- `0010-paddles-in-any-port.patch` lets paddles go in any joystick port,
  turned to an exact position, which is how the strips' DIAL turns them.
  A paddle's button is pressed as on the machine.
- `0011-reset-keeps-the-cartridge-in.patch` keeps the cartridge in on a
  reset. A cartridge whose type was guessed at the start was left out,
  so the Atari started in SELF TEST.
- `0012-a-sector-read-as-the-frontend-gives-it.patch` lets the app have a
  drive read a sector as the app gives it, the disk unchanged. START A
  PROGRAM uses it to make Atari DOS load the chosen program instead of
  the disk's menu.
- `0013-report-the-drive-light.patch` tells the app when D1 is reading or
  writing, for its light on the toolbar, and so the disk can be swapped
  during play.
- `0014-a-state-keeps-its-cartridge-and-disks.patch` keeps a save state's
  cartridge and disks: their paths were saved with two characters missing,
  so after loading a state, a reset found no cartridge.

libretro-uae is built with patches of ours too, in
`tools/patches/libretro-uae/`:

- `0001-where-each-drives-head-is.patch` tells the app which track each
  floppy drive's head is on, for the drive pill, as the Apple II's and
  C64's show.
- `0002-where-each-frames-screen-is.patch` tells the app where the game's
  screen is in each frame. The app crops to it when VIEW → BORDER hides
  the border, so the change shows at once, even while the Amiga is
  paused under a menu.
- `0003-no-whdload-helper-files.patch` builds the core without the files
  it carries for WHDLoad games: Commodore's own AmigaOS commands and
  libraries, and WHDLoad itself. The app ships none of a machine's own
  software, and it never gives the core a WHDLoad game, so they were
  never used; now they aren't in the app either.

When an emulator is updated, this table and the pins in
`tools/fetch-engines.sh` are updated in the same commit.

## Privacy and terms

Pocket6502 collects no data. See the [Privacy Policy](https://rainbowdev-studio.gitlab.io/pocket6502/)
and the [Terms of Service](https://rainbowdev-studio.gitlab.io/pocket6502/terms.html).

## Disclaimer

Pocket6502 is not affiliated with, endorsed by, or associated with Apple Inc.
"Apple II" is a trademark of Apple Inc.
