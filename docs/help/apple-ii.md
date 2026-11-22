Pocket6502 emulates the **Apple II**, **II Plus**, **IIe Original** and **IIe
Enhanced** (the default), and in builds with the Apple IIgs, the **Apple IIgs**
too (see [Apple IIgs games](#iigs-games)). Choose the model in
<span class="kbd">SYS</span> → **MODEL**.

## ROMs {#roms}

The files [ROM Setup](system.md#roms) looks for on the Apple II. Sizes are in
bytes.

<div class="tip">Pocket6502 is based on
<a href="https://github.com/audetto/AppleWin">audetto's AppleWin port</a> (not
the Windows AppleWin), so it needs the same ROM files as that port, with the
same file names and contents. They're listed in the table below. audetto's port
also has ROMs for other machines and cards, which Pocket6502 doesn't use.<br/>
A ROM with the right contents but a different name, e.g.
<span class="kbd">Apple IIe.rom</span>, isn't recognized. Rename it.<br/>
The Apple IIgs runs on <a href="https://kegs.sourceforge.net/">KEGS</a> instead.
Its ROMs are the two at the end of the table, and KEGS needs only one of
them.</div>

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
games](#iigs-games)).

## Files it takes {#files}

- Floppy disks: <span class="kbd">.dsk</span> <span class="kbd">.do</span>
    <span class="kbd">.po</span> <span class="kbd">.nib</span>
    <span class="kbd">.woz</span> <span class="kbd">.2mg</span>
    <span class="kbd">.2img</span>
- Hard disks: <span class="kbd">.hdv</span>
- Compressed disks: <span class="kbd">.zip</span> <span class="kbd">.gz</span>

## Drives {#drives}

<table class="gesture-table">
<tr><th>Drive</th><th>Takes</th><th>On the toolbar</th></tr>
<tr><td>D1</td><td>A floppy disk. BOOT starts a floppy game from here</td><td>Light, WRITE PROTECT</td></tr>
<tr><td>D2</td><td>A floppy disk: a game's second disk</td><td>Light, WRITE PROTECT</td></tr>
<tr><td>HD</td><td>A hard disk. What you put in while a game runs takes effect at the next start or RESET</td><td>No light</td></tr>
</table>

## Disks that stay write-protected {#always-protected}

On the IIgs, a zipped disk (*.zip*, *.gz*) and a *.nib* always stay
write-protected: the IIgs runs a zipped disk from an unzipped copy, so its saves
would never reach your file, and it can only read *.nib* disks. Switching it off
says which. To save games, unzip the disk; play a *.nib* on a II, II Plus or
IIe, or use a *.dsk* or *.woz* copy.

## Programs on a disk {#programs}

[PROGRAMS ON DISK](library.md#programs-on-disk) reads 5.25" disks: *.dsk*,
*.do*, *.po*, *.2mg*, *.nib*, *.woz*, and *.zip* / *.gz* holding one of
these, with DOS 3.3 or ProDOS on them. A hard disk can't be read.

[START A PROGRAM](library.md#start-a-program) is offered when:

- The file is on a **DOS 3.3** disk: an Applesoft BASIC, Integer BASIC,
    binary or text (EXEC) file. ProDOS disks list their files in PROGRAMS ON
    DISK, but can't be started this way
- Disks with their own loader menu instead of DOS (for example *Beautiful
    Boot*) work too: binary programs are loaded and started directly, without
    DOS. Applesoft and Integer BASIC programs on these disks need DOS, so they
    usually end up at the disk's menu. Programs started this way skip the
    Apple's start-up, so there's no beep before the game
- The Apple is a **II Plus** or **IIe** (<span class="kbd">SYS</span> →
    **MODEL**). It isn't offered on the original Apple II
- Not for hard disks or Apple IIgs games

<div class="warn"><strong>Integer BASIC</strong> programs are marked
<em>won't start directly</em>. They need Integer BASIC loaded first, and the
II Plus and IIe don't have it built in. BOOT only works if the disk's own menu
loads it.</div>

## Apple IIgs games {#iigs-games}

Apple IIgs games carry an **IIgs** badge on their card. BOOT switches to the
IIgs by itself, and back to your Apple II model for an Apple II game. The page
has a **ROM** drum ([What a game starts on](library.md#game-model)): **AUTO** (the
default: ROM 03 if it's in your ROM folder, else ROM 01), **03** or **01**. Some old IIgs games only start on ROM 01;
choose it once and BOOT always starts that game on it. You need only the ROM
the game uses. If the one you chose isn't in your ROM folder, the page says
so, and BOOT opens SYS → ROMS. RESET and saves keep the ROM the IIgs is
running on.

<div class="screenshot"><img alt="The page of the Apple IIgs game Alien Mind, 4 files, with a NO PICTURE YET placeholder: BOOT, ★ LOAD SAVE and PROGRAMS ON DISK, then the box ROM AUTO · IIgs ROM 01 with ›. Below, the disk rows Disk 1 with ★ BOOT, Disk 2, Disk 3 and Save with ☆ BOOT" src="screenshots/42-iigs-title-page.jpg"/></div>

<p class="caption">Above: The page of <strong>Alien Mind</strong>. Its ROM box
says which ROM AUTO picks for this game; tap it to choose another.</p>

## The IIgs System disk (GS/OS) {#iigs-system-disk}

Most IIgs games start by themselves. Some, on a 3.5" disk or hard disk, need
GS/OS to start them. For those, choose a GS/OS disk, such as *System 6.0.1*,
once. While the IIgs runs, the drives panel in DISK has a **GS/OS** row under
D1, D2 and HD (it says *tap to choose* while empty): tap it, then tap your
System disk in the list. Tap it again to choose another; its ⏏ button forgets
it. If the disk leaves the folder, the row says *(missing)*.

From then on, BOOT on a game that needs GS/OS puts the System disk in D1 and
the game in D2, and says *Started with the System disk in D1. Your game is in
D2.* (D2 must be empty for that; if it isn't, take its disk out and press
RESET.) Games that start by themselves start as they are, without it.

With no System disk chosen, such a game asks for one: the **IIgs SYSTEM DISK**
dialog offers **CHOOSE DISK**, which starts the game again with the disk you
choose, or **START WITHOUT**. A disk that doesn't start GS/OS can't be the
System disk, and the app says so.

<div class="screenshot"><img alt="The disk browser while the IIgs runs: the drives panel has D1 Arkanoid.2mg, D2 and HD empty, and a fourth row GS/OS with GSOS-System601 and an eject button. On the right, the IIgs folder's cards, each with an IIgs badge: .. (back), 1942, 4th Dimension demo, Alien Mind, Apple IIGS Dealer Demo, Arkanoid (IN D1), Battle Chess and Beam Demo" src="screenshots/41-iigs-system-disk.jpg"/></div>

<p class="caption">Above: The <strong>GS/OS</strong> row holds the System disk.
Arkanoid starts by itself, so it stayed in D1. The IIgs games here are in a
subfolder of the library folder.</p>

## Asimov Library {#asimov-library}

Tap **Asimov (Apple II)** to browse the online Asimov Apple II archive. Search a
folder with [FIND](library.md#find), then tap ⬇ to download a disk. Disks are saved into
the folder you're currently viewing, and show up on the cards straight away
with their proper titles. If the file is already there, it asks **REPLACE DISK
FILE?** instead of saving a second copy. Tap **✕** to go back to your own
disks.

The ⬇ turns into … as soon as you tap it, and the right end of the row says
what's happening:

<table class="gesture-table">
<tr><th>You see</th><th>What it means</th></tr>
<tr><td>STARTING</td><td>Checking whether the disk is already in your folder</td></tr>
<tr><td>QUEUED</td><td>Up to 3 disks download at once; this one is next</td></tr>
<tr><td>CONNECTING</td><td>Asking Asimov for the disk</td></tr>
<tr><td>42% (or 84 KB)</td><td>Downloading, with a bar filling the row. Shown in KB when Asimov doesn't say how big the disk is</td></tr>
<tr><td>WAITING…</td><td>Nothing has come for 5 seconds. A slow connection; it carries on by itself, or stops after 30 seconds</td></tr>
<tr><td>SAVING</td><td>Putting the disk in your folder</td></tr>
<tr><td>UNPACKING</td><td>A zip: saving the disks inside it into your folder (see <a href="#asimov-zips">Zip files</a>)</td></tr>
<tr><td>✓</td><td>Done; the disk is on the cards</td></tr>
<tr><td>✕ FAILED</td><td>The line under the name says why, e.g. <em>No connection to Asimov</em>. Tap ✕ to try again</td></tr>
</table>

Closing the Asimov Library stops any download that hasn't finished. Your
folder only gets the disks that finished.

### Zip files {#asimov-zips}

A <span class="kbd">.zip</span> from Asimov is unpacked: you get the disks
inside it, not the zip. The row says **UNPACKING**, then lists each disk it
saved under *Unpacked into your folder*, with **2 DISKS** (or however many) on
the right. The zip's notes and pictures aren't kept. FIND finds a zip by the
names of the disks it was unpacked into.

That's because the emulator can only use the first disk of a zip, and never
saves to a zip holding more than one file. So a zip of a 2-disk game like *A
Question of Scruples* was stuck on disk A, with WP on. Unpacked, each disk
goes in its own drive and can be saved to.

If any of the disks are already in your folder, it asks **REPLACE DISK
FILES?** once for the whole zip: **REPLACE** puts the downloaded disks over
yours, **SKIP** keeps yours and saves only the new ones, and **CANCEL** saves
nothing. A zip with no disk in it is saved as it is.

<div class="warn">Set a library folder first. Without one, the button reads
<strong>Asimov (Apple II) · Set Folder</strong> and asks you to choose a folder.</div>

## The keyboard {#keyboard}

The keyboard matches the model you're running. The **II** and **II Plus** use
the Apple II keyboard; the **IIe Original** and **IIe Enhanced** use the IIe
keyboard. The **IIgs** has the IIe's keys, with **OPTION** where the IIe has
SA.

<table class="gesture-table">
<tr><th>Key</th><th>What to know</th></tr>
<tr><td>CAPS</td><td>IIe and IIgs. It starts <strong>on</strong>, so letters are capitals. Turn it off for lowercase. The key lights up while it's on</td></tr>
<tr><td>SHIFT, CTRL</td><td>With another key, e.g. SHIFT+1 for <span class="kbd">!</span>. Tap one for the next key, hold it while you tap others, or hold it on its own until a bar shows to lock it: see <a href="input.md#modifiers">CTRL, ⇧ and the other keys you hold</a></td></tr>
<tr><td>Holding a key</td><td>On the IIe a key repeats if you hold it. On the II and II Plus, hold <strong>REPT</strong> as well to repeat, or tap REPT, then hold the key. REPT doesn't lock</td></tr>
<tr><td>OA, SA</td><td>IIe only. The Open Apple and Solid Apple keys, which are also the joystick's two buttons</td></tr>
<tr><td>OA, OPTION</td><td>IIgs only. Its Apple and Option keys, which are also the joystick's two buttons</td></tr>
<tr><td>RESET</td><td>Hold CTL and tap RESET for Ctrl-Reset, which stops a program. RESET on its own does nothing. The toolbar's SYS → RESET restarts the machine instead</td></tr>
<tr><td>Only on the IIe and IIgs</td><td>TAB, DEL, CAPS, OA, ↑ and ↓; SA on the IIe, OPTION on the IIgs</td></tr>
<tr><td>Only on the II</td><td>REPT</td></tr>
</table>

<div class="screenshot"><img alt="The Full keyboard over Battle Chess on the Apple IIgs, at 90% opacity: ESC to RESET along the top, CTL, SHF and CAP down the left, and OA, the space bar and OPTION along the bottom, with the arrow keys" src="screenshots/43-iigs-keyboard.jpg"/></div>

<p class="caption">Above: The Full keyboard on the IIgs, over <strong>Battle Chess</strong>:
<strong>OA</strong> and <strong>OPTION</strong> each side of the space bar.</p>

### In Split {#split-keys}

In [Split](input.md#split):

<table class="gesture-table">
<tr><th>Layer</th><th>Left strip</th><th>Right strip</th></tr>
<tr><td>ABC</td><td>A to M, then <strong>CTRL</strong> and <strong>ESC</strong></td><td>N to Z, then <strong>⇧</strong> (SHIFT) and <strong>CAPS</strong>. On the II and II Plus: <span class="kbd">'</span> and <strong>REPT</strong></td></tr>
<tr><td>KEYS</td><td>TAB, <span class="kbd">^C</span>, <span class="kbd">^S</span>, OA, SA and DEL, then the arrow keys near your thumb</td><td><span class="kbd">&amp; @ % _ ` ~ [ ] \ { } |</span></td></tr>
</table>

- That's the A–Z letter layout. In TUNED, all four of the ABC layer's
    machine keys are on the right strip ([Letter layouts](input.md#letter-layouts))
- TAB, DEL, OA, SA, ↑ and ↓ aren't on the II and II Plus, so they're left
    blank there
- On the IIe with CAPS off, ⇧ then a letter types one capital
- **REPT** (II and II Plus) works like CTRL and ⇧: tap it, then hold the key
    you want to repeat

### Your own keyboard {#physical-keys}

With a USB or Bluetooth keyboard ([Physical Keyboard &amp; Mouse](input.md#physical-keyboard)):

<table class="gesture-table">
<tr><th>Your keyboard</th><th>On the Apple II</th></tr>
<tr><td>Letters</td><td>Capitals on the II and II Plus. On the IIe and IIgs they follow the on-screen <strong>CAPS</strong> key: capitals while it's on (the default), what you type while it's off</td></tr>
<tr><td>Numbers and symbols</td><td>The character your keyboard types, so <span class="kbd">@</span> and <span class="kbd">"</span> come out right on any layout</td></tr>
<tr><td>Ctrl + a key</td><td>The control key, e.g. Ctrl+C sends <span class="kbd">^C</span></td></tr>
<tr><td>Enter, Esc, Tab, Space</td><td>RETURN, ESC, TAB (IIe and IIgs) and SPACE</td></tr>
<tr><td>Arrow keys</td><td>The Apple arrow keys. The II and II Plus only have ← and →</td></tr>
<tr><td>Backspace</td><td>← (as in AppleWin)</td></tr>
<tr><td>Delete</td><td>DEL (IIe and IIgs)</td></tr>
<tr><td>Left Alt, Right Alt</td><td>Open Apple and Solid Apple on the IIe, Apple and Option on the IIgs, which are also the joystick's two buttons</td></tr>
<tr><td>Ctrl + SysRq (Print Screen)</td><td>Ctrl-Reset</td></tr>
</table>

## Typing: Words and Paste {#typing}

- [Words](input.md#words) has the Apple's own [word lists](input.md#word-lists):
    **APPLESOFT BASIC**, **INTEGER BASIC**, **DOS 3.3** and **PRODOS**: their
    commands, such as CATALOG, BRUN, PR#6 and CALL -151 (and C600G, the
    Monitor's command to start the disk in slot 6). While one is on, its
    commands come before English words: with DOS 3.3 on, CATALOG comes before
    CAT
- Its lines, typed in Words or pasted, take at most **239** characters, the
    most the Apple's own line input takes
- [Paste](input.md#paste) runs the Apple at 390%. UPPERCASE starts ticked on
    the II and II Plus, which have no lowercase letters; on the IIe it starts
    unticked

<div class="tip">Typing in a short machine-language program? Enter the Monitor
with <span class="kbd">CALL -151</span>, then paste lines like
<span class="kbd">300: A9 C1 20 ED FD 60</span> and run it with
<span class="kbd">300G</span>.</div>

## Controller {#controller}

With no profile in use, a [controller](input.md#controller) uses the built-in
**Gamepad** profile:

<table class="gesture-table">
<tr><th>Controller</th><th>On the Apple II</th></tr>
<tr><td>Left stick</td><td>The joystick</td></tr>
<tr><td>D-pad</td><td>The arrow keys (← and → only on the II and II Plus)</td></tr>
<tr><td>A, B</td><td>The joystick's fire buttons, B0 and B1</td></tr>
<tr><td>START, SELECT</td><td>RETURN and ESC</td></tr>
</table>

## A mouse for the Apple IIgs {#iigs-mouse}

In builds with the Apple IIgs, the Apple's screen is the IIgs mouse's
**touchpad**, like a laptop's: the pointer moves from where it is, and never
jumps to your finger.

<table class="gesture-table">
<tr><th>On the Apple's screen</th><th>On the IIgs</th></tr>
<tr><td>Drag</td><td>Moves the pointer; a fast swipe goes up to 3× further</td></tr>
<tr><td>Tap</td><td>Click</td></tr>
<tr><td>Tap twice</td><td>Double-click</td></tr>
<tr><td>Tap, then touch again and drag</td><td>Drag with the button down</td></tr>
<tr><td>Touch and hold still</td><td>Button down (a buzz) until you lift your finger</td></tr>
</table>

**Finger in the way?** In mouse games such as Arkanoid your finger covers what
it moves. Choose **INPUT → TOUCHSCREEN** and the built-in **Mouse** profile:
the left strip becomes a touchpad (the same gestures as the Apple's screen)
and the right strip the mouse button, held down while your thumb is on it. To
change sides, sizes, or add keys beside them, duplicate the profile and edit
it: the palette's **MOUSE** row has **TOUCHPAD** and **MOUSE BUTTON**, any
number of each, and a pinch across makes a control wider, up and down taller.

<div class="screenshot"><img alt="Arkanoid starting on the Apple IIgs with the Mouse profile: the left strip is one tall TOUCHPAD, the right strip one tall MOUSE BUTTON, and the Apple's screen between them" src="screenshots/40-iigs-mouse-profile.jpg"/></div>

<p class="caption">Above: The <strong>Mouse</strong> profile, starting <strong>Arkanoid</strong>.
Your left thumb moves the pointer, your right thumb clicks.</p>

With a USB or Bluetooth mouse, **click the Apple's screen** to use your mouse
on the IIgs: your phone's own mouse pointer disappears, and the mouse moves
the IIgs pointer and its button clicks. The first time a mouse goes over the
Apple's screen, a hint says so. A note says how to get it back, and a
**MOUSE** badge stays on the toolbar while the IIgs has it.

<table class="gesture-table">
<tr><th>To get the mouse back</th><th></th></tr>
<tr><td>Right-click (or middle-click)</td><td>The IIgs mouse has one button, so the others are free for this</td></tr>
<tr><td><span class="kbd">F12</span></td><td>On a keyboard</td></tr>
<tr><td>Touch the screen</td><td>The touch still does what it does</td></tr>
<tr><td>Open a menu or dialog, or leave the app</td><td>The mouse comes back by itself</td></tr>
</table>

## Built-in profiles {#builtin-profiles}

Every Apple tab (APPLE II, APPLE IIe and APPLE IIgs) has these:

<table class="gesture-table">
<tr><th>Profile</th><th>What it has</th></tr>
<tr><td>Gamepad</td><td>A controller's buttons only (see <a href="input.md#controller">Controller</a>)</td></tr>
<tr><td>Joystick</td><td>A joystick and both of its buttons, with ESC, SPACE and RETURN, the keys games most often ask for</td></tr>
<tr><td>Paddles</td><td>A DIAL and PADDLE FIRE, with the same keys</td></tr>
</table>

On the Apple the joystick and the paddles are the same thing: the stick's
left and right is paddle 0, its up and down paddle 1, and its buttons are the
paddles' buttons. A **DIAL** turns paddle 0, for games such as *Little Brick
Out*: circle your finger round it, and it stays where you leave it, as a
paddle's knob does. **PADDLE FIRE** is button 0. Any custom profile can have
them: they're under **PADDLES** in the [editor](profiles.md#custom-input-editor) (**MOUSE OR PADDLES** on the IIgs).

[Built-in game profiles](profiles.md#builtin-profiles) for the Apple II:

- Beyond Castle Wolfenstein
- BurgerTime
- Choplifter
- Drol
- Karateka
- Lode Runner
- Montezuma's Revenge
- Nox Archaist (Apple IIe only)
- Prince of Persia (Apple IIe only)
- The Bard's Tale (Apple IIe only)
- Ultima IV
- Ultima V
- Wavy Navy
- Zaxxon

Most are on both the APPLE II and the APPLE IIe tabs. Nox Archaist, Prince of
Persia and The Bard's Tale need an Apple IIe, so they're only on the APPLE IIe
tab. The APPLE IIgs tab also has **Mouse** (see [A mouse for the Apple
IIgs](#iigs-mouse)).

## Example: Nox Archaist {#example-nox}

*Nox Archaist* is a modern Apple II role-playing game that uses almost the
whole keyboard. A custom profile can put all its commands on the two strips,
named so you don't need the manual. This layout comes with the app as the
built-in **Nox Archaist** profile (see [Built-in game
profiles](profiles.md#builtin-profiles)).

<div class="screenshot"><img alt="Nox Archaist with a custom profile: named command keys like LOOK, TALK and SRCH on the right strip, number keys and a D-pad on the left" src="screenshots/10-nox-archaist.jpg"/></div>

<p class="caption">Above: <strong>Nox Archaist</strong> with its custom profile: named command keys on the right strip, number keys and a D-pad on the left.</p>

### What's on each strip

<table class="gesture-table">
<tr><th>Where</th><th>Keys</th></tr>
<tr><td>Left, top</td><td><span class="kbd">ESC</span> <span class="kbd">ATK</span> <span class="kbd">CAST</span> <span class="kbd">RET</span>: attack and cast are one tap away</td></tr>
<tr><td>Left, middle</td><td><span class="kbd">0</span>-<span class="kbd">9</span>, <span class="kbd">Y</span> <span class="kbd">N</span> for menus and yes/no questions, then <span class="kbd">TAB</span> <span class="kbd">FIRE</span> <span class="kbd">+</span> <span class="kbd">-</span></td></tr>
<tr><td>Left, bottom</td><td>A D-pad: the arrows walk, and tapping the centre is <span class="kbd">SPC</span> to pass a turn. Both <a href="profiles.md#dpad-settings">D-pad settings</a> are off, so letting go of a direction doesn't pass a turn by accident</td></tr>
<tr><td>Right, top</td><td><span class="kbd">⇧1</span>-<span class="kbd">⇧6</span> choose a party member, <span class="kbd">⇧0</span> and <span class="kbd">⇧8</span> for the game's other Shift commands</td></tr>
<tr><td>Right, middle</td><td>The commands, by name: <span class="kbd">BRD</span> <span class="kbd">DIG</span> <span class="kbd">GET</span> <span class="kbd">HIDE</span> <span class="kbd">JUMP</span> <span class="kbd">LOOK</span> <span class="kbd">OPEN</span> <span class="kbd">SRCH</span> <span class="kbd">TALK</span> <span class="kbd">WAIT</span> <span class="kbd">EXIT</span> <span class="kbd">SAVE</span> <span class="kbd">USE</span> …</td></tr>
<tr><td>Right, bottom</td><td><span class="kbd">QLOG</span> (quest log), <span class="kbd">HELP</span>, and spare <span class="kbd">ESC</span> <span class="kbd">SPC</span> <span class="kbd">RET</span></td></tr>
</table>

### How it's made

Everything here uses features from the sections above:

- **Renamed keys:** <span class="kbd">LOOK</span> is the
    <span class="kbd">L</span> key renamed, so it still sends L. Same for
    <span class="kbd">ATK</span> (A), <span class="kbd">SRCH</span> (S),
    <span class="kbd">QLOG</span> (/) and the rest. See [Renaming a
    key](profiles.md#custom-input-editor)
- **⇧ SHIFT keys:** <span class="kbd">⇧1</span> is the
    <span class="kbd">!</span> key from ⇧ SHIFT, which comes named ⇧1. One tap
    sends Shift-1, with no need to hold SHIFT
- **Keys on a D-pad:** arrow keys on the four directions and SPC in the
    centre, with PRESS ON LIFT and PRESS WHEN SLIDING IN off
- **Both strips:** movement and fighting on the left, the rest on the right,
    so both thumbs share the work

<div class="tip">Play Nox Archaist on the <strong>IIe Enhanced</strong> model (the
default), and make the profile on the APPLE IIe tab. The game needs the
memory of a 128K Apple IIe.</div>

<div class="tip">Made a good layout? SHARE sends it as a
<span class="kbd">.pocket6502profile</span> file, so a friend gets the same keys
with one tap. See <a href="profiles.md#profiles">Custom Profiles</a>.</div>

## Speed and sound {#speed}

[SPEED](system.md) offers 0.5X, 1X (normal), 2X or 3X. On the IIgs: 1 MHz,
2.8 MHz (normal) or 8 MHz (like an accelerator card), remembered apart from
the Apple II's speed.

[AUDIO](system.md) has MUTE, plus separate SPEAKER and MOCKINGBOARD volumes.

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

## The picture {#picture}

- [VIDEO](view.md) offers IDEAL, MON, TV (the default), B&amp;W, AMBER, GREEN
    or WHITE. Not on the Apple IIgs, which always shows its own colours
- [BORDER](view.md) is for the Apple IIgs only: the IIgs has a border round
    its screen, in a colour the program picks (blue in GS/OS, black in many
    games)

## Tips {#tips}

- **Lowercase on the IIe:** CAPS starts on. Turn it off if a game or program
    expects lowercase.
