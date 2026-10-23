# Pocket6502

<p align="center">
  <img src="mockups/pocket6502.png" width="192" alt="Pocket6502 icon">
</p>

<p align="center">
  <strong>A native Android Apple II emulator</strong><br>
  Built on <a href="https://github.com/audetto/AppleWin">AppleWin-audetto</a> · GPLv2
</p>

---

## What this is

This is an Android wrapper put around the excellent AppleWin emulator (more specifically, audetto's Linux variant; thank you [@audetto](https://github.com/audetto)). There are no more Apple II emulators on the Play Store. Some existed in the past but I always struggled with the way they presented the keyboard input system. This got me frustrated and I decided to fix it.

This emulator was built with one goal in mind - to address the lack of a good input system for the Apple II on Android touch screen devices. The Apple II was unique in that a lot of games require hybrid input (keyboard + joystick). Rendering a keyboard + joystick combination while maintaining the aspect-ratio of an Apple II screen was challenging but I think I've managed to put something together that you will find useful.

Thank you for trying out this emulator.

## Some highlights

- **Full Apple II emulation** - Apple II, II+, IIe, and Enhanced IIe
- **Save states** - save and resume your exact progress at any point, with full settings capture (model, speed, audio, video mode, viewport, input layout)
- **High-performance rendering** - dedicated SurfaceView render thread at native speed
- **Full keyboard overlay** - slide-in Apple IIe keyboard layout
- **Custom input profiles** - configurable D-pad, joystick, paddle buttons, and key bindings for games
- **Joystick with tuning** - adjustable dead zone, sensitivity, and response curve
- **Disk library** - local file browser with SAF persistent access
- **Online library** - browse and download from the Asimov mirror (optional flavor)
- **ROM management** - user-supplied ROMs via folder picker with hash validation
- **Resizable viewport** - pinch and zoom game viewport to resize

## Build

Requires:
- Android Studio or Gradle CLI
- Android NDK r29+
- CMake 3.22+
- AppleWin-audetto source at `AppleWin-audetto/` (git submodule)

```bash
./gradlew assembleExternalAsimovDebug    # External ROMs + Asimov library
./gradlew assembleExternalOfflineDebug   # External ROMs, no network
./gradlew assembleBundledAsimovDebug     # Bundled ROMs + Asimov library
./gradlew assembleBundledOfflineDebug    # Bundled ROMs, no network
```

## Architecture

```
com.pocket6502/
├── core/        EmulatorBridge, ViewModel, Preferences, Constants
├── disk/        DiskSlotManager, DiskLibrary, Bookmarks
├── input/       KeyInputHandler, KeyboardLayout, ViewportKeyboard
├── ui/          MainActivity, SurfaceView, Overlays
│   ├── theme/   Colors, shapes, type scale, spacing tokens
│   └── components/  Toolbar, SlideOverlay, ConfirmDialog
├── custominput/ Profile editor, runtime controls, D-pad/joystick math
└── roms/        ROM repository, catalog, setup UI

Kotlin/Compose UI ←→ EmulatorBridgeApi (interface + JNI object)
        ↕
   jni_*.cpp (C++ JNI layer: lifecycle, input, audio, frame, disks)
        ↕
   AppleWin-audetto core (CMake static library)
```

## License

This project is licensed under the **GNU General Public License v2.0**.

The emulation core is derived from [AppleWin](https://github.com/audetto/AppleWin) which is also GPLv2.

See [LICENSE](LICENSE) for the full text.

## Privacy

Pocket6502 collects no data. See the [Privacy Policy](https://rainbowdev-studio.gitlab.io/pocket6502/).

## Disclaimer

Pocket6502 is not affiliated with, endorsed by, or associated with Apple Inc.
"Apple II" is a trademark of Apple Inc.
