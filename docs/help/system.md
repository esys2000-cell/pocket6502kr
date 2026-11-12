## System Settings (SYS) {#system-settings}

Tap <span class="kbd">SYS</span> on the toolbar:

<div class="screenshot"><img alt="The SYS menu open over A Question of Scruples' title screen: RESET, POWER OFF, then SPEED 1X, AUDIO S 50% MB 50%, MODEL IIe Enhanced and ROMS USER SUPPLIED" src="screenshots/35-sys-menu.jpg"/></div>

<p class="caption">Above: The SYS menu, playing <strong>A Question of Scruples</strong>.</p>

<table class="gesture-table">
<tr><th>Item</th><th>What it does</th></tr>
<tr><td>RESET</td><td>Restarts the Apple II, like turning it off and on. If the machine isn't running yet, it starts it</td></tr>
<tr><td>POWER OFF</td><td>Switches the Apple II off and goes back to the start screen. The disks stay in the drives, and what the game wrote to them is saved to your files first, so you can swap disks with nothing running. Greyed out when nothing is running. See <a href="#power-off">Switching off</a></td></tr>
<tr><td>SPEED &gt;</td><td>0.5X, 1X (normal), 2X or 3X. On the IIgs: 1 MHz, 2.8 MHz (normal) or 8 MHz (like an accelerator card), remembered apart from the Apple II's speed. Your choice is remembered, and loading a save state brings back the speed it was saved at. When it isn't normal, the toolbar shows it in amber, e.g. <strong>2X</strong></td></tr>
<tr><td>AUDIO &gt;</td><td>MUTE, plus separate SPEAKER and MOCKINGBOARD volumes. See <a href="#iigs-mockingboard">the IIgs's Mockingboard</a></td></tr>
<tr><td>MODEL &gt;</td><td>II, II Plus, IIe Original or IIe Enhanced, and IIgs in builds with it</td></tr>
<tr><td>ROMS &gt;</td><td>Opens <a href="#rom-setup">ROM Setup</a></td></tr>
</table>

### Switching off {#power-off}

**POWER OFF** is for when you want to change disks and think about it, with no
game running that could write to a disk mid-swap. It switches off straight
away, without asking first, because nothing is lost:

- The game is kept as the [AUTOSAVE SESSION](saves.md#resume), as when you
    leave the app (unless [AUTOSAVE SESSION](saves.md#autosave-session) is
    OFF)
- What the game wrote to its disks is saved to your files
- The disks stay in the drives, still write-protected if you set WRITE
    PROTECT, and ▶ CONTINUE keeps it on

You're back on the start screen. With OFFER ON START, it shows **▶ CONTINUE**
to go back into the game. With AUTO RESUME it shows ▶ CONTINUE too, and
doesn't go back in by itself: you switched off on purpose. Or change disks in
the [disk library](library.md#loading-disks) and tap **BOOT** to start afresh.

### The IIgs's Mockingboard {#iigs-mockingboard}

The II and IIe always have a Mockingboard in slot 4. A real IIgs has its mouse
port there, so on the IIgs, SYS → AUDIO has a **MOCKINGBOARD** row: **ON** or
**OFF** (*START THE IIgs FIRST* until a IIgs has run). Switching it on asks
**MOCKINGBOARD ON?** first, because:

- The IIgs restarts with the Mockingboard in place of its mouse port. IIgs
    programs can still use the mouse; Apple II programs that look for one in
    slot 4 won't find it
- Some Apple II games, such as Ultima IV and V, don't work with a
    Mockingboard on a IIgs, real ones too. If a game crashes or hangs, switch
    it off, or play the game on the IIe

Tap **SWITCH ON** and the IIgs restarts with it. Its volume is then the **MB
VOLUME** slider under the row. Switching it off restarts the IIgs too.

## ROM Setup {#rom-setup}

<div class="tip">Pocket6502 is based on
<a href="https://github.com/audetto/AppleWin">audetto's AppleWin port</a> (not
the Windows AppleWin), so it needs the same ROM files as that port, with the
same file names and contents. They're listed in the table below. audetto's port
also has ROMs for other machines and cards, which Pocket6502 doesn't use.<br/>
A ROM with the right contents but a different name, e.g.
<span class="kbd">Apple IIe.rom</span>, isn't recognized. Rename it.<br/>
The Apple IIgs runs on <a href="https://kegs.sourceforge.net/">KEGS</a> instead,
which needs none of these, only one of the two IIgs ROMs at the end of the
table.</div>

Pocket6502 doesn't include Apple II ROMs; you supply your own. Only use ROMs
from hardware you own. The **ROM SETUP** screen opens by itself whenever the
model you've chosen is missing ROMs, and you can open it any time with
<span class="kbd">SYS</span> → **ROMS**.

<div class="screenshot"><img alt="ROM Setup screen with numbered callouts: 1 by the title and HELP ›, 2 on MODEL AVAILABILITY with II, II Plus, IIe Original, IIe Enhanced and IIgs all READY, 3 on the CHANGE FOLDER, RESCAN and CLOSE buttons, 4 on the MACHINE ROMS list, which ends with AppleIIgs_ROM03.rom and AppleIIgs_ROM01.rom" src="screenshots/09-rom-setup-annotated.jpg"/></div>

<p class="caption">Above: ROM SETUP with the ROMs for every model found, the IIgs's too. <strong>HELP ›</strong> opens this section.</p>

<ul class="callout-list">
<li><strong>Instructions</strong> - what the screen needs from you. <strong>HELP ›</strong>, next to the title, opens this section of the help</li>
<li><strong>Model availability</strong> - which models are READY and which are MISSING ROMs. The IIgs is READY with either of its ROMs</li>
<li><strong>Buttons</strong> - SELECT FOLDER (or CHANGE FOLDER), RESCAN and CLOSE. Back also closes the screen</li>
<li><strong>ROM list</strong> - every ROM file, its size, what it's for, and its status</li>
</ul>

### Setting up ROMs

1. Put your ROM files in a folder on your device, e.g. in Downloads
2. Tap **SELECT FOLDER** and choose that folder
3. Pocket6502 looks for the file names listed below (upper or lower case
    doesn't matter). Each file must be exactly the right size and match the
    known ROM exactly; dates and other file details don't matter. Each ROM
    shows **PRESENT**, **MISSING**, **WRONG SIZE** (the file is the wrong
    length) or **WRONG HASH** (the right length, but different contents: a
    different ROM or version)

The list is grouped into **MACHINE ROMS**, **CHARACTER ROMS** and **CONTROLLER
FIRMWARE** (needed for disk drives and hard disks). You need the ROMs for at
least one model to start.

These are the files Pocket6502 accepts. Sizes are in bytes. To check a file
yourself, run <span class="kbd">sha256sum</span> (Linux),
<span class="kbd">shasum -a 256</span> (macOS) or <span class="kbd">certutil
-hashfile &lt;file&gt; SHA256</span> (Windows) on it and compare the result
with the SHA-256 column.

<table class="gesture-table rom-table">
<tr><th>File</th><th>Size</th><th>Needed for</th><th>SHA-256</th></tr>
<tr><td>Apple2.rom</td><td>12,288</td><td>Apple II</td><td class="hash">f34e573b9de203203ac4a8c6cab7ab0f974facf13c40bf6e362fbb92197199f9</td></tr>
<tr><td>Apple2_Plus.rom</td><td>12,288</td><td>Apple II Plus</td><td class="hash">fc3e9d41e9428534a883df5aa10eb55b73ea53d2fcbb3ee4f39bed1b07a82905</td></tr>
<tr><td>Apple2e.rom</td><td>16,384</td><td>Apple IIe Original</td><td class="hash">1fb812584c6633fa16b77b20915986ed1178d1e6fc07a647f7ee8d4e6ab9d40b</td></tr>
<tr><td>Apple2e_Enhanced.rom</td><td>16,384</td><td>Apple IIe Enhanced</td><td class="hash">aab38a03ca8deabbb2f868733148c2efd6f655a59cd9c5d058ef3e0b7aa86a1a</td></tr>
<tr><td>Apple2_Video.rom</td><td>2,048</td><td>Apple II, II Plus (characters)</td><td class="hash">08f5d22230481019844492dde0a29a018cb193712a9e4a43770a3870608f28de</td></tr>
<tr><td>Apple2e_Enhanced_Video.rom</td><td>4,096</td><td>Apple IIe Original, Enhanced (characters)</td><td class="hash">52c3b87900ac939f6525402cab1ccfd8f8259290fc6df54da48fb4c98ae3ed0f</td></tr>
<tr><td>DISK2.rom</td><td>256</td><td>Disk drives (all models)</td><td class="hash">de1e3e035878bab43d0af8fe38f5839c527e9548647036598ee6fe7ec74d2a7d</td></tr>
<tr><td>DISK2-13sector.rom</td><td>256</td><td>Disk drives (all models)</td><td class="hash">2d2599521fc5763d4e8c308c2ee7c5c4d5c93785b8fb9a4f7d0381dfd5eb60b6</td></tr>
<tr><td>HDC-SmartPort.bin</td><td>256</td><td>Hard disks</td><td class="hash">f7d8f6da8f2a7a09c51b7f3d55e624a6b0272055d8b74b0eab552b174579b9c7</td></tr>
<tr><td>AppleIIgs_ROM03.rom</td><td>262,144</td><td>Apple IIgs (ROM 03), in builds with it</td><td class="hash">01398a51b3aa16c40bb3d5df43494316cc12eebb87871712cecc396e1beb2df8</td></tr>
<tr><td>AppleIIgs_ROM01.rom</td><td>131,072</td><td>Apple IIgs (ROM 01), in builds with it</td><td class="hash">34cd454c6201bfd26839d6ace2ff6b1231e09d6279e49b4890311756dc3825fb</td></tr>
</table>

The IIgs needs only one of its two ROMs. ROM 03 is the newer and the default;
a few old IIgs games only run on ROM 01 (see [Apple IIgs
games](library.md#iigs-games)).

<div class="tip">Added more ROM files? Pocket6502 checks your ROM folder again
each time it starts a model, so they're picked up automatically. Tap
<strong>RESCAN</strong> to check straight away.</div>

<div class="warn">If the ROM folder can't be read (for example after it was moved),
Pocket6502 keeps using the ROMs it already has and tells you. Choose the folder
again with <strong>CHANGE FOLDER</strong>.</div>
