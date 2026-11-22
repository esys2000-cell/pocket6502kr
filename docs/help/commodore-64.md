Pocket6502 emulates the **Commodore 64** (the default, PAL), the **C64 NTSC**
(the American machine, 60 pictures a second) and the **C64C**, the later model
with the newer 8580 sound chip. Choose the model in
<span class="kbd">SYS</span> → **MODEL**. Every C64 game starts on the model
you used last.

<div class="screenshot"><img alt="SYS → MODEL over the C64's blue start screen: SYSTEM at the top, then under APPLE: II, II Plus, IIe Original, IIe Enhanced and IIgs; under COMMODORE: C64 marked ACTIVE, C64 NTSC and C64C; then the ATARI heading" src="screenshots/c64-05-model.jpg"/></div>

<p class="caption">Above: <strong>MODEL</strong> lists every machine under its maker; the C64s are under <strong>COMMODORE</strong>.</p>

## ROMs {#roms}

The files [ROM Setup](system.md#roms) looks for on the C64. Sizes are in
bytes. Each is the same chip MAME has (the same contents), under the name
shown here. Every model needs the first three; the drive's is needed only
with a disk in drive 8.

<table class="gesture-table rom-table">
<tr><th>File</th><th>Size</th><th>Needed for</th><th>SHA-256</th></tr>
<tr><td>basic-901226-01.bin</td><td>8,192</td><td>BASIC</td><td class="hash">89878cea0a268734696de11c4bae593eaaa506465d2029d619c0e0cbccdfa62d</td></tr>
<tr><td>kernal-901227-03.bin</td><td>8,192</td><td>KERNAL</td><td class="hash">83c60d47047d7beab8e5b7bf6f67f80daa088b7a6a27de0d7e016f6484042721</td></tr>
<tr><td>chargen-901225-01.bin</td><td>4,096</td><td>Characters</td><td class="hash">fd0d53b8480e86163ac98998976c72cc58d5dd8eb824ed7b829774e74213b420</td></tr>
<tr><td>dos1541ii-251968-03.bin</td><td>16,384</td><td>Drive 8 (a 1541-II)</td><td class="hash">326c289c38753323d7e8167897447cf61ef35189d82eb8d75210ece949adda7c</td></tr>
</table>

<div class="screenshot"><img alt="ROM SETUP with the ROM list scrolled to COMMODORE 64, its models C64, C64 NTSC and C64C all READY under the heading, then MACHINE ROMS basic-901226-01.bin and kernal-901227-03.bin, CHARACTER ROMS chargen-901225-01.bin, CONTROLLER FIRMWARE dos1541ii-251968-03.bin for DRIVE 8 (1541-II), all PRESENT" src="screenshots/c64-07-rom-setup.jpg"/></div>

<p class="caption">Above: The C64's four ROMs in ROM SETUP, under <strong>COMMODORE 64</strong>.</p>

## Files it takes {#files}

<table class="gesture-table">
<tr><th>Files</th><th>What they are</th></tr>
<tr><td><em>.d64</em>, <em>.g64</em></td><td>Floppy disks, for drive 8</td></tr>
<tr><td><em>.tap</em></td><td>Tapes, recorded from the real tape: they play on the tape deck, with its light</td></tr>
<tr><td><em>.t64</em></td><td>Tape archives: the programs off a tape, which load at once with no tape playing and no light. Their cards say <strong>T64</strong></td></tr>
<tr><td><em>.prg</em>, <em>.p00</em></td><td>Programs on their own, not on a disk</td></tr>
<tr><td><em>.crt</em></td><td>Cartridges</td></tr>
</table>

Any of these can also be in a *.zip* or *.gz*.

## Drives {#drives}

<table class="gesture-table">
<tr><th>Drive</th><th>Takes</th><th>On the toolbar</th></tr>
<tr><td>8</td><td>A floppy disk. A disk you put in while a game runs goes in at once</td><td>Light, WRITE PROTECT</td></tr>
<tr><td>TAPE</td><td>A tape</td><td>Light, the <a href="#tape-deck">tape deck's keys</a></td></tr>
<tr><td>PRG</td><td>A program, which the C64 loads straight into its memory as it starts</td><td>No light</td></tr>
<tr><td>CART</td><td>A cartridge</td><td>No light</td></tr>
</table>

What you put in PRG or CART while a game runs takes effect at the next start
or RESET. A **.tap** put in TAPE goes straight into the tape deck, as a cassette
does, and the game runs on; a **.t64** isn't a recording, so it waits for the
next start or RESET too.

<div class="screenshot"><img alt="The toolbar: SYS, SAVES, LIBRARY, INPUT, VIEW and the keyboard button, then the drives: 8 with its light on, TAPE with its light off, and T00, the track drive 8 is on" src="screenshots/c64-03-drive-lights.jpg"/></div>

<p class="caption">Above: Drive <strong>8</strong>'s light on while the disk loads, and the tape deck's light off.</p>

## The tape deck {#tape-deck}

The C64's tape deck, the datasette, has keys like a cassette recorder. While a
game runs with a tape in, tap the **TAPE** light to see them in one row at the
top of its menu:

<table class="gesture-table">
<tr><th>Key</th><th>What it does</th></tr>
<tr><td>▶ PLAY</td><td>Plays the tape, for the C64 to load from. When a tape game starts, PLAY is already down</td></tr>
<tr><td>■ STOP</td><td>Stops the tape</td></tr>
<tr><td>◀◀ REWIND</td><td>Winds the tape back. It stops by itself at the start</td></tr>
<tr><td>▶▶ FORWARD</td><td>Winds the tape on. It stops by itself at the end</td></tr>
<tr><td>The counter</td><td>Where the tape is, from 000 to 999, as the real deck's counter shows it, at the end of the row. Tap it to set it back to 000</td></tr>
</table>

The keys latch, as the real deck's do: the one that's down sits pushed in
until STOP lifts it, or the tape's end does. Unlike the other menus, this one
doesn't pause the game, so you can watch the counter move.

<div class="screenshot"><img alt="The TAPE light's menu open over a game loading from tape: under the word TAPE, ▶ pushed in and darker, ■, ◀◀ and ▶▶ standing up beside it, and the counter at 007; below, TAPE-DECK-TEST.tap marked IN DRIVE, two .T64 tapes and BROWSE FILES. Behind it the C64 shows PART ONE and READY FOR INPUT" src="screenshots/c64-10-tape-deck.jpg"/></div>
<p class="caption">Above: PLAY down while the tape loads, the counter at 007.</p>

A key down doesn't mean the tape is moving. The C64 runs the deck's motor
itself, only while it reads the tape; the **TAPE** light on the toolbar is on
while it does. So PLAY stays down after a load, the tape still, and the game's
next load starts it again with no key to press.

To change tapes during play, as a game's "insert side 2" asks, pick another
**.tap** in the TAPE light's menu: it goes into the deck with no key down and
the counter at 000. Press ▶ PLAY when the game asks.

As on the real deck, **press ■ STOP before ◀◀ or ▶▶** when PLAY is down: the
C64 starts the motor only when it sees the keys let go and one pressed again.
After REWIND or STOP, the C64 asks for PLAY again (PRESS PLAY ON TAPE).

Most tape games load once. Some load each level from the tape as you reach it,
and some need the tape rewound to start again after GAME OVER: that's what
the keys are for. A game's instructions may say where a level starts on the
counter, for example "level 2 starts at 042": rewind to the start, tap
**COUNTER** to set it to 000, then wind on to 042.

With [FAST LOADING](system.md) on, a load from the tape runs as fast as your
phone can, as usual.

## What starts {#what-starts}

When the C64 starts, the first of these that has something in it starts:

1. **CART**: the cartridge starts itself
2. **PRG**: the program runs
3. **8**: the disk's first program loads and runs
4. **TAPE**: the tape loads and runs

[START A PROGRAM](library.md#start-a-program) runs a program you choose from
the disk in drive 8 instead. The C64 says why when it can't start what's in:

<table class="gesture-table">
<tr><th>The message</th><th>What to do</th></tr>
<tr><td>A program doesn't start with a cartridge in.</td><td>Take the cartridge out to run it</td></tr>
<tr><td>A program starts with a disk or a tape in for it, not both.</td><td>Take one of them out</td></tr>
<tr><td><em>Name</em> is on a disk, and drive 8 hasn't got one in.</td><td>Put the disk in drive 8</td></tr>
<tr><td>The C64 can't open <em>file</em>: a file name with " in it doesn't fit its command line.</td><td>Rename the file</td></tr>
</table>

## Zipped disks stay write-protected {#always-protected}

The C64 runs a zipped disk from an unzipped copy, so what a game writes
wouldn't reach the zip. Drive 8's WRITE PROTECT stays on for it. To save games
on the disk, unzip it and put the unzipped disk in the drive.

## Programs on a disk {#programs}

[PROGRAMS ON DISK](library.md#programs-on-disk) reads *.d64* disks (and a
*.zip* or *.gz* holding one). Its programs, shown as **Program**, can be
started with START A PROGRAM; the disk's other files (SEQ, USR and REL) are
data. A *.g64* can't be read.

## The library {#library}

The C64 has no built-in list of games, so each card is named from its file.
Disk sets named as collections write them, such as *Elite (Disk 1 of 2)*, are
grouped into one card. There's no online library for the C64.

## The keyboard {#keyboard}

The on-screen keyboard has the C64's keys in its own rows, with F1, F3, F5
and F7 below them.

<div class="screenshot"><img alt="The full keyboard at 45% over the C64's start screen, COMMODORE 64 BASIC V2, 64K RAM SYSTEM 38911 BASIC BYTES FREE, READY.: ← and the number row with £, HOM and DEL, the colours BLK to YEL and RVS ON, RVS OFF under 1 to 0; CTL, Q to P, @, *, ↑ and RST; R/S, S/L, A to L, :, ;, = and RET; C=, SHF, Z to /, SHF and the cursor keys; F1, F3, F5, F7 and SPACE. Each letter key shows its C= graphic on the left and its SHIFT graphic on the right: ├ and ● on Q, ┌ and ♠ on A. The opacity button shows 45%" src="screenshots/c64-02-keyboard.jpg"/></div>

<p class="caption">Above: The C64's keyboard over its screen. Short names fit the keys: R/S is RUN/STOP, S/L SHIFT LOCK, RST RESTORE, HOM CLR/HOME and DEL INST/DEL.</p>

<table class="gesture-table">
<tr><th>Key</th><th>What to know</th></tr>
<tr><td>RUN/STOP</td><td>Stops a BASIC program. Hold it and tap RESTORE to stop most programs and clear the screen</td></tr>
<tr><td>RESTORE</td><td>See RUN/STOP</td></tr>
<tr><td>C=</td><td>The Commodore key. With another key, the graphic on the key's left side; C= and SHIFT together switch between capitals with graphics and lowercase</td></tr>
<tr><td>SHIFT, CTRL</td><td>With another key, e.g. SHIFT+1 for <span class="kbd">!</span>, or CTRL+2 for white</td></tr>
<tr><td>SHIFT LOCK</td><td>Stays down until you tap it again, as on the C64. A bar shows on it while it's down, and the SHIFT graphic on each key lights</td></tr>
<tr><td>F1, F3, F5, F7</td><td>With SHIFT they're F2, F4, F6 and F8</td></tr>
<tr><td>CRSR ↓, CRSR →</td><td>The C64's two cursor keys. With SHIFT they go up and left</td></tr>
<tr><td>CLR/HOME</td><td>Moves the cursor to the top left; with SHIFT, clears the screen</td></tr>
<tr><td>INST/DEL</td><td>Deletes; with SHIFT, makes room to insert</td></tr>
<tr><td>£, ↑, ←</td><td>The C64's own keys. ← is at the top left, not a cursor key</td></tr>
</table>

Letters type as capitals, as the C64 shows them when it starts.

### What the keys show {#key-fronts}

Each key shows what the real C64's key has printed on its front, drawn from
your character ROM: the graphic C= types on the left, the one SHIFT types on
the right, and on 1 to 0 the colours and RVS ON / RVS OFF that CTRL types.
They show once the C64 is the model in SYS → MODEL and its ROMs are in
[ROM SETUP](#roms), even before it starts; without the ROMs the keys are plain.

- C=, SHIFT and CTRL can be tapped for the next key, held while you tap
    others, or held on their own until a bar shows to lock them for a row
    of graphics or colours: see [CTRL, ⇧ and the other keys you
    hold](input.md#modifiers)
- While C=, SHIFT or CTRL is down, the graphics or words printed for it
  light up on every key
- The keys never change, as a real keyboard's printing doesn't. After C=
  and SHIFT switch the C64 to lowercase, SHIFT types capitals, though the
  keys still show its graphics: the screen shows which case you're in

### In Split {#split-keys}

In [Split](input.md#split):

<table class="gesture-table">
<tr><th>Layer</th><th>Left strip</th><th>Right strip</th></tr>
<tr><td>ABC</td><td>A to M, then <strong>CTRL</strong> and <strong>RUN/STOP</strong></td><td>N to Z, then <strong>SHF</strong> (SHIFT) and <strong>C=</strong></td></tr>
<tr><td>KEYS</td><td>F1, F3, RESTORE, F5, F7, CLR/HOME, <strong>S/L</strong> (SHIFT LOCK) and INST/DEL, then the cursor keys near your thumb, all four directions</td><td><span class="kbd">&amp; @ % ← [ ] £</span></td></tr>
</table>

That's the A–Z letter layout. In TUNED, all four of the ABC layer's machine
keys are on the right strip ([Letter layouts](input.md#letter-layouts)).

### Your own keyboard {#physical-keys}

With a USB or Bluetooth keyboard ([Physical Keyboard &amp; Mouse](input.md#physical-keyboard)),
each key is the C64 key in its place, not the character printed on it. So
SHIFT+2 gives the C64's <span class="kbd">"</span>, as on a real C64, and the
keys right of L and P are the C64's:

<table class="gesture-table">
<tr><th>Your keyboard</th><th>On the C64</th></tr>
<tr><td>Letters, numbers, Space, Enter</td><td>The same keys</td></tr>
<tr><td><span class="kbd">`</span></td><td>←</td></tr>
<tr><td><span class="kbd">-</span> and <span class="kbd">=</span></td><td><span class="kbd">+</span> and <span class="kbd">-</span></td></tr>
<tr><td><span class="kbd">[</span> and <span class="kbd">]</span></td><td><span class="kbd">@</span> and <span class="kbd">*</span></td></tr>
<tr><td><span class="kbd">;</span>, <span class="kbd">'</span> and <span class="kbd">\</span></td><td><span class="kbd">:</span>, <span class="kbd">;</span> and <span class="kbd">=</span></td></tr>
<tr><td>Insert</td><td>£</td></tr>
<tr><td>Delete</td><td>↑</td></tr>
<tr><td>Backspace</td><td>INST/DEL</td></tr>
<tr><td>Home</td><td>CLR/HOME</td></tr>
<tr><td>Esc</td><td>RUN/STOP</td></tr>
<tr><td>Page Up</td><td>RESTORE</td></tr>
<tr><td>Tab</td><td>CTRL</td></tr>
<tr><td>Left Ctrl</td><td>C=</td></tr>
<tr><td>Caps Lock</td><td>SHIFT LOCK: the same key as the one on the screen, which lights</td></tr>
<tr><td>Arrow keys</td><td>The cursor keys, all four ways</td></tr>
<tr><td>F1 to F8</td><td>F1 to F8</td></tr>
</table>

## Typing: Words and Paste {#typing}

- [Words](input.md#words) has the C64's own [word list](input.md#word-lists),
    **C64 BASIC**: its commands, and disk commands such as
    <span class="kbd">LOAD"$",8</span> and <span class="kbd">LOAD"*",8,1</span>.
    While it's on, its commands come before English words
- Its lines, typed in Words or pasted, take at most **80** characters (two
    screen rows), the most BASIC takes
- [Paste](input.md#paste) runs the C64 at 300%. See [Pasting C64 listings](#paste)
    below
- Tapping words on the screen reads text the C64 draws with its own
    characters; a game's own font can't be read

### Pasting C64 listings {#paste}

Paste reads text the way C64 listings on the web write it (VICE's
<code>petcat</code> style), and types each piece with the key that gives it
on a real C64:

<table class="gesture-table">
<tr><th>Written</th><th>Typed</th></tr>
<tr><td><span class="kbd">{clr}</span>, <span class="kbd">{home}</span>, <span class="kbd">{down}</span>, <span class="kbd">{rvs on}</span>, <span class="kbd">{wht}</span>, <span class="kbd">{f1}</span></td><td>The control key it names; inside quotes the C64 shows it as its reversed graphic, as when you type it</td></tr>
<tr><td><span class="kbd">{CBM-A}</span>, <span class="kbd">{SHIFT-A}</span></td><td>That key with C= or SHIFT: its graphic</td></tr>
<tr><td><span class="kbd">{3 down}</span>, <span class="kbd">{space*10}</span></td><td>The code that many times</td></tr>
<tr><td><span class="kbd">{147}</span>, <span class="kbd">{$93}</span></td><td>The code by number, decimal or hex</td></tr>
<tr><td><span class="kbd">♥</span>, <span class="kbd">π</span>, <span class="kbd">▒</span>, <span class="kbd">━</span>, <span class="kbd">£</span></td><td>The C64 graphic Unicode has for it</td></tr>
<tr><td><span class="kbd">\</span>, <span class="kbd">^</span>, <span class="kbd">_</span></td><td>£, ↑ and ←, as listings write them in plain text</td></tr>
</table>

A code the C64 has no key for, or a name it doesn't know, is left out, and
the preview names it (<strong>NO SUCH C64 CODE</strong>). A brace with no
closing brace is just a brace, which the C64 hasn't got either.

Letters type as the C64 shows them when you paste:

- **Capitals with graphics** (as it starts): both cases type the letter. Tick
  **CAPITALS ARE SHIFTED** for a listing that writes the SHIFT graphics as
  capitals, as <code>petcat</code> does: then <span class="kbd">PRINT</span>
  types graphics and <span class="kbd">print</span> the letters
- **Lowercase** (after C= and SHIFT): a capital types with SHIFT, as you'd type it

## Control ports {#ports}

The C64 has two control ports. <span class="kbd">SYS</span> →
**CONTROL PORTS** chooses what's plugged into each. Its row in the menu shows
both ports, port 1 first: **– · JOY** is nothing in port 1 and the joystick in
port 2.

<div class="screenshot"><img alt="The SYS menu in Split: RESET, POWER OFF, SPEED 1X, FAST LOADING OFF, AUDIO 100%, CONTROL PORTS – · JOY, MODEL C64 and ROMS USER SUPPLIED, with the ABC layer's keys on both sides" src="screenshots/c64-04-sys-menu.jpg"/></div>

<p class="caption">Above: The C64's SYS menu. <strong>– · JOY</strong>: port 1 empty, the joystick in port 2.</p>

<div class="screenshot"><img alt="SYS → CONTROL PORTS: CONTROL PORT 1 NOTHING and CONTROL PORT 2 JOYSTICK" src="screenshots/c64-06-control-ports.jpg"/></div>

<p class="caption">Above: Tap a port to choose what's in it.</p>

<table class="gesture-table">
<tr><th>Device</th><th>What it is</th></tr>
<tr><td>JOYSTICK</td><td>A joystick with one fire button. It starts in <strong>CONTROL PORT 2</strong>, which most games read</td></tr>
<tr><td>1351 MOUSE</td><td>Commodore's mouse, with a left and a right button</td></tr>
<tr><td>PADDLES</td><td>A paddle: a knob you turn, with a fire button</td></tr>
<tr><td>NOTHING</td><td>An empty port. <strong>CONTROL PORT 1</strong> starts empty</td></tr>
</table>

If a game's joystick does nothing, try it in the other port.

The ports stay as you leave them, for every game. If a profile on the strips
has a control that nothing in a port takes (a joystick with no JOYSTICK in
either port, a touchpad without the 1351 MOUSE, a DIAL without the PADDLES),
an amber [hint](getting-started.md#hints) on it says so, once. It goes when
you plug the device in.

## Controller {#controller}

With no profile in use, a [controller](input.md#controller) uses the built-in
**Gamepad** profile:

<table class="gesture-table">
<tr><th>Controller</th><th>On the C64</th></tr>
<tr><td>Left stick</td><td>The joystick</td></tr>
<tr><td>D-pad</td><td>The cursor keys</td></tr>
<tr><td>A, B</td><td>The joystick's fire button, FIRE</td></tr>
<tr><td>START, SELECT</td><td>RETURN and RUN/STOP</td></tr>
</table>

## Mouse and paddles {#mouse-paddles}

With the **1351 MOUSE** in a port, the C64's screen is its touchpad: drag
to move the pointer, tap to click the left button. **LEFT BUTTON** and
**RIGHT BUTTON** controls on the strips are its two buttons, held while your
thumb is on them. With a USB or Bluetooth mouse, click the C64's screen to
give your mouse to the 1351: your mouse's left and right buttons are the
1351's. <span class="kbd">F12</span>, or a button the 1351 hasn't got, gets
it back.

With **PADDLES** in a port, a **DIAL** control turns the paddle: circle your
finger around it, and the paddle turns as far as your finger goes. The whole
way is 300°; it stops at both ends, as a real paddle's knob does, and you feel
a tick as it turns and a bump at each end (with
[haptics](input.md#haptics) on). **PADDLE FIRE** is its button.

<div class="screenshot"><img alt="Arkanoid on the C64 with the Paddles profile: the DIAL on the left, its needle pointing up and DIAL written inside the ring, PADDLE FIRE on the right, and RUN/STOP, F1, SPACE and RETURN at the top" src="screenshots/c64-08-paddles.jpg"/></div>

<p class="caption">Above: <strong>Arkanoid</strong> with the PADDLES in a port. Turn the DIAL to move the bat.</p>

The controls editor's **MOUSE OR PADDLES** row has TOUCHPAD, LEFT BUTTON and
RIGHT BUTTON for the mouse, and DIAL and PADDLE FIRE for the paddles.

## Built-in profiles {#builtin-profiles}

Joystick, Mouse and Paddles have RUN/STOP, F1, SPACE and RETURN beside their
controls, the keys games most often ask for:

<table class="gesture-table">
<tr><th>Profile</th><th>What it has</th></tr>
<tr><td>Gamepad</td><td>A controller's buttons only (see <a href="#controller">Controller</a>)</td></tr>
<tr><td>Joystick</td><td>A joystick and its <strong>FIRE</strong> button</td></tr>
<tr><td>Mouse</td><td>A touchpad, and LEFT BUTTON and RIGHT BUTTON side by side. Put the 1351 MOUSE in a port first</td></tr>
<tr><td>Paddles</td><td>A DIAL and PADDLE FIRE. Put the PADDLES in a port first</td></tr>
</table>

[Built-in game profiles](profiles.md#builtin-profiles) for the C64. Both play
with the joystick in **CONTROL PORT 2**, as it starts:

<table class="gesture-table">
<tr><th>Profile</th><th>What it has</th></tr>
<tr><td>Elite</td><td>The joystick flies the ship and FIRE is the laser. Left: SPACE and ? for speed, the four views (F1 also launches from the station), J jump, H hyperspace, C and P for the docking computer, D and O for the charts. Right: T, M and U for missiles, E for the ECM, ← for the escape pod, and 1 to 9 for the screens when docked</td></tr>
<tr><td>The Last Ninja</td><td>The joystick and FIRE, SPACE to change weapon, F3 and F5 to change the object you hold, F7 to pause and F1 for the sound</td></tr>
</table>

<div class="screenshot"><img alt="A C64 game's title picture with the Joystick profile: the joystick on the left, with eight arrows round it like a compass, FIRE on the right, and RUN/STOP, F1, SPACE and RETURN at the top" src="screenshots/c64-01-joystick.jpg"/></div>

<p class="caption">Above: The <strong>Joystick</strong> profile. The C64's joystick has one fire button, so the controls editor offers one <strong>FIRE</strong>.</p>

## Speed and sound {#speed}

[SPEED](system.md) offers 0.5X, 1X (normal), 2X or 3X.

[FAST LOADING](system.md), when ON, runs a tape or disk load as fast as your
phone can, with the sound off, so a game that takes minutes at the C64's speed
loads in seconds. It's OFF to start with. A game that reads its disk while you
play, such as for its next level, also pauses its sound and runs flat out for
that moment. When the C64 shows FOUND, it waits a few seconds before loading
a tape; that wait isn't sped up.

[AUDIO](system.md) has MUTE and SPEAKER, the volume of the C64's sound chip.
The C64 has no sound card to add.

## The picture {#picture}

- [VIDEO](view.md) chooses the C64's colours: **COLODORE** (the default),
    measured from real C64s and the closest to what they showed; **PEPTO**,
    the colours many emulators showed before; **VICE**, the emulator's own,
    which this app showed before there was a choice; or **AMBER** or
    **GREEN**, a monochrome monitor. The change shows at once, while the game
    runs. Your choice is the C64's own: the Apple II keeps its own
- [BORDER](view.md) shows or hides the C64's border, the frame round its
    screen in a colour the program picks

## RESET {#reset}

<span class="kbd">SYS</span> → **RESET** starts the C64 again, with the game
it started with.
