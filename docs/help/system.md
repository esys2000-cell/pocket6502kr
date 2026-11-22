Tap <span class="kbd">SYS</span> on the toolbar:

<div class="screenshot"><img alt="The SYS menu open over A Question of Scruples' title screen: RESET, POWER OFF, then SPEED 1X, AUDIO S 100% MB 100%, MODEL IIe Enhanced and ROMS USER SUPPLIED" src="screenshots/35-sys-menu.jpg"/></div>

<p class="caption">Above: The SYS menu, playing <strong>A Question of Scruples</strong>. This machine has no ports item.</p>

<table class="gesture-table">
<tr><th>Item</th><th>What it does</th></tr>
<tr><td>RESET</td><td>Restarts the machine and the game in its drives. If the machine isn't running yet, it starts it</td></tr>
<tr><td>POWER OFF</td><td>Switches the machine off and goes back to the start screen. What's in the drives stays there, and what the game wrote to it is saved to your files first, so you can swap disks with nothing running. Greyed out when nothing is running. See <a href="#power-off">Switching off</a></td></tr>
<tr><td>SPEED &gt;</td><td>How fast the machine runs, such as 0.5X, 1X (normal), 2X or 3X; your machine's page lists its speeds. Your choice is remembered, and loading a save state brings back the speed it was saved at. When it isn't normal, the toolbar shows it in amber, e.g. <strong>2X</strong></td></tr>
<tr><td>FAST LOADING</td><td>On the C64 and the Atari, whose tapes and disks can take minutes to load. <strong>ON</strong>: while the machine is loading from tape or disk, it runs as fast as your phone can, with the sound off, so a game is ready in seconds. Some games load again while you play, for example their next level; those loads are fast too. <strong>OFF</strong> (the default): loading runs at the speed set in <strong>SPEED</strong> (1X is the real machine's speed), so you hear the music some games play while they load. Kept until you change it</td></tr>
<tr><td>AUDIO &gt;</td><td>MUTE and the SPEAKER volume, plus the machine's sound card where it has one (see your machine's page)</td></tr>
<tr><td>Ports &gt;</td><td>On a machine with ports for a joystick, mouse or paddles, named as on the machine: what's plugged into each. Your machine's page lists them</td></tr>
<tr><td>MODEL &gt;</td><td>Every model of every machine, under its maker (APPLE, COMMODORE, ATARI); your machines' pages list them. The new model starts switched off: a game that was running is switched off first, as with <strong>POWER OFF</strong>. Tap <strong>RESET</strong> or <strong>BOOT</strong> a game to start it</td></tr>
<tr><td>ROMS &gt;</td><td>Opens <a href="#roms">ROM Setup</a></td></tr>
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
the [library](library.md) and tap **BOOT** to start afresh.

## ROM files {#roms}

Pocket6502 doesn't include any machine's ROMs; you supply your own. Only use
ROMs from hardware you own. The Atari 8-bit needs none: it runs on AltirraOS
and Altirra BASIC, free replacements built in, and uses Atari's own when you
have them. The **ROM SETUP** screen opens by itself whenever the model you've
chosen is missing ROMs, and you can open it any time with
<span class="kbd">SYS</span> → **ROMS**, which says **USER SUPPLIED**, or
**BUILT IN** on an Atari with none of its own. Each machine's page lists the
files it needs: [Apple II](apple-ii.md#roms) (and the IIgs),
[Commodore 64](commodore-64.md#roms) and [Atari 8-bit](atari-8-bit.md#roms).

<div class="screenshot"><img alt="ROM Setup screen with numbered callouts: 1 by the title and HELP ›, above the instructions and the ROM folder, 2 beside the APPLE II models II, II Plus, IIe Original and IIe Enhanced, all READY, 3 on the row of buttons CHANGE FOLDER, RESCAN and CLOSE, 4 on the ROM list, which starts with APPLE II, its models, its MACHINE ROMS (Apple2.rom, Apple2_Plus.rom, Apple2e.rom, Apple2e_Enhanced.rom) and its CHARACTER ROMS, every one PRESENT" src="screenshots/09-rom-setup-annotated.jpg"/></div>

<p class="caption">Above: ROM SETUP with the ROMs for every model found. <strong>HELP ›</strong> opens this section.</p>

<ul class="callout-list">
<li><strong>Instructions</strong> - what the screen needs from you. <strong>HELP ›</strong>, next to the title, opens this section of the help</li>
<li><strong>Models</strong> - under each machine's heading, its models: READY, or MISSING while one of the ROMs it needs is</li>
<li><strong>Buttons</strong> - SELECT FOLDER (or CHANGE FOLDER), RESCAN and CLOSE. Back also closes the screen</li>
<li><strong>ROM list</strong> - every ROM file, its size, what it's for, and its status</li>
</ul>

### Setting up ROMs

1. Put your ROM files in a folder on your device, e.g. in Downloads
2. Tap **SELECT FOLDER** and choose that folder
3. Pocket6502 looks for the file names your machine's page lists (upper or
    lower case doesn't matter). Each file must be exactly the right size and
    match the known ROM exactly; dates and other file details don't matter.
    Each ROM shows **PRESENT**, **MISSING**, **WRONG SIZE** (the file is the
    wrong length) or **WRONG HASH** (the right length, but different contents:
    a different ROM or version). An Atari ROM you don't have shows what runs
    instead, **ALTIRRAOS** or **ALTIRRA BASIC**

The list is grouped by machine (**APPLE II**, **APPLE IIgs**, **COMMODORE 64**,
**ATARI 8-BIT**).
Under each machine's name are its models, each READY or MISSING, then its
ROMs, grouped into **MACHINE ROMS**, **CHARACTER ROMS** and, where
the machine has them, **CONTROLLER FIRMWARE** (needed for disk drives and hard
disks). You need the ROMs for at least one model to start.

A ROM with the right contents but a different name isn't recognized: rename
it. To check a file yourself, run <span class="kbd">sha256sum</span> (Linux),
<span class="kbd">shasum -a 256</span> (macOS) or <span class="kbd">certutil
-hashfile &lt;file&gt; SHA256</span> (Windows) on it and compare the result
with the SHA-256 on your machine's page.

<div class="tip">Added more ROM files? Pocket6502 checks your ROM folder again
each time it starts a model, so they're picked up automatically. Tap
<strong>RESCAN</strong> to check straight away.</div>

<div class="warn">If the ROM folder can't be read (for example after it was moved),
Pocket6502 keeps using the ROMs it already has and tells you. Choose the folder
again with <strong>CHANGE FOLDER</strong>.</div>
