Pocket6502 emulates three models of the Commodore 64:

- **C64** - the Commodore 64 sold in Europe (PAL). This is the default.
- **C64 NTSC** - the American Commodore 64. It draws 60 pictures a second.
- **C64C** - the later model. It has the newer 8580 sound chip.

To choose one, tap <span class="kbd">SYS</span> → **MODEL**, then tap the
model. Every C64 game starts on the model you used last.

<div class="screenshot"><img alt="SYS → MODEL open over the C64's blue start screen. The list has SYSTEM at the top, then under APPLE: II, II Plus, IIe Original, IIe Enhanced and IIgs. Callout 1 is beside the COMMODORE heading, with C64, C64 NTSC and C64C under it. Callout 2 is beside ACTIVE, on the C64's row. The ATARI heading is at the bottom" src="screenshots/c64-05-model-annotated.jpg"/></div>

<p class="caption">Above: The <strong>MODEL</strong> list.</p>

<ul class="callout-list">
<li><strong>COMMODORE</strong> - the three C64 models are under this heading</li>
<li><strong>ACTIVE</strong> - marks the model in use. Here it's the C64</li>
</ul>

## ROMs {#roms}

The C64 needs your own copies of its ROM chips. [ROM Setup](system.md#roms)
looks for the ROMs in this table. Each is the same chip MAME has, with the
same contents. Your files can have any names: each ROM is recognized by its
size and SHA-256. Sizes are in bytes.

<table class="gesture-table rom-table">
<tr><th>File</th><th>Size</th><th>Needed for</th><th>SHA-256</th></tr>
<tr><td>basic-901226-01.bin</td><td>8,192</td><td>BASIC</td><td class="hash">89878cea0a268734696de11c4bae593eaaa506465d2029d619c0e0cbccdfa62d</td></tr>
<tr><td>kernal-901227-03.bin</td><td>8,192</td><td>KERNAL</td><td class="hash">83c60d47047d7beab8e5b7bf6f67f80daa088b7a6a27de0d7e016f6484042721</td></tr>
<tr><td>chargen-901225-01.bin</td><td>4,096</td><td>Characters</td><td class="hash">fd0d53b8480e86163ac98998976c72cc58d5dd8eb824ed7b829774e74213b420</td></tr>
<tr><td>dos1541ii-251968-03.bin</td><td>16,384</td><td>Drive 8 (a 1541-II)</td><td class="hash">326c289c38753323d7e8167897447cf61ef35189d82eb8d75210ece949adda7c</td></tr>
</table>

- Every model needs the first three files.
- The drive's file is only needed when there's a disk in drive 8.

<div class="screenshot"><img alt="ROM SETUP with the list scrolled to COMMODORE 64. Callout 1 is beside the three models under the heading: C64 READY, C64 NTSC READY and C64C READY. Below them are the files basic-901226-01.bin and kernal-901227-03.bin under MACHINE ROMS, chargen-901225-01.bin under CHARACTER ROMS, and dos1541ii-251968-03.bin under CONTROLLER FIRMWARE, each marked PRESENT. Callout 2 is beside PRESENT on the BASIC file's row. Callout 3 is on the drive file's row, beside DRIVE 8 (1541-II). Below it the ATARI 8-BIT section begins" src="screenshots/c64-07-rom-setup-annotated.jpg"/></div>

<p class="caption">Above: The C64's four ROMs in <strong>ROM SETUP</strong>.</p>

<ul class="callout-list">
<li><strong>READY</strong> - each model whose ROMs are all there says READY</li>
<li><strong>PRESENT</strong> - the app found this file in your ROM folder</li>
<li><strong>DRIVE 8 (1541-II)</strong> - the drive's file, needed for disks</li>
</ul>

## Files it takes {#files}

<table class="gesture-table">
<tr><th>Files</th><th>What they are</th></tr>
<tr><td><em>.d64</em>, <em>.g64</em></td><td>Floppy disks, for drive 8</td></tr>
<tr><td><em>.nib</em></td><td>Floppy disks copied track by track from the original. They play in drive 8, but are always write-protected, so a game can't save to them. To save, use a <em>.d64</em> or <em>.g64</em> of the disk</td></tr>
<tr><td><em>.tap</em></td><td>Tapes, recorded from a real tape. They play on the tape deck, and its light comes on</td></tr>
<tr><td><em>.t64</em></td><td>Tape archives. These are the programs from a tape, without the recording. They load at once, with no tape playing and no light. Their cards in the library say <strong>T64</strong></td></tr>
<tr><td><em>.prg</em>, <em>.p00</em></td><td>Programs on their own, not on a disk</td></tr>
<tr><td><em>.crt</em></td><td>Cartridges</td></tr>
</table>

Any of these files can also be inside a *.zip* or *.gz* file.

## Drives {#drives}

The C64 has four drives. Each one takes a different kind of file.

<table class="gesture-table">
<tr><th>Drive</th><th>Takes</th><th>On the toolbar</th></tr>
<tr><td>8</td><td>A floppy disk. If you put a disk in while a game runs, it goes in straight away</td><td>A light, and WRITE PROTECT</td></tr>
<tr><td>TAPE</td><td>A tape</td><td>A light, and the <a href="#tape-deck">tape deck's keys</a></td></tr>
<tr><td>PRG</td><td>A program. The C64 loads it straight into its memory when it starts</td><td>No light</td></tr>
<tr><td>CART</td><td>A cartridge</td><td>No light</td></tr>
</table>

What happens if you put something in while a game runs:

- **PRG** or **CART** - it's used at the next start or RESET.
- **TAPE**, with a *.tap* file - it goes into the tape deck straight away,
    like putting a cassette in. The game keeps running.
- **TAPE**, with a *.t64* file - it's used at the next start or RESET,
    because a *.t64* isn't a recording you can play.

The drives are at the right end of the toolbar. Each drive with a light
shows it beside its name.

<div class="screenshot"><img alt="The toolbar: SYS, SAVES, LIBRARY, INPUT, VIEW and the keyboard button, then the drives at the right end. Drive 8 is highlighted with its light on. TAPE comes next, with its light off. Last is T00, the track drive 8 is on" src="screenshots/c64-03-drive-lights.jpg"/></div>

<p class="caption">Above: The toolbar while a disk loads. Drive <strong>8</strong>'s light is on. The <strong>TAPE</strong> light is off. <strong>T00</strong> is the track drive 8 is reading.</p>

## The tape deck {#tape-deck}

The C64's tape deck is called the datasette. It has keys like a cassette
recorder.

To see the keys:

1. Start a game with a tape in.
2. Tap the **TAPE** light on the toolbar.

The keys are in a row at the top of the menu that opens. This menu doesn't
pause the game, so you can watch the counter move.

<div class="screenshot"><img alt="The TAPE light's menu open over a game that loads from tape. Under the word TAPE is a row of keys: ▶ is pushed in and darker, and ■, ◀◀ and ▶▶ stand up beside it. Callout 1 is just left of ▶. The counter shows 007, with callout 2 just right of it. Below the keys, TAPE-DECK-TEST.tap is marked IN DRIVE, with callout 3 between the name and IN DRIVE. Then come two .T64 tapes and BROWSE FILES. Callout 4 is just above the TAPE light on the toolbar, which is off. Behind the menu, the C64 shows PART ONE and READY FOR INPUT" src="screenshots/c64-10-tape-deck-annotated.jpg"/></div>

<p class="caption">Above: The tape deck's keys while a game loads from tape.</p>

<ul class="callout-list">
<li><strong>▶ PLAY</strong> - pushed in, so it's down</li>
<li><strong>The counter</strong> - here at 007</li>
<li><strong>IN DRIVE</strong> - the tape that's in the deck</li>
<li><strong>The TAPE light</strong> - tap it to open this menu. It's on only while the tape moves</li>
</ul>

<table class="gesture-table">
<tr><th>Key</th><th>What it does</th></tr>
<tr><td>▶ PLAY</td><td>Plays the tape, so the C64 can load from it. When a tape game starts, PLAY is already down</td></tr>
<tr><td>■ STOP</td><td>Stops the tape</td></tr>
<tr><td>◀◀ REWIND</td><td>Winds the tape back. It stops by itself at the start of the tape</td></tr>
<tr><td>▶▶ FORWARD</td><td>Winds the tape on. It stops by itself at the end of the tape</td></tr>
<tr><td>The counter</td><td>Shows where the tape is, from 000 to 999, like the counter on the real deck. Tap it to set it back to 000</td></tr>
</table>

The keys stay down, as they do on the real deck. A key you press stays
pushed in until you press STOP, or until the tape reaches its end.

### Why the tape can stop with PLAY down

PLAY being down doesn't mean the tape is moving. The C64 turns the deck's
motor on and off itself. It only runs the motor while it reads the tape.
The **TAPE** light on the toolbar is on while the motor runs.

So after a load, PLAY stays down but the tape stands still. When the game
loads again, the C64 starts the motor again. You don't need to press any
key.

### Changing tapes

Some games ask you to put in another tape, for example "insert side 2".
To do that:

1. Tap the **TAPE** light.
2. Tap the other *.tap* file in the menu. It goes into the deck with no key
    down, and the counter at 000.
3. When the game asks, press **▶ PLAY**.

### Rewinding and winding on

When PLAY is down, **press ■ STOP before ◀◀ or ▶▶**. This is the same as on
the real deck. The C64 only starts the motor when it sees all keys go up
and then a key go down again.

After REWIND or STOP, the C64 asks for PLAY again. It shows PRESS PLAY ON
TAPE.

Most tape games load once. Some load each level from the tape when you
reach it. Some need the tape rewound to play again after GAME OVER. That's
what the keys are for.

A game's instructions may say where a level starts on the counter, for
example "level 2 starts at 042". To get there:

1. Rewind the tape to the start.
2. Tap the counter to set it to 000.
3. Wind on until the counter shows 042.

With [FAST LOADING](system.md) on, a load from tape runs as fast as your
phone can, as other loads do.

## What starts {#what-starts}

When the C64 starts, it looks at its drives in this order. The first one
with something in it is the one that starts:

1. **CART** - the cartridge starts itself.
2. **PRG** - the program runs.
3. **8** - the disk's first program loads and runs.
4. **TAPE** - the tape loads and runs.

To run a different program from the disk in drive 8, use
[START A PROGRAM](library.md#start-a-program).

If the C64 can't start what's in its drives, it shows a message that says
why:

<table class="gesture-table">
<tr><th>The message</th><th>What to do</th></tr>
<tr><td>A program can't start while a cartridge is in.</td><td>Take the cartridge out to run it</td></tr>
<tr><td>A program can't start with both a disk and a tape in.</td><td>Take one of them out</td></tr>
<tr><td><em>Name</em> is on a disk, but drive 8 is empty.</td><td>Put the disk in drive 8</td></tr>
<tr><td>The C64 can't open <em>file</em> because its file name contains ".</td><td>Rename the file</td></tr>
</table>

## Zipped disks stay write-protected {#always-protected}

When a disk is inside a *.zip* or *.gz* file, the C64 runs an unzipped copy
of it. Anything a game saved would go to the copy, not into the zip file. So
drive 8's **WRITE PROTECT** stays on for a zipped disk.

To save games on the disk, unzip it first. Then put the unzipped disk in
drive 8.

## Programs on a disk {#programs}

[PROGRAMS](library.md#programs-on-disk) lists what's on a *.d64*
disk. It also works on a *.zip* or *.gz* file with a *.d64* inside.

- Files shown as **Program** can be started with **START A PROGRAM**.
- The disk's other files (SEQ, USR and REL) are data, not programs.
- A *.g64* disk can't be read.

## The library {#library}

The C64 has no built-in list of games, so each card in the library is named
after its file.

Some games come on several disks, with file names such as
*Elite (Disk 1 of 2)*. The disks of a set named like this share one card.

There's no online library for the C64.

## The keyboard {#keyboard}

The on-screen keyboard has the C64's keys, in the same rows as the real
keyboard. F1, F3, F5 and F7 are in a row of their own at the bottom.

<div class="screenshot"><img alt="The full keyboard at 45% over the C64's start screen, which reads COMMODORE 64 BASIC V2, 64K RAM SYSTEM 38911 BASIC BYTES FREE, READY. The rows are: ← and the number row with £, HOM and DEL, with the colours BLK to YEL and RVS ON, RVS OFF under 1 to 0; CTL, Q to P, @, *, ↑ and RST; R/S, S/L, A to L, :, ;, = and RET; C=, SHF, Z to /, SHF and the cursor keys; F1, F3, F5, F7 and SPACE. Callout 1 is above the ← key at the top left. Callout 2 is above the 1 key, which shows BLK. Callout 3 is below F1. Callout 4 is beside the opacity button at the top right, which shows 45%" src="screenshots/c64-02-keyboard-annotated.jpg"/></div>

<p class="caption">Above: The C64's keyboard over its start screen.</p>

<ul class="callout-list">
<li><strong>←</strong> - the C64's own ← key. It isn't a cursor key</li>
<li><strong>1</strong> - BLK under the number is the colour CTRL+1 types. Each key from 1 to 0 shows its colour, or RVS ON and RVS OFF on 9 and 0</li>
<li><strong>F1</strong> - F1, F3, F5 and F7 are in the bottom row</li>
<li><strong>The opacity button</strong> - sets how see-through the keys are</li>
</ul>

Some keys have short names so they fit:

- **R/S** is RUN/STOP.
- **S/L** is SHIFT LOCK.
- **RST** is RESTORE.
- **HOM** is CLR/HOME.
- **DEL** is INST/DEL.

<table class="gesture-table">
<tr><th>Key</th><th>What to know</th></tr>
<tr><td>RUN/STOP</td><td>Stops a BASIC program. To stop most programs and clear the screen, hold RUN/STOP and tap RESTORE</td></tr>
<tr><td>RESTORE</td><td>See RUN/STOP</td></tr>
<tr><td>C=</td><td>The Commodore key. Hold it and tap a key to type the graphic on the left of that key. Press C= and SHIFT together to switch between capitals with graphics and lowercase</td></tr>
<tr><td>SHIFT, CTRL</td><td>Used with another key. For example, SHIFT+1 types <span class="kbd">!</span>, and CTRL+2 switches to white</td></tr>
<tr><td>SHIFT LOCK</td><td>Stays down until you tap it again, as on the C64. While it's down, it shows a bar, and the SHIFT graphic on each key lights up</td></tr>
<tr><td>F1, F3, F5, F7</td><td>With SHIFT, they're F2, F4, F6 and F8</td></tr>
<tr><td>CRSR ↓, CRSR →</td><td>The C64's two cursor keys. With SHIFT, they move up and left</td></tr>
<tr><td>CLR/HOME</td><td>Moves the cursor to the top left. With SHIFT, it clears the screen</td></tr>
<tr><td>INST/DEL</td><td>Deletes. With SHIFT, it makes room to insert</td></tr>
<tr><td>£, ↑, ←</td><td>Keys only the C64 has. ← is at the top left. It isn't a cursor key</td></tr>
</table>

Letters type as capitals, the way the C64 shows them when it starts.

### What the keys show {#key-fronts}

Each key shows what's printed on the front of the real C64's key. The
pictures come from your character ROM.

- **On the left** of a key is the graphic it types with C=.
- **On the right** is the graphic it types with SHIFT. For example, the Q key
    shows ├ on the left and ● on the right.
- **Under 1 to 0** are the colours CTRL types, and RVS ON and RVS OFF.

The keys show these pictures once two things are true:

- the C64 is the model chosen in SYS → MODEL, and
- its ROMs are in [ROM SETUP](#roms).

This works even before the C64 starts. Without the ROMs, the keys are plain.

Using C=, SHIFT and CTRL:

- You can tap one, then tap the key it goes with.
- You can hold one while you tap other keys.
- You can hold one on its own until a bar shows on it. This locks it, so
    you can type a row of graphics or colours. See [CTRL, ⇧ and the other
    keys you hold](input.md#modifiers).
- While C=, SHIFT or CTRL is down, the graphics or words it types light up
    on every key.

Good to know:

- The keys never change what they show, just as the printing on a real
    keyboard doesn't. After C= and SHIFT switch the C64 to lowercase, SHIFT
    types capitals, but the keys still show its graphics. Look at the C64's
    screen to see which case you're in.

### In Split {#split-keys}

In [Split](input.md#split), the C64's keys are on the two strips at the
sides of the screen:

<table class="gesture-table">
<tr><th>Layer</th><th>Left strip</th><th>Right strip</th></tr>
<tr><td>ABC</td><td>A to M, then <strong>CTRL</strong> and <strong>RUN/STOP</strong></td><td>N to Z, then <strong>SHF</strong> (SHIFT) and <strong>C=</strong></td></tr>
<tr><td>KEYS</td><td>F1, F3, RESTORE, F5, F7, CLR/HOME, <strong>S/L</strong> (SHIFT LOCK), RUN/STOP and INST/DEL. Then the cursor keys, near your thumb, in all four directions</td><td><span class="kbd">&amp; @ % ← [ ] £</span></td></tr>
</table>

This table is for the A–Z letter layout. In the TUNED layout, all four of
the ABC layer's C64 keys are on the right strip. See
[Letter layouts](input.md#letter-layouts).

### Your own keyboard {#physical-keys}

You can use a USB or Bluetooth keyboard (see
[Physical Keyboard &amp; Mouse](input.md#physical-keyboard)). Each key on it
acts as the C64 key in the same place, not as the character printed on it.

For example, SHIFT+2 types the C64's <span class="kbd">"</span>, as on a real
C64. The keys to the right of L and P are the C64's keys too.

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
<tr><td>Caps Lock</td><td>SHIFT LOCK. It's the same key as SHIFT LOCK on the screen, which lights up</td></tr>
<tr><td>Arrow keys</td><td>The cursor keys, in all four directions</td></tr>
<tr><td>F1 to F8</td><td>F1 to F8</td></tr>
</table>

## Typing: Words and Paste {#typing}

- [Words](input.md#words) has a [word list](input.md#word-lists) for the
    C64, called **C64 BASIC**. It has BASIC's commands, and disk commands
    such as <span class="kbd">LOAD"$",8</span> and
    <span class="kbd">LOAD"*",8,1</span>. While this list is on, its
    commands come before English words.
- A line you type in Words or paste can be at most **80** characters long.
    That's two rows on the C64's screen, the most BASIC takes.
- [Paste](input.md#paste) runs the C64 at 300% while it types. See
    [Pasting C64 listings](#paste) below.
- When you tap words on the screen to read them, the app can read text the
    C64 draws with its own characters. It can't read a game's own font.

### Pasting C64 listings {#paste}

C64 listings on the web often write special keys in braces, in the style of
VICE's <code>petcat</code> tool. Paste reads that style. It types each piece
with the key that gives it on a real C64:

<table class="gesture-table">
<tr><th>Written</th><th>Typed</th></tr>
<tr><td><span class="kbd">{clr}</span>, <span class="kbd">{home}</span>, <span class="kbd">{down}</span>, <span class="kbd">{rvs on}</span>, <span class="kbd">{wht}</span>, <span class="kbd">{f1}</span></td><td>The control key it names. Inside quotes, the C64 shows it as a reversed graphic, the same as when you type it</td></tr>
<tr><td><span class="kbd">{CBM-A}</span>, <span class="kbd">{SHIFT-A}</span></td><td>That key with C= or SHIFT, which types its graphic</td></tr>
<tr><td><span class="kbd">{3 down}</span>, <span class="kbd">{space*10}</span></td><td>The code, that many times</td></tr>
<tr><td><span class="kbd">{147}</span>, <span class="kbd">{$93}</span></td><td>The code with that number, in decimal or hex</td></tr>
<tr><td><span class="kbd">♥</span>, <span class="kbd">π</span>, <span class="kbd">▒</span>, <span class="kbd">━</span>, <span class="kbd">£</span></td><td>The C64 graphic that this Unicode character stands for</td></tr>
<tr><td><span class="kbd">\</span>, <span class="kbd">^</span>, <span class="kbd">_</span></td><td>£, ↑ and ←. Listings in plain text write them this way</td></tr>
</table>

Good to know:

- If a code has no key on the C64, or a name in braces isn't one the C64
    knows, Paste leaves it out. The preview shows
    <strong>NO SUCH C64 CODE</strong> for it.
- A brace with no closing brace is read as a plain brace. The C64 has no
    brace character, so that's left out too.

How letters type depends on what the C64 is showing when you paste:

- **Capitals with graphics** (how it starts) - capital and small letters
    both type the letter. Some listings, like those from <code>petcat</code>,
    write the SHIFT graphics as capital letters. For those, tick
    **CAPITALS ARE SHIFTED**. Then <span class="kbd">PRINT</span> types
    graphics, and <span class="kbd">print</span> types the letters.
- **Lowercase** (after C= and SHIFT) - a capital letter types with SHIFT,
    the same as when you type it.

## Control ports {#ports}

The C64 has two control ports, where you plug in a joystick, a mouse or
paddles. To choose what's in each port, tap <span class="kbd">SYS</span> →
**CONTROL PORTS**.

<div class="screenshot"><img alt="The SYS menu in Split, with the ABC layer's keys on both sides. The menu reads RESET, POWER OFF, SPEED 1X, FAST LOADING OFF, AUDIO 100%, CONTROL PORTS – · JOY, MODEL C64 and ROMS USER SUPPLIED. Callout 1 is on the CONTROL PORTS row, between its name and – · JOY" src="screenshots/c64-04-sys-menu-annotated.jpg"/></div>

<p class="caption">Above: The C64's <strong>SYS</strong> menu.</p>

<ul class="callout-list">
<li><strong>CONTROL PORTS</strong> - shows port 1, then port 2. <strong>– · JOY</strong> means nothing in port 1 and the joystick in port 2</li>
</ul>

Tap **CONTROL PORTS** to open it. It has one row for each port. Tap a port
to choose what's in it.

<div class="screenshot"><img alt="SYS → CONTROL PORTS: CONTROL PORT 1 says NOTHING and CONTROL PORT 2 says JOYSTICK" src="screenshots/c64-06-control-ports.jpg"/></div>

<p class="caption">Above: <strong>CONTROL PORTS</strong>, with nothing in port 1 and the joystick in port 2.</p>

<table class="gesture-table">
<tr><th>Device</th><th>What it is</th></tr>
<tr><td>JOYSTICK</td><td>A joystick with one fire button. It starts in <strong>CONTROL PORT 2</strong>, the port most games read</td></tr>
<tr><td>1351 MOUSE</td><td>Commodore's mouse, with a left and a right button</td></tr>
<tr><td>PADDLES</td><td>A paddle: a knob you turn, with a fire button</td></tr>
<tr><td>NOTHING</td><td>An empty port. <strong>CONTROL PORT 1</strong> starts empty</td></tr>
</table>

If a game's joystick does nothing, try it in the other port.

Good to know:

- The ports stay the way you leave them, for every game.
- A profile on the strips can have a control that nothing in the ports
    uses. For example, a joystick with no JOYSTICK in either port, a
    touchpad without the 1351 MOUSE, or a DIAL without the PADDLES. An amber
    [hint](getting-started.md#hints) on the control tells you so, once. The
    hint goes away when you plug in the device.

## Controller {#controller}

If you use a [controller](input.md#controller) and no profile is in use, the
controller uses the built-in **Gamepad** profile:

<table class="gesture-table">
<tr><th>Controller</th><th>On the C64</th></tr>
<tr><td>Left stick</td><td>The joystick</td></tr>
<tr><td>D-pad</td><td>The cursor keys</td></tr>
<tr><td>A, B</td><td>The joystick's fire button, FIRE</td></tr>
<tr><td>START, SELECT</td><td>RETURN and RUN/STOP</td></tr>
</table>

## Mouse and paddles {#mouse-paddles}

### The mouse

To use the mouse, put the **1351 MOUSE** in a port first. Then:

- The C64's screen is the mouse's touchpad. Drag on it to move the pointer.
    Tap it to click the left button.
- **LEFT BUTTON** and **RIGHT BUTTON** controls on the strips are the
    mouse's two buttons. A button stays pressed while your thumb is on it.

You can also use your own USB or Bluetooth mouse:

1. Click the C64's screen. Your mouse now works as the 1351. Its left and
    right buttons are the 1351's buttons.
2. To get your mouse back, press <span class="kbd">F12</span>, or a mouse
    button the 1351 doesn't have.

### The paddles

To use the paddles, put the **PADDLES** in a port first. Then:

- A **DIAL** control turns the paddle. Move your finger in a circle around
    the dial. The paddle turns as far as your finger goes.
- The dial turns 300° from end to end. It stops at both ends, like a real
    paddle's knob.
- With [haptics](input.md#haptics) on, you feel a tick as it turns, and a
    bump at each end.
- **PADDLE FIRE** is the paddle's button.

<div class="screenshot"><img alt="Arkanoid on the C64 with the Paddles profile. Callout 1 is above the DIAL on the left, a ring with its needle pointing up and DIAL written inside it. Callout 2 is above PADDLE FIRE on the right. RUN/STOP and F1 are at the top left, SPACE and RETURN at the top right" src="screenshots/c64-08-paddles-annotated.jpg"/></div>

<p class="caption">Above: <strong>Arkanoid</strong> with the PADDLES in a port.</p>

<ul class="callout-list">
<li><strong>DIAL</strong> - turn it to move the bat</li>
<li><strong>PADDLE FIRE</strong> - the paddle's button</li>
</ul>

In the controls editor, the **MOUSE OR PADDLES** row has these controls:

- **TOUCHPAD**, **LEFT BUTTON** and **RIGHT BUTTON** for the mouse.
- **DIAL** and **PADDLE FIRE** for the paddles.

## Built-in profiles {#builtin-profiles}

The C64 comes with these profiles:

<table class="gesture-table">
<tr><th>Profile</th><th>What it has</th></tr>
<tr><td>Gamepad</td><td>A controller's buttons only (see <a href="#controller">Controller</a>)</td></tr>
<tr><td>Joystick</td><td>A joystick and its <strong>FIRE</strong> button</td></tr>
<tr><td>Mouse</td><td>A touchpad, with LEFT BUTTON and RIGHT BUTTON side by side. Put the 1351 MOUSE in a port first</td></tr>
<tr><td>Paddles</td><td>A DIAL and PADDLE FIRE. Put the PADDLES in a port first</td></tr>
</table>

Joystick, Mouse and Paddles also have RUN/STOP, F1, SPACE and RETURN at the
top. These are the keys games ask for most often.

<div class="screenshot"><img alt="A C64 game's title picture with the Joystick profile. Callout 1 is above the joystick on the left, a circle with eight arrows around it. Callout 2 is above FIRE on the right. Callout 3 is under RUN/STOP and F1 at the top left. Callout 4 is under SPACE and RETURN at the top right" src="screenshots/c64-01-joystick-annotated.jpg"/></div>

<p class="caption">Above: The <strong>Joystick</strong> profile.</p>

<ul class="callout-list">
<li><strong>The joystick</strong> - moves in eight directions</li>
<li><strong>FIRE</strong> - the joystick's button. The C64's joystick has one fire button, so the controls editor offers one FIRE</li>
<li><strong>RUN/STOP and F1</strong> - two of the keys games ask for most</li>
<li><strong>SPACE and RETURN</strong> - the other two</li>
</ul>

There are also [built-in game profiles](profiles.md#builtin-profiles) for
four C64 games. Elite and The Last Ninja use the joystick in **CONTROL PORT
2**, where it starts. The two Ultimas are played with the keys:

<table class="gesture-table">
<tr><th>Profile</th><th>What it has</th></tr>
<tr><td>Elite</td><td>The joystick flies the ship, and FIRE is the laser. On the left strip: SPACE and ? for speed; the four views (F1 also launches you from the station); J to jump; H for hyperspace; C and P for the docking computer; D and O for the charts. On the right strip: T, M and U for missiles; E for the ECM; ← for the escape pod; and 1 to 9 for the screens when you're docked</td></tr>
<tr><td>The Last Ninja</td><td>The joystick and FIRE. SPACE changes weapon. F3 and F5 change the object you hold. F7 pauses, and F1 turns the sound on or off</td></tr>
<tr><td>Ultima IV</td><td>A D-pad that moves you with the game's own keys: <span class="kbd">@</span> north, <span class="kbd">/</span> south, <span class="kbd">:</span> west and <span class="kbd">;</span> east. On the left strip: 1 to 8 and 0 for your party, SPACE to pass a turn, and F1 for the game's disk swaps. On the right strip: every command, A to Z, with its name. V turns the music on or off</td></tr>
<tr><td>Ultima V</td><td>The same D-pad. On the left strip: 1 to 6 to choose who acts, 0 to clear it, SPACE to pass, F1 to leave a menu (the game's ESCAPE), <span class="kbd">.</span> to turn round in a dungeon, and F5 for the music and sound. On the right strip: the commands, A to Z, with their names</td></tr>
</table>

## Speed and sound {#speed}

[SPEED](system.md) can be 0.5X, 1X (normal speed), 2X or 3X.

[FAST LOADING](system.md) is OFF to start with. When it's ON:

- A load from tape or disk runs as fast as your phone can, with the sound
    off. A game that takes minutes to load on a real C64 loads in seconds.
- Some games read the disk while you play, for example to load the next
    level. While they do, the sound pauses and the C64 runs at full speed
    for that moment.
- When the C64 shows FOUND, it waits a few seconds before it loads from the
    tape. This wait isn't sped up.

[AUDIO](system.md) has two settings: **MUTE**, and **SPEAKER**, which is the
volume of the C64's sound chip. The C64 has no sound card to add.

## The picture {#picture}

[VIDEO](view.md) chooses the C64's colours:

- **COLODORE** - the default. These colours were measured from real C64s,
    and are the closest to what they showed.
- **PEPTO** - the colours many emulators used before.
- **VICE** - VICE's own colours. This app used them before you could
    choose.
- **AMBER** or **GREEN** - a one-colour monitor.

The new colours show straight away, while the game runs. The choice is only
for the C64. The Apple II keeps its own.

[BORDER](view.md) shows or hides the C64's border. The border is the frame
around the C64's screen, in a colour the program chooses.

## RESET {#reset}

<span class="kbd">SYS</span> → **RESET** starts the C64 again, with the same
game it started with.
