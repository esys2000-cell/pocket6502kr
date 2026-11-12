## Getting Started {#getting-started}

Pocket6502 emulates the Apple II family on your Android device: the **Apple
II**, **II Plus**, **IIe Original** and **IIe Enhanced** (the default), and in
builds with the Apple IIgs, the **Apple IIgs** too (see [Apple IIgs
games](library.md#iigs-games)). Choose the model in
<span class="kbd">SYS</span> → **MODEL**. The emulator runs in landscape, with
the Apple's screen in the centre and on-screen controls on the left and right.

<div class="screenshot"><img alt="Main emulator screen with numbered callouts: the left strip with number keys and a D-pad, the Apple's screen showing Wavy Navy, the right strip with command keys, the toolbar, and the disk activity lights" src="screenshots/01-main-screen-annotated.jpg"/></div>

<p class="caption">Above: The main screen running <strong>Wavy Navy</strong> with the built-in <strong>The Bard's Tale</strong> profile: number keys, named keys and a D-pad on the left strip, and command keys such as FIGHT, RUN and CAST on the right.</p>

<ul class="callout-list">
<li><strong>Left control strip</strong> - the keyboard or your custom controls</li>
<li><strong>The Apple's screen</strong> - the emulated Apple II's screen, where the game plays</li>
<li><strong>Right control strip</strong> - the keyboard or your custom controls</li>
<li><strong>Toolbar</strong> - SYS, SAVES, LIBRARY, INPUT, VIEW, HELP</li>
<li><strong>Disk activity</strong> - shows when a drive is reading or writing</li>
</ul>

Before you can play you need two things:

1. **ROM files** for the model you want. Pocket6502 doesn't include them; see
    [ROM Setup](system.md#rom-setup).
2. **Disk images** of the software you want to run:
    - Floppy disks: <span class="kbd">.dsk</span>
        <span class="kbd">.do</span> <span class="kbd">.po</span>
        <span class="kbd">.nib</span> <span class="kbd">.woz</span>
        <span class="kbd">.2mg</span>
    - Hard disks: <span class="kbd">.hdv</span>
    - Compressed disks: <span class="kbd">.zip</span>
        <span class="kbd">.gz</span>

<div class="tip">You can also plug in a USB or Bluetooth keyboard and mouse; see
<a href="input.md#physical-keyboard">Physical Keyboard &amp; Mouse</a>. Game controllers,
including a handheld's built-in buttons, work too; see
<a href="input.md#controller">Controller</a>.</div>

## The Toolbar {#toolbar}

The toolbar sits under the Apple's screen. Swipe it sideways if not all
buttons fit.

<div class="screenshot"><img alt="Toolbar showing SYS, GAME, DISK, INPUT, VIEW, HELP (cut off at the right edge), an amber 2X speed badge, the keyboard button, and the disk activity lights D1 ▾, D2 ▾ and T11" src="screenshots/02-toolbar.jpg"/></div>

<p class="caption">Above: The toolbar, with the amber speed badge (2X) and the disk activity lights for D1, D2 and the track (T) on the right.</p>

<table class="gesture-table">
<tr><th>Button</th><th>What it does</th></tr>
<tr><td>SYS</td><td>Reset, power off, speed, audio, Apple model and ROMs - see <a href="system.md#system-settings">System Settings</a></td></tr>
<tr><td>SAVES</td><td>★ SAVE and ▶ LOAD - see <a href="saves.md#save-states">Save States</a>; ▣ SET AS PICTURE - see <a href="library.md#pictures">Pictures</a>; AUTOSAVE SESSION - see <a href="saves.md#autosave-session">AUTOSAVE SESSION setting</a></td></tr>
<tr><td>LIBRARY</td><td>Opens your game library - see <a href="library.md#loading-disks">Loading Disks</a></td></tr>
<tr><td>INPUT</td><td>How you play (Split, Full, Controller, Touchscreen, Words), profiles, haptics and paste - see <a href="input.md#input-modes">Input Modes</a></td></tr>
<tr><td>Keyboard button</td><td>The keyboard icon next to the drive lights pulls the Full keyboard down from Split, Controller, Touchscreen or Words and goes back again; in Full mode chosen from INPUT it hides and shows the keys - see <a href="input.md#input-modes">Input Modes</a></td></tr>
<tr><td>VIEW</td><td>Display size, video mode and screen effects - see <a href="view.md#view-settings">View Settings</a></td></tr>
<tr><td>HELP</td><td><strong>ABOUT</strong>: version, a link to this help page, source code, licences and notices. <strong>HINTS</strong> and <strong>RESET HINTS</strong> - see <a href="#hints">Hints</a></td></tr>
</table>

Menus show the current setting next to each item, and mark the chosen option
**ACTIVE**. Items with **>** open a page; tap **&lt;** at the top to go back.

<div class="tip">The game pauses while a menu or full-screen page is open, and
carries on when you close it.</div>

### Disk activity lights

At the right end of the toolbar, **D1** and **D2** each have a light and a
**▾**, followed by the current track and what the drive is doing:

<table class="gesture-table">
<tr><th>Shows</th><th>Meaning</th></tr>
<tr><td>Green light, R</td><td>Reading</td></tr>
<tr><td>Red light, W</td><td>Writing (the game is saving to the disk)</td></tr>
<tr><td>Dim light, S</td><td>The drive motor is spinning</td></tr>
<tr><td>-</td><td>No disk</td></tr>
</table>

A write-protected drive's **D1** or **D2** sits on a silver background, and
its light still shows reading and spinning. See **WRITE PROTECT** in [Swapping
disks quickly](#quick-swap).

<div class="screenshot"><img alt="The toolbar with D1 write-protected: D1, its light and ▾ on a silver background, D2 as usual" src="screenshots/36-write-protect.jpg"/></div>

<p class="caption">Above: D1 write-protected, D2 not.</p>

### Swapping disks quickly {#quick-swap}

Tap **D1 ▾** or **D2 ▾** to change the disk in that drive without opening the
disk library. It's handy when a game asks for another disk.

<div class="screenshot"><img alt="The DRIVE 1 menu over Wasteland's title screen: WRITE PROTECT OFF at the top, then wastboot.dsk marked IN DRIVE, wastmst1.dsk and wastmst2.dsk at the top of a list that scrolls on to the other disks in the folder, then OPEN DISK BROWSER" src="screenshots/18-quick-swap.jpg"/></div>

<p class="caption">Above: The D1 menu playing <strong>Wasteland</strong>. Its disks are named <em>wastboot</em> and <em>wastmst1</em>, <em>wastmst2</em> and so on, which don't follow a pattern it knows, so it lists the whole folder with the closest names first.</p>

- The menu lists the **other disks of the same game**, going by the names of
    the disks in the same folder. It understands numbered disks and sides
    (*Ultima V - Disk 1*, *ultima\_v\_disk2*, *Side B*, *2 of 4*), disks named
    for what they hold (*ultima\_v\_castle*, *bards\_tale\_iii\_boot*) and
    tags such as *(4am crack)* or *\[!\]*. The disk in the drive is at the
    top, marked **IN DRIVE**
- If no other disk's name matches, it lists every disk in that folder, with
    the names most like the one in the drive first
- It's a guess from names, so a few games are mixed up: *zork\_1*, *zork\_2*
    and *zork\_3* look like three disks of one game. Keeping each game in its
    own folder always works
- Tap a disk to put it in the drive. Anything the game saved to the old disk
    is kept, as with any swap
- Long names scroll so you can read them. A long list of disks scrolls by
    itself, so the rows above and below it always stay on screen
- **WRITE PROTECT** at the top, just under the drive name, is like covering
    the notch on a real floppy: the game can still read the disk but can't
    change it. Tap it to switch it **ON** or **OFF**. While it's on, that
    drive's light on the toolbar (**D1** or **D2**) sits on a silver
    background. You can set it before the game starts, or with nothing
    running. It stays through RESET and POWER OFF, and a save state keeps it:
    loading the save, or ▶ CONTINUE, puts it back on (saves made before this
    version load without it). It goes when the disk is taken out or swapped,
    and when you start a game from the disk library (its disk goes in afresh)
- On the IIgs, a zipped disk (*.zip*, *.gz*) and a *.nib* always stay
    write-protected: the IIgs runs a zipped disk from an unzipped copy, so its
    saves would never reach your file, and it can only read *.nib* disks.
    Switching it off says which. To save games, unzip the disk; play a *.nib*
    on a II, II Plus or IIe, or use a *.dsk* or *.woz* copy
- **OPEN DISK BROWSER** at the bottom opens the disk library for that drive

If the drive is empty, or its disk isn't in your disk folder any more, tapping
it opens the disk library with that drive already chosen.

### Speed badge

When the Apple II isn't running at normal speed, an amber badge next to the
disk lights shows how fast it is, e.g. **2X** or **0.5X**. At 1X there's no
badge. Change the speed in <span class="kbd">SYS</span> → **SPEED**; see
[System Settings](system.md#system-settings).

### Hints {#hints}

The first time you come across something that isn't obvious, a hint pops up to
explain it: a bubble with an arrow pointing at the button or area, a frame
round it, and sometimes a hand showing what to do (tap, hold, slide or pinch).
For example, the first time you pick **INPUT → CONTROLLER**, a hint points at
both strips and says why they're empty.

- Each hint shows **once**. Tap anywhere, or press a button on a controller,
    to close it; what you tapped still happens. It also goes by itself after
    30 seconds, or when you leave that screen
- One hint at a time. If a screen has several, the next comes a moment after
    the last one goes
- Hints show only for the screen in front: never through a menu, a popup or
    a screen laid over another
- <span class="kbd">HELP</span> → **HINTS** turns them **ON** or **OFF**.
    They start on
- <span class="kbd">HELP</span> → **RESET HINTS** shows every hint again, as
    if you were new

Where you'll meet them:

- **Playing** - the strips in each **INPUT** mode (and that a controller
    works alongside **TOUCHSCREEN**), Words' bar, word wheel, words on the
    screen, your own words and word lists, the keyboard button, resizing the
    Apple's screen, the drive lights (swapping disks, a write-protected disk),
    saving, picking up where you left off, the speed badge, and dragging the
    toolbar when some of its buttons are cut off
- **The disk library** - building your cards, FIND, the A-Z strip, a changed
    folder, ☰ LIST, title pages (BOOT, D1 / D2, MOVE TO TITLE, a picture, a
    game's saves, compilations), and the ⬇ in the Asimov Library
- **The file list** - holding a folder or disk to select it, and what you
    can do with what's selected
- **Programs on this disk** - moving programs onto the card, the ✓ / ! / ?
    buttons, the file picker they open, and SAVE
- **Save States** - SELECT for deleting several, and EXPORT DISKS
- **The custom input editor** - the TOUCHSCREEN and CONTROLLER views,
    dragging controls onto the strips, changing and renaming them, ⇧ SHIFT and
    CTRL keys, ARRANGE, setting controller buttons, the ⚙ on the D-pad and
    sticks, and SAVE
- **ROM Setup** - SELECT FOLDER, what a red ROM means, RESCAN, and **HELP
    ›**, which opens [ROM Setup](system.md#rom-setup) here
- **Popups** - which disk to start, ORIGINAL NAME, programs not yet listed,
    and a pasted line that's too long
