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

This emulator was built with one goal in mind - to address the lack of a good input system for the Apple II on Android touch screen devices. The Apple II was unique in that a lot of games require hybrid input (keyboard + joystick). Rendering a keyboard + joystick combination while maintaining the aspect-ratio of an Apple II screen was challenging but I think I've managed to come up with something you will find useful.

Thank you for trying out this emulator.

## Some highlights

- **Full Apple II emulation** - Apple II, II+, IIe, and Enhanced IIe
- **High-performance rendering** - dedicated SurfaceView render thread at native speed
- **Full keyboard overlay** - slide-up Apple IIe keyboard layout
- **Custom input profiles** - configurable D-pad, buttons, and key bindings for games (with pinch and zoom support for customization)
- **Disk library** - local file browser with SAF persistent access
- **Online library** - browse and download from the Asimov mirror (optional flavor)
- **ROM management** - user-supplied ROMs via folder picker with hash validation
- **Resizable viewport** - pinch and zoom game viewport to resize

## Tools and stuff

Requires:
- Android Studio or Gradle CLI
- Android NDK r29+
- CMake 3.22+
- AppleWin-audetto source at `AppleWin-audetto/` (git submodule)

## Architecture

```
Kotlin/Compose UI ←→ EmulatorBridge.kt (JNI declarations)
        ↕
   jni_bridge.cpp (C++ JNI layer)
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
