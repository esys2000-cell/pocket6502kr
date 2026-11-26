Pocket6502 emulates Atari's 8-bit computers. There are three models:

- **130XE** - the default. It has 128K of memory.
- **800XL** - the model before the 130XE. It has 64K.
- **400/800** - the older 400 and 800.

Each model comes in two versions. One is the European (PAL) machine. The
other is the American one, marked **NTSC**, which draws 60 pictures a second.

To choose the model, tap <span class="kbd">SYS</span> → **MODEL** and look
under **ATARI**. Every Atari game starts on the model you used last. A game's
page can change that for one game (see
[What a game starts on](library.md#game-model)).

Which model to pick:

- The 130XE runs nearly every 800XL game. It also runs the few games that need
    its extra memory.
- Pick the 400/800 for an old game that won't start on the 800XL or the 130XE.

<div class="screenshot"><img alt="Bruce Lee's title screen on the Atari, with the Joystick profile on the strips. Callout 1 is under START and SELECT at the top left; 2 under OPTION and SPACE at the top right; 3 above the joystick, with eight arrows round it, at the bottom left; 4 above FIRE at the bottom right; 5 at the right end of the toolbar, beside D1, TAPE and T00" src="screenshots/atari-01-joystick-annotated.jpg"/></div>

<p class="caption">Above: <strong>Bruce Lee</strong> with the built-in <strong>Joystick</strong> profile.</p>

<ul class="callout-list">
<li><strong>START and SELECT</strong> - the Atari's START and SELECT keys</li>
<li><strong>OPTION and SPACE</strong> - the Atari's OPTION key and the space bar</li>
<li><strong>The joystick</strong> - push it in any of the eight directions</li>
<li><strong>FIRE</strong> - the joystick's fire button</li>
<li><strong>The drive lights</strong> - D1 is the disk drive, TAPE the tape recorder, and T00 the tape's counter</li>
</ul>

## ROMs {#roms}

The Atari doesn't need any ROM files. It comes with **AltirraOS** and
**Altirra BASIC**. These are free replacements for Atari's own operating
system and BASIC, and they are built into the app. Most games run the same on
them. With no ROMs of your own, <span class="kbd">SYS</span> → **ROMS** says
**BUILT IN**.

You can use Atari's own OS and BASIC instead, if you have them from a machine
you own. Put the files in your ROM folder (see [ROM SETUP](system.md#roms)).
Any names will do: each ROM is recognized by its size and SHA-256, as in the
table below.

The Atari then uses them. Each model looks for its own OS file first. If it
isn't there, the model uses one of the other OS files.

<table class="gesture-table rom-table">
<tr><th>File</th><th>Size (bytes)</th><th>What it is</th><th>SHA-256</th></tr>
<tr><td>ATARIXL.ROM</td><td>16,384</td><td>800XL OS, revision 2</td><td class="hash">a77050b2d81db2d11eaa3dbafd8ec2531b478abcc3bcc4b0d846b634e885edb1</td></tr>
<tr><td>ATARIXE.ROM</td><td>16,384</td><td>130XE OS, revision 3</td><td class="hash">942b8038a8b88f4914bd624ce107835058ddaa7c85ce9d431c667e5813ff4ffb</td></tr>
<tr><td>ATARIOSB.ROM</td><td>10,240</td><td>400/800 OS B</td><td class="hash">63973d5e86b1ae5b6fca5b119a7f7589e817e19acc3ca54e54462c9dfb619e73</td></tr>
<tr><td>ATARIOSA.ROM</td><td>10,240</td><td>400/800 OS A (PAL)</td><td class="hash">eac2e609e9d1f4bbb37081182604502d9d9bdf4112103fd7ab53b99d46a6c61c</td></tr>
<tr><td>ATARIBAS.ROM</td><td>8,192</td><td>Atari BASIC, revision C</td><td class="hash">4988cb41121921f997ab17a59dd1909fece9273699eba0c6fbaafae104aa27b0</td></tr>
</table>

<div class="screenshot"><img alt="ROM SETUP scrolled to ATARI 8-BIT. Callout 1 is beside the models, 800XL, 130XE, 400/800, 800XL NTSC, 130XE NTSC and 400/800 NTSC, each marked READY; 2 is on the row for ATARIOSB.ROM, 10,240 bytes, 400/800, OS B; 3 is beside PRESENT on the next row, ATARIOSA.ROM. The rows below are ATARIXL.ROM, ATARIXE.ROM and ATARIBAS.ROM, all PRESENT" src="screenshots/atari-05-rom-setup-annotated.jpg"/></div>

<p class="caption">Above: Atari's own ROMs in ROM SETUP, under <strong>ATARI 8-BIT</strong>.</p>

<ul class="callout-list">
<li><strong>The models</strong> - READY means the model can start. Every model is READY even without ROM files of your own</li>
<li><strong>A ROM file</strong> - its name, its size, and which model it is for</li>
<li><strong>PRESENT</strong> - the file is in your ROM folder</li>
</ul>

Each game's page has a **ROM** setting that chooses the OS for that game:

- **AUTO** - Atari's own OS if you have it, and AltirraOS if you don't.
- **ATARI** - always Atari's own OS.
- **ALTIRRAOS** - always AltirraOS.

If a game won't run on one OS, try the other. See
[What a game starts on](library.md#game-model).

## Files it takes {#files}

<table class="gesture-table">
<tr><th>Files</th><th>What they are</th></tr>
<tr><td><em>.atr</em>, <em>.xfd</em>, <em>.dcm</em></td><td>Floppy disks. They go in D1</td></tr>
<tr><td><em>.atx</em></td><td>Copy-protected disks. They are read at the real drive's speed</td></tr>
<tr><td><em>.xex</em>, <em>.com</em></td><td>Programs on their own, not on a disk</td></tr>
<tr><td><em>.cas</em></td><td>Tapes</td></tr>
<tr><td><em>.car</em>, <em>.rom</em></td><td>Cartridges. A <em>.car</em> file says which type of cartridge it is. A <em>.rom</em> file doesn't, so the emulator guesses the type from the file's size. If it can't tell, it says so</td></tr>
</table>

Any of these files can also be inside a *.zip*.

## Drives {#drives}

The Atari has four drives. Each one takes a different kind of file.

<table class="gesture-table">
<tr><th>Drive</th><th>What it takes</th><th>On the toolbar</th></tr>
<tr><td>D1</td><td>A floppy disk</td><td>A light, and WRITE PROTECT</td></tr>
<tr><td>PRG</td><td>A program. The Atari loads it straight into its memory when it starts</td><td>No light</td></tr>
<tr><td>TAPE</td><td>A tape</td><td>A light, and the <a href="#tape-recorder">recorder's keys</a></td></tr>
<tr><td>CART</td><td>A cartridge</td><td>No light</td></tr>
</table>

What happens when you put something in while a game is running:

- **D1** - the disk goes in straight away.
- **TAPE** - the tape goes into the recorder straight away, as a real cassette
    would. The game keeps running.
- **PRG** and **CART** - nothing changes yet. The program or cartridge is used
    the next time the Atari starts, or after RESET.

## The tape recorder {#tape-recorder}

The Atari's tape recorder has keys, like the real one. To see them:

1. Put a tape in TAPE and start the game.
2. Tap the **TAPE** light on the toolbar.

A menu opens. Its top row has the recorder's keys and the tape counter.

<table class="gesture-table">
<tr><th>Key</th><th>What it does</th></tr>
<tr><td>▶ PLAY</td><td>Plays the tape, so the Atari can load from it. When a tape game starts, PLAY is already down</td></tr>
<tr><td>■ STOP</td><td>Stops the tape</td></tr>
<tr><td>◀◀ REWIND</td><td>Winds the tape back</td></tr>
<tr><td>▶▶ FORWARD</td><td>Winds the tape forward</td></tr>
<tr><td>The counter</td><td>Shows where the tape is. Tap it to set it back to 000</td></tr>
</table>

How the recorder behaves:

- The keys stay down when you press them, as on the real recorder.
- The game keeps running while the menu is open.
- The Atari switches the recorder's motor on and off, as the real one does.
    The tape only moves while the motor is on. This is true for winding too.
- The **TAPE** light is on while the tape is playing.

A tape game starts by itself. The Atari powers on with START held down, as
you would do on a real Atari, and then loads the tape. A tape only loads when
D1 is empty and there is no cartridge or program in.

## What starts {#what-starts}

When the Atari starts, it looks at the drives in this order. It starts the
first one that has something in it:

1. **CART** - the cartridge starts.
2. **PRG** - the program runs.
3. **D1** - the disk boots.
4. **TAPE** - the tape loads and runs.

If all the drives are empty, the Atari starts at BASIC's **READY** prompt.
This is the only time BASIC is switched on. When a game starts, BASIC is off,
because most games need it off.

To run one program from the disk in D1, use
[START A PROGRAM](library.md#start-a-program) on the game's page.

If the Atari can't start what you put in, it shows one of these messages:

<table class="gesture-table">
<tr><th>The message</th><th>What to do</th></tr>
<tr><td>A program can't start while a cartridge is in.</td><td>Take the cartridge out, then start the program again</td></tr>
<tr><td>A tape can't load while a cartridge is in.</td><td>Take the cartridge out</td></tr>
<tr><td>A tape can't load while a program is in.</td><td>Take the program out</td></tr>
<tr><td>A tape only loads when D1 is empty.</td><td>Take the disk out</td></tr>
<tr><td>The emulator can't recognise this cartridge</td><td>The <em>.rom</em> file isn't a standard cartridge size. Look for a <em>.car</em> file of the same game. A <em>.car</em> file says which type of cartridge it is</td></tr>
</table>

## Zipped disks stay write-protected {#always-protected}

When a disk is inside a *.zip*, the Atari runs it from an unzipped copy.
Anything a game saved to the disk would go to that copy, not to the zip. So
D1's **WRITE PROTECT** stays on for a zipped disk.

To save games on a disk:

1. Unzip the disk.
2. Put the unzipped disk in D1.

## Programs on a disk {#programs}

[PROGRAMS](library.md#programs-on-disk) lists the programs on an
Atari DOS 2 disk (*.atr*, *.xfd* or *.dcm*). It shows each program as
**Machine code**.

To start one of those programs:

1. On the game's page, tap **START A PROGRAM**. The **Start which program?**
    window opens.
2. Tap **▶ START** on the program's row.

The Atari loads the program through the disk's own DOS. This is the same as
choosing it at DOS's menu on a real Atari.

<div class="screenshot"><img alt="The Start which program? window over the page of the DOS 2 disk Dospack. Callout 1 is on the first row, First, FIRST.COM, Machine code; 2 is beside the ▶ START button on the second row, Reader, READER.COM, Machine code; 3 is at the end of the line This skips the disk's menu. A program that needs the menu to set things up first may not run, so use BOOT for it.; 4 is beside CANCEL" src="screenshots/atari-08-start-program-annotated.jpg"/></div>

<p class="caption">Above: START A PROGRAM on a DOS 2 disk with two programs.</p>

<ul class="callout-list">
<li><strong>A program</strong> - its name, its file name, and what kind of program it is</li>
<li><strong>▶ START</strong> - starts that program</li>
<li><strong>The warning</strong> - some programs need the disk's menu to run first. Start those with BOOT instead</li>
<li><strong>CANCEL</strong> - closes the window without starting anything</li>
</ul>

Good to know:

- DOS itself and **AUTORUN.SYS** aren't in the list. AUTORUN.SYS is the
    program DOS runs when the disk boots. To start either of them, use BOOT.
- Most game disks have no DOS. They boot straight into the game. For a disk
    like that, the list is empty, and it tells you there is nothing to start
    except the disk itself.
- An *.atx* disk isn't read.
- Sometimes the disk's DOS can't load a program. Then the program is run off
    the disk without DOS, and its row says **Runs without DOS**. It may stop
    if it needs to load more from the disk.
- A BASIC program saved on a disk (often a *.BAS* file) can't be started
    from this list. Instead, boot the disk with nothing else in, so that BASIC
    is on. Then type <span class="kbd">RUN "D:NAME.BAS"</span>, with the
    program's own name.

## The library {#library}

The Atari's library knows over 6,000 games from
[Atarimania](library.md#online-libraries). It recognises them by their files.

- A known game's card shows the game's name from Atarimania.
- All the sides and versions of one game share one card.
- Some games need a particular model. Atarimania says which, and the game
    starts on that model: its **AUTO** model.
- Files that Atarimania doesn't know are named from their file names.

## The keyboard {#keyboard}

The on-screen keyboard has the keys of the Atari 800XL. Along its bottom row,
next to the space bar, are the console keys: **HELP**, **START**, **SELECT**,
**OPTION** and **RESET**. They sit beside the keyboard on a real Atari too.

<div class="screenshot"><img alt="The full keyboard at 45% opacity over the Atari's READY prompt. Callout 1 is above the &lt; key, which also shows CLEAR; 2 is above CAPS, which is lit, at the right end of the third row; 3 is under OPTION, at the right end of the bottom row of console keys: HELP, START, SELECT, OPTION and RESET" src="screenshots/atari-02-keyboard-annotated.jpg"/></div>

<p class="caption">Above: The Atari's keyboard over its screen. CAPS is on, as it is when the Atari starts.</p>

<ul class="callout-list">
<li><strong>A key's front</strong> - the &lt; key also shows CLEAR, what it does with SHIFT (see <a href="#key-fronts">What the keys show</a>)</li>
<li><strong>CAPS</strong> - lit while the Atari types capitals</li>
<li><strong>The console keys</strong> - HELP, START, SELECT, OPTION and RESET, along the bottom row</li>
</ul>

<table class="gesture-table">
<tr><th>Key</th><th>What it does</th></tr>
<tr><td>START, SELECT, OPTION</td><td>Most games use these to start and to set up. START begins the game. SELECT and OPTION choose the game's options</td></tr>
<tr><td>RESET</td><td>The Atari's own RESET key. What it does is up to the program that's running. To start the machine again, use <span class="kbd">SYS</span> → RESET instead</td></tr>
<tr><td>BREAK (BRK)</td><td>Stops a BASIC program</td></tr>
<tr><td>INVERSE (INV)</td><td>The key with the Atari logo. After you tap it, characters type in inverse video. Tap it again to go back</td></tr>
<tr><td>CAPS</td><td>Switches between capitals and small letters, as on the real Atari. The Atari starts in capitals, which BASIC needs</td></tr>
<tr><td>SHIFT, CTRL</td><td>Use them with another key. For example, SHIFT and 1 types <span class="kbd">!</span>. CTRL and a letter types that letter's graphic</td></tr>
<tr><td>BACK S</td><td>Back space. It deletes the character before the cursor</td></tr>
<tr><td>ESC, TAB</td><td>The Atari's own ESC and TAB keys</td></tr>
</table>

The Atari has no arrow keys of its own. To move the cursor, hold **CTRL** and
tap one of these keys:

- <span class="kbd">-</span> moves it up.
- <span class="kbd">=</span> moves it down.
- <span class="kbd">+</span> moves it left.
- <span class="kbd">*</span> moves it right.

In Split and Words, the KEYS layer has arrow keys that do this in one tap
(see [In Split](#split-keys)).

### What the keys show {#key-fronts}

Each key shows what is printed on the real Atari's key:

- The character the key types is in the middle.
- The character SHIFT types is above it.
- What the key does with SHIFT or CTRL is below it. For example,
    <span class="kbd">&lt;</span> shows **CLEAR**, <span class="kbd">&gt;</span>
    shows **INSERT**, BACK S shows **DELETE**, and
    <span class="kbd">-</span> <span class="kbd">=</span>
    <span class="kbd">+</span> <span class="kbd">*</span> show arrows.

While SHIFT or CTRL is down, the part of each key that it types lights up.

### In Split {#split-keys}

In [Split](input.md#split), the Atari's keys are on two layers:

<table class="gesture-table">
<tr><th>Layer</th><th>Left strip</th><th>Right strip</th></tr>
<tr><td>ABC</td><td>A to M, then <strong>CTRL</strong> and <strong>ESC</strong></td><td>N to Z, then <strong>⇧</strong> (SHIFT) and <strong>CAPS</strong></td></tr>
<tr><td>KEYS</td><td>START, SELECT, OPTION; RESET, HELP, BREAK; TAB, INVERSE, BACK S; <span class="kbd">&lt;</span>, <span class="kbd">&gt;</span> (CLEAR and INSERT with SHIFT) and ESC; SHIFT, CAPS and CTRL</td><td><span class="kbd">&amp; @ % _ [ ] \ |</span>, then the arrows, near your thumb</td></tr>
</table>

This table is for the A–Z letter layout. In the TUNED layout, CTRL, ESC,
SHIFT and CAPS are all on the right strip (see
[Letter layouts](input.md#letter-layouts)).

Under the strips, the Atari has **BACK S** where other machines have **←**.

### Your own keyboard {#physical-keys}

You can type on a USB or Bluetooth keyboard (see
[Physical Keyboard &amp; Mouse](input.md#physical-keyboard)). Each key
works as the Atari key in the same place on the keyboard. It doesn't type the
character printed on your key.

<table class="gesture-table">
<tr><th>Your keyboard</th><th>On the Atari</th></tr>
<tr><td>Letters, numbers, Space, Enter</td><td>The same keys</td></tr>
<tr><td><span class="kbd">-</span> and <span class="kbd">=</span></td><td><span class="kbd">&lt;</span> and <span class="kbd">&gt;</span></td></tr>
<tr><td><span class="kbd">[</span> and <span class="kbd">]</span></td><td><span class="kbd">-</span> and <span class="kbd">=</span></td></tr>
<tr><td><span class="kbd">'</span> and <span class="kbd">\</span></td><td><span class="kbd">+</span> and <span class="kbd">*</span></td></tr>
<tr><td><span class="kbd">`</span></td><td>INVERSE (the key with the Atari logo)</td></tr>
<tr><td>Backspace</td><td>BACK S</td></tr>
<tr><td>Caps Lock</td><td>CAPS</td></tr>
<tr><td>F2, F3, F4</td><td>OPTION, SELECT and START</td></tr>
<tr><td>F5, F6</td><td>RESET and HELP</td></tr>
<tr><td>Pause/Break</td><td>BREAK</td></tr>
<tr><td>Arrow keys</td><td>Move the cursor (the same as CTRL with <span class="kbd">-</span> <span class="kbd">=</span> <span class="kbd">+</span> <span class="kbd">*</span>)</td></tr>
</table>

## Typing: Words and Paste {#typing}

- **Words** - [Words](input.md#words) has a
    [word list](input.md#word-lists) for the Atari, called **ATARI BASIC**. It
    has BASIC's commands and functions. While it's on, its commands are
    offered before English words.
- **Line length** - a line can be at most **114** characters long. That's
    three rows on the Atari's screen, the most its screen editor takes. This
    is true for lines you type with Words and lines you paste.
- **Paste** - [Paste](input.md#paste) types each character with the Atari's
    keys. While the Atari is in capitals, every letter types as a capital, as
    BASIC needs. After you tap CAPS, letters type as they are written. A
    character the Atari's keys can't type is left out.
- **Tapping words on the screen** - this reads text that the Atari draws with
    its own characters. It can't read a game's own font.

## Controller ports {#ports}

The Atari has sockets for joysticks and paddles, called controller ports.
The 800XL and 130XE have two. The 400/800 has four.

To choose what is plugged into each port, tap <span class="kbd">SYS</span> →
**CONTROLLER PORTS**.

<div class="screenshot"><img alt="The SYS menu in Split over the Atari's screen, listing RESET, POWER OFF, SPEED 1X, FAST LOADING OFF, AUDIO 100%, CONTROLLER PORTS JOY · –, MODEL 130XE and ROMS USER SUPPLIED. Callout 1 is just right of the CONTROLLER PORTS row. On the right strip, CAPS has its light on" src="screenshots/atari-03-sys-menu-annotated.jpg"/></div>

<p class="caption">Above: The Atari's SYS menu.</p>

<ul class="callout-list">
<li><strong>CONTROLLER PORTS</strong> - shows what is in each port, port 1 first. Here <strong>JOY · –</strong> means a joystick in port 1 and nothing in port 2</li>
</ul>

Tap **CONTROLLER PORTS** to open it. It has one row for each port. Tap a row
to choose what's in that port.

<div class="screenshot"><img alt="SYS → CONTROLLER PORTS over the Atari's READY prompt. Callout 1 is beside PORT 1, set to JOYSTICK; callout 2 is beside PORT 2, set to NOTHING" src="screenshots/atari-04-controller-ports-annotated.jpg"/></div>

<p class="caption">Above: The CONTROLLER PORTS menu on a 130XE.</p>

<ul class="callout-list">
<li><strong>PORT 1</strong> - here, a joystick</li>
<li><strong>PORT 2</strong> - here, nothing</li>
</ul>

<table class="gesture-table">
<tr><th>Device</th><th>What it is</th></tr>
<tr><td>JOYSTICK</td><td>A joystick with one fire button. At first there is one in <strong>PORT 1</strong>, the port nearly every game reads</td></tr>
<tr><td>PADDLES</td><td>A pair of paddles. A paddle is a knob you turn, with a fire button. The DIAL turns the first paddle in the port</td></tr>
<tr><td>NOTHING</td><td>An empty port</td></tr>
</table>

Good to know:

- The ports stay as you set them, for every game.
- Sometimes a profile on the strips has a joystick or a DIAL, but no port has
    a joystick or paddles to match it. Then an amber
    [hint](getting-started.md#hints) on that control tells you, once.

## Controller {#controller}

When no profile is in use, a [controller](input.md#controller) uses the
built-in **Gamepad** profile:

<table class="gesture-table">
<tr><th>Controller</th><th>On the Atari</th></tr>
<tr><td>Left stick, D-pad</td><td>The joystick. Both work at the same time. The stick only gives the eight directions, like the D-pad, because the Atari's joystick is digital</td></tr>
<tr><td>A, B</td><td>The joystick's fire button</td></tr>
<tr><td>START, SELECT</td><td>The Atari's START and SELECT keys</td></tr>
</table>

## Paddles {#paddles}

To play a paddle game:

1. In <span class="kbd">SYS</span> → **CONTROLLER PORTS**, put **PADDLES** in
    a port.
2. Use a profile with a **DIAL**, such as the built-in **Paddles** profile.

<div class="screenshot"><img alt="Super Breakout on the Atari, showing the wall of coloured bricks and BREAKOUT ONE PLAYER, with the Paddles profile on the strips. Callout 1 is above the DIAL at the bottom left, its needle pointing up; callout 2 is above PADDLE FIRE at the bottom right. START and SELECT are at the top left, OPTION and SPACE at the top right" src="screenshots/atari-06-paddles-annotated.jpg"/></div>

<p class="caption">Above: <strong>Super Breakout</strong>, with PADDLES in port 1.</p>

<ul class="callout-list">
<li><strong>The DIAL</strong> - turns the paddle. In this game it moves the bat</li>
<li><strong>PADDLE FIRE</strong> - the paddle's fire button</li>
</ul>

To turn the paddle, move your finger round the DIAL in a circle. The paddle
turns as far as your finger goes. It stops at both ends, like a real paddle's
knob. With [haptics](input.md#haptics) on, you feel a tick as it turns and a
bump at each end.

To add a DIAL or PADDLE FIRE to your own profile, look in the **PADDLES** row
of the controls editor.

## Built-in profiles {#builtin-profiles}

The Atari has three built-in profiles:

<table class="gesture-table">
<tr><th>Profile</th><th>What it has</th></tr>
<tr><td>Gamepad</td><td>Only a controller's buttons (see <a href="#controller">Controller</a>)</td></tr>
<tr><td>Joystick</td><td>A joystick and its <strong>FIRE</strong> button</td></tr>
<tr><td>Paddles</td><td>A DIAL and PADDLE FIRE. Put PADDLES in a port first</td></tr>
</table>

Joystick and Paddles also have START, SELECT, OPTION and SPACE. These are
the keys games ask for most often.

The on-screen joystick has eight arrows round it, one for each direction.
The arrow you're pushing towards lights up (see
[Touchscreen](input.md#touchscreen)).

## Speed and sound {#speed}

These settings are in <span class="kbd">SYS</span> (see [System](system.md)):

- **SPEED** - 0.5X, 1X (normal speed), 2X or 3X.
- **FAST LOADING** - when it's ON, a tape or disk loads as fast as your phone
    can go, with the sound off. It's OFF at first. Some games read their disk
    while you play. They also run at full speed with no sound while they do.
- **AUDIO** - has MUTE and SPEAKER. The Atari has no extra sound card to add.

## The picture {#picture}

The Atari's picture fills the whole screen area. It is as wide and as tall as
the game draws it. So there is no border to show or hide.

## RESET {#reset}

<span class="kbd">SYS</span> → **RESET** switches the Atari off and on
again. The game starts again from the beginning.

- The disk and the cartridge stay in, as they are now.
- A program or a tape starts again from its file.
