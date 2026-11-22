Pocket6502 emulates Atari's 8-bit computers: the **130XE** (the default, with
128K), the **800XL** and the older **400/800**. Each comes as a European
(PAL) machine and an American one (**NTSC**, 60 pictures a second). Choose the
model in <span class="kbd">SYS</span> → **MODEL**, under **ATARI**. Every
Atari game starts on the model you used last, unless its page says otherwise
(see [What a game starts on](library.md#game-model)).

The 130XE runs nearly every 800XL game, and the few that need its extra
memory. Pick the 400/800 for an old game that won't start on the XL or XE.

<div class="screenshot"><img alt="Bruce Lee's title screen on the Atari, Bruce Lee kicking beside a burst of light over PRESS START, with the Joystick profile: START and SELECT at the top left, OPTION and SPACE at the top right, the joystick with eight arrows round it at the bottom left and FIRE at the bottom right; the toolbar ends with D1, TAPE and T00" src="screenshots/atari-01-joystick.jpg"/></div>

<p class="caption">Above: <strong>Bruce Lee</strong> with the built-in <strong>Joystick</strong> profile.</p>

## ROMs {#roms}

The Atari needs no ROMs. It runs on **AltirraOS** and **Altirra BASIC**, free
replacements built into the app, and <span class="kbd">SYS</span> → **ROMS**
says **BUILT IN**. Most games run the same on them.

If you have Atari's own OS and BASIC from a machine you own, put them in
[ROM SETUP](system.md#roms) under these names and the Atari uses them
instead. Each model takes its own OS and falls back to the others. Sizes are
in bytes.

<table class="gesture-table rom-table">
<tr><th>File</th><th>Size</th><th>What it is</th><th>SHA-256</th></tr>
<tr><td>ATARIXL.ROM</td><td>16,384</td><td>800XL OS, revision 2</td><td class="hash">a77050b2d81db2d11eaa3dbafd8ec2531b478abcc3bcc4b0d846b634e885edb1</td></tr>
<tr><td>ATARIXE.ROM</td><td>16,384</td><td>130XE OS, revision 3</td><td class="hash">942b8038a8b88f4914bd624ce107835058ddaa7c85ce9d431c667e5813ff4ffb</td></tr>
<tr><td>ATARIOSB.ROM</td><td>10,240</td><td>400/800 OS B</td><td class="hash">63973d5e86b1ae5b6fca5b119a7f7589e817e19acc3ca54e54462c9dfb619e73</td></tr>
<tr><td>ATARIOSA.ROM</td><td>10,240</td><td>400/800 OS A (PAL)</td><td class="hash">eac2e609e9d1f4bbb37081182604502d9d9bdf4112103fd7ab53b99d46a6c61c</td></tr>
<tr><td>ATARIBAS.ROM</td><td>8,192</td><td>Atari BASIC, revision C</td><td class="hash">4988cb41121921f997ab17a59dd1909fece9273699eba0c6fbaafae104aa27b0</td></tr>
</table>

<div class="screenshot"><img alt="ROM SETUP scrolled to ATARI 8-BIT: 800XL, 130XE, 400/800, 800XL NTSC, 130XE NTSC and 400/800 NTSC all READY, then MACHINE ROMS ATARIOSB.ROM, ATARIOSA.ROM, ATARIXL.ROM, ATARIXE.ROM and ATARIBAS.ROM, each PRESENT with its size and what it's for" src="screenshots/atari-05-rom-setup.jpg"/></div>

<p class="caption">Above: Atari's own ROMs in ROM SETUP, under <strong>ATARI 8-BIT</strong>. Without them, every model is READY all the same.</p>

A game's page has a **ROM** drum for the OS: **AUTO** (Atari's when you have
it), **ATARI** or **ALTIRRAOS**. A game that won't run on one may run on the
other ([What a game starts on](library.md#game-model)).

## Files it takes {#files}

<table class="gesture-table">
<tr><th>Files</th><th>What they are</th></tr>
<tr><td><em>.atr</em>, <em>.xfd</em>, <em>.dcm</em></td><td>Floppy disks, for D1</td></tr>
<tr><td><em>.atx</em></td><td>Copy-protected disks, read at the real drive's speed</td></tr>
<tr><td><em>.xex</em>, <em>.com</em></td><td>Programs on their own, not on a disk</td></tr>
<tr><td><em>.cas</em></td><td>Tapes</td></tr>
<tr><td><em>.car</em>, <em>.rom</em></td><td>Cartridges. A <em>.car</em> file has the cartridge type in it. A <em>.rom</em> doesn't, so the emulator works the type out from its size, and tells you when it can't</td></tr>
</table>

Any of these can also be in a *.zip*.

## Drives {#drives}

<table class="gesture-table">
<tr><th>Drive</th><th>Takes</th><th>On the toolbar</th></tr>
<tr><td>D1</td><td>A floppy disk. A disk you put in while a game runs goes in at once</td><td>Light, WRITE PROTECT</td></tr>
<tr><td>PRG</td><td>A program, which the Atari loads straight into its memory as it starts</td><td>No light</td></tr>
<tr><td>TAPE</td><td>A tape</td><td>Light, the <a href="#tape-recorder">recorder's keys</a></td></tr>
<tr><td>CART</td><td>A cartridge</td><td>No light</td></tr>
</table>

What you put in PRG or CART while a game runs takes effect at the next start
or RESET. A tape put in TAPE during play goes straight into the recorder, as
a cassette does, and the game runs on.

## The tape recorder {#tape-recorder}

While a game runs with a tape in, tap the **TAPE** light for the recorder's
keys, in one row at the top of its menu, and its counter:

<table class="gesture-table">
<tr><th>Key</th><th>What it does</th></tr>
<tr><td>▶ PLAY</td><td>Plays the tape, for the Atari to load from. When a tape game starts, PLAY is already down</td></tr>
<tr><td>■ STOP</td><td>Stops the tape</td></tr>
<tr><td>◀◀ REWIND</td><td>Winds the tape back</td></tr>
<tr><td>▶▶ FORWARD</td><td>Winds the tape on</td></tr>
<tr><td>The counter</td><td>Where the tape is. Tap it to set it back to 000</td></tr>
</table>

The keys latch, as the real recorder's do, and the menu doesn't pause the
game. As on the real thing, the Atari switches the recorder's motor on and
off. The tape only moves while the motor is on, even when winding. The
**TAPE** light is on while the tape is playing.

A tape game starts by itself: the Atari powers on with START held, as you'd
do on the real machine, and loads the tape. A tape only loads when D1 is empty
and no cartridge or program is in.

## What starts {#what-starts}

When the Atari starts, the first of these that has something in it starts:

1. **CART**: the cartridge starts itself
2. **PRG**: the program runs
3. **D1**: the disk boots
4. **TAPE**: the tape loads and runs

With nothing in at all, the Atari starts at BASIC's **READY** prompt. BASIC
is in only then: a game starts with it out, as most need.

[START A PROGRAM](library.md#start-a-program) runs a program you choose from
the disk in D1 instead. The Atari says why when it can't start what's in:

<table class="gesture-table">
<tr><th>The message</th><th>What to do</th></tr>
<tr><td>A program can't start while a cartridge is in.</td><td>Take the cartridge out to run it</td></tr>
<tr><td>A tape can't load while a cartridge is in.</td><td>Take the cartridge out</td></tr>
<tr><td>A tape can't load while a program is in.</td><td>Take the program out</td></tr>
<tr><td>A tape only loads when D1 is empty.</td><td>Take the disk out</td></tr>
<tr><td>The emulator can't recognise this cartridge</td><td>The <em>.rom</em> isn't a standard cartridge size. Look for a <em>.car</em> version of the game, which has the cartridge type in it</td></tr>
</table>

## Zipped disks stay write-protected {#always-protected}

The Atari runs a zipped disk from an unzipped copy, so what a game writes
wouldn't reach the zip. D1's WRITE PROTECT stays on for it. To save games on
the disk, unzip it and put the unzipped disk in D1.

## Programs on a disk {#programs}

[PROGRAMS ON DISK](library.md#programs-on-disk) reads Atari DOS 2 disks
(*.atr*, *.xfd* and *.dcm*). Its programs, shown as **Machine code**, can be
started with START A PROGRAM, which loads them through the disk's own DOS, as
you would at DOS's menu. DOS itself and **AUTORUN.SYS**, which DOS runs as the
disk boots, aren't offered: BOOT starts those. A disk without DOS (most games
boot straight into themselves) lists nothing, and says there's nothing to
start but the disk itself. An *.atx* isn't read.

<div class="screenshot"><img alt="Start which program? over the page of the DOS 2 disk Dospack: First, FIRST.COM · Machine code, and Reader, READER.COM · Machine code, each with ▶ START; then This skips the disk's menu. A program that needs the menu to set things up first may not run, so use BOOT for it. and CANCEL" src="screenshots/atari-08-start-program.jpg"/></div>

<p class="caption">Above: START A PROGRAM on a DOS 2 disk with two programs.</p>

A program on a disk whose DOS can't load it is run off the disk without DOS;
its row says **Runs without DOS**, so it may stop if it loads more from the
disk.

A BASIC program saved on a disk (often *.BAS*) isn't started this way: boot
the disk with nothing else in, so BASIC is in, then type
<span class="kbd">RUN "D:NAME.BAS"</span>.

## The library {#library}

The Atari's library knows the games on [Atarimania](library.md#online-libraries)
by their files, over 6,000 of them: their cards are named by it, with a
game's sides and versions on one card. A game Atarimania says needs a
particular model starts on it (its page shows **GAME** on the MODEL drum).
Other files are named from their names.

## The keyboard {#keyboard}

The on-screen keyboard has the XL's keys, with the console keys **HELP**,
**START**, **SELECT**, **OPTION** and **RESET** beside SPACE, as they sit
beside the real keyboard.

<div class="screenshot"><img alt="The full keyboard at 45% over the Atari's READY prompt: ESC, 1 to 0 with what SHIFT types above each, &lt; with CLEAR, &gt; with INSERT, BACK S with DELETE and BRK; TAB with SET and CLR, Q to P, - and = with arrows, RETURN; CTL, A to L, ;, + and * with arrows, and CAPS lit; SHF, Z to /, SHF and INV; then SPACE, HELP, START, SELECT, OPTION and RESET. The opacity button shows 45%" src="screenshots/atari-02-keyboard.jpg"/></div>

<p class="caption">Above: The Atari's keyboard over its screen, with CAPS on as the Atari starts.</p>

<table class="gesture-table">
<tr><th>Key</th><th>What to know</th></tr>
<tr><td>START, SELECT, OPTION</td><td>What most games start and set up with: START to play, SELECT and OPTION to choose the game's options</td></tr>
<tr><td>RESET</td><td>The Atari's own RESET key: what a program does with it is up to the program. To start the machine again, use <span class="kbd">SYS</span> → RESET</td></tr>
<tr><td>BREAK (BRK)</td><td>Stops a BASIC program</td></tr>
<tr><td>INVERSE (INV)</td><td>The Atari key: types the next characters in inverse video, until you tap it again</td></tr>
<tr><td>CAPS</td><td>Switches between capitals and small letters, as the Atari's own key does. The Atari starts in capitals, which BASIC wants</td></tr>
<tr><td>SHIFT, CTRL</td><td>With another key, e.g. SHIFT+1 for <span class="kbd">!</span>. CTRL and a letter types its graphic</td></tr>
<tr><td>BACK S</td><td>Back space: deletes the character before the cursor</td></tr>
<tr><td>ESC, TAB</td><td>The Atari's own keys</td></tr>
</table>

The Atari has no cursor keys of its own: **CTRL** with
<span class="kbd">-</span> <span class="kbd">=</span>
<span class="kbd">+</span> <span class="kbd">*</span> moves the cursor up,
down, left and right.

### What the keys show {#key-fronts}

Each key shows what the real key has printed on it: the character SHIFT types
above the one it types itself, and what SHIFT or CTRL makes it do, such as
**CLEAR** on <span class="kbd">&lt;</span>, **INSERT** on
<span class="kbd">&gt;</span>, **DELETE** on BACK S and the arrows on
<span class="kbd">-</span> <span class="kbd">=</span>
<span class="kbd">+</span> <span class="kbd">*</span>. While SHIFT or CTRL is
down, what it does lights up on every key.

### In Split {#split-keys}

In [Split](input.md#split):

<table class="gesture-table">
<tr><th>Layer</th><th>Left strip</th><th>Right strip</th></tr>
<tr><td>ABC</td><td>A to M, then <strong>CTRL</strong> and <strong>ESC</strong></td><td>N to Z, then <strong>⇧</strong> (SHIFT) and <strong>CAPS</strong></td></tr>
<tr><td>KEYS</td><td>START, SELECT, OPTION; RESET, HELP, BREAK; TAB, INVERSE, BACK S; <span class="kbd">&lt;</span> and <span class="kbd">&gt;</span> (with SHIFT, CLEAR and INSERT); SHIFT and CTRL</td><td><span class="kbd">&amp; @ % _ [ ] \ |</span></td></tr>
</table>

That's the A–Z letter layout. In TUNED, all four of the ABC layer's machine
keys are on the right strip ([Letter layouts](input.md#letter-layouts)).

### Your own keyboard {#physical-keys}

With a USB or Bluetooth keyboard ([Physical Keyboard &amp; Mouse](input.md#physical-keyboard)),
each key is the Atari key in its place, not the character printed on it:

<table class="gesture-table">
<tr><th>Your keyboard</th><th>On the Atari</th></tr>
<tr><td>Letters, numbers, Space, Enter</td><td>The same keys</td></tr>
<tr><td><span class="kbd">-</span> and <span class="kbd">=</span></td><td><span class="kbd">&lt;</span> and <span class="kbd">&gt;</span></td></tr>
<tr><td><span class="kbd">[</span> and <span class="kbd">]</span></td><td><span class="kbd">-</span> and <span class="kbd">=</span></td></tr>
<tr><td><span class="kbd">'</span> and <span class="kbd">\</span></td><td><span class="kbd">+</span> and <span class="kbd">*</span></td></tr>
<tr><td><span class="kbd">`</span></td><td>INVERSE (the Atari key)</td></tr>
<tr><td>Backspace</td><td>BACK S</td></tr>
<tr><td>Caps Lock</td><td>CAPS</td></tr>
<tr><td>F2, F3, F4</td><td>OPTION, SELECT and START</td></tr>
<tr><td>F5, F6</td><td>RESET and HELP</td></tr>
<tr><td>Pause/Break</td><td>BREAK</td></tr>
<tr><td>Arrow keys</td><td>The cursor (CTRL with <span class="kbd">-</span> <span class="kbd">=</span> <span class="kbd">+</span> <span class="kbd">*</span>)</td></tr>
</table>

## Typing: Words and Paste {#typing}

- [Words](input.md#words) has the Atari's own [word list](input.md#word-lists),
    **ATARI BASIC**: its commands and functions. While it's on, its commands
    come before English words
- Its lines, typed in Words or pasted, take at most **114** characters (three
    screen rows), the most the Atari's screen editor takes
- [Paste](input.md#paste) types each character with the Atari's keys. While
    the Atari is in capitals, every letter types as a capital, as BASIC wants;
    after CAPS, letters type as written. A character the Atari's keys can't
    type is left out
- Tapping words on the screen reads text the Atari draws with its own
    characters; a game's own font can't be read

## Controller ports {#ports}

The 800XL and 130XE have two controller ports, the 400/800 four.
<span class="kbd">SYS</span> → **CONTROLLER PORTS** chooses what's plugged into
each. Its row in the menu shows them all, port 1 first: **JOY · –** is the
joystick in port 1 and nothing in port 2.

<div class="screenshot"><img alt="The SYS menu in Split over the Atari's screen: RESET, POWER OFF, SPEED 1X, FAST LOADING OFF, AUDIO 100%, CONTROLLER PORTS JOY · –, MODEL 130XE and ROMS USER SUPPLIED, with the ABC layer's keys on both sides" src="screenshots/atari-03-sys-menu.jpg"/></div>

<p class="caption">Above: The Atari's SYS menu. <strong>JOY · –</strong>: the joystick in port 1, port 2 empty.</p>

<div class="screenshot"><img alt="SYS → CONTROLLER PORTS over the Atari's READY prompt: PORT 1 JOYSTICK and PORT 2 NOTHING" src="screenshots/atari-04-controller-ports.jpg"/></div>

<p class="caption">Above: Tap a port to choose what's in it.</p>

<table class="gesture-table">
<tr><th>Device</th><th>What it is</th></tr>
<tr><td>JOYSTICK</td><td>A joystick with one fire button. It starts in <strong>PORT 1</strong>, which nearly every game reads</td></tr>
<tr><td>PADDLES</td><td>A pair of paddles: knobs you turn, each with a fire button. The DIAL turns the port's first</td></tr>
<tr><td>NOTHING</td><td>An empty port</td></tr>
</table>

The ports stay as you leave them, for every game. If a profile on the strips
has a joystick or a DIAL that nothing in a port takes, an amber
[hint](getting-started.md#hints) on it says so, once.

## Controller {#controller}

With no profile in use, a [controller](input.md#controller) uses the built-in
**Gamepad** profile:

<table class="gesture-table">
<tr><th>Controller</th><th>On the Atari</th></tr>
<tr><td>Left stick, D-pad</td><td>The joystick (both at once, as the Atari's joystick is digital)</td></tr>
<tr><td>A, B</td><td>The joystick's fire button</td></tr>
<tr><td>START, SELECT</td><td>The Atari's START and SELECT</td></tr>
</table>

## Paddles {#paddles}

With **PADDLES** in a port, a **DIAL** control turns the paddle: circle your
finger around it, and the paddle turns as far as your finger goes. It stops at
both ends, as a real paddle's knob does, and you feel a tick as it turns and a
bump at each end (with [haptics](input.md#haptics) on). **PADDLE FIRE** is
its button. The controls editor's **PADDLES** row has the DIAL and PADDLE
FIRE.

<div class="screenshot"><img alt="Super Breakout's screen on the Atari, the wall of coloured bricks and BREAKOUT ONE PLAYER, with the Paddles profile: START and SELECT, OPTION and SPACE at the top, the DIAL on the left with its needle pointing up, and PADDLE FIRE on the right" src="screenshots/atari-06-paddles.jpg"/></div>

<p class="caption">Above: <strong>Super Breakout</strong> with the PADDLES in port 1. Turn the DIAL to move the bat.</p>

## Built-in profiles {#builtin-profiles}

Joystick and Paddles have START, SELECT, OPTION and SPACE beside their
controls, the keys games most often ask for:

<table class="gesture-table">
<tr><th>Profile</th><th>What it has</th></tr>
<tr><td>Gamepad</td><td>A controller's buttons only (see <a href="#controller">Controller</a>)</td></tr>
<tr><td>Joystick</td><td>A joystick and its <strong>FIRE</strong> button</td></tr>
<tr><td>Paddles</td><td>A DIAL and PADDLE FIRE. Put the PADDLES in a port first</td></tr>
</table>

The Atari's joystick is digital: on the strips it has eight arrows round it,
and the one it's pushing lights up ([Touchscreen](input.md#touchscreen)).

## Speed and sound {#speed}

[SPEED](system.md) offers 0.5X, 1X (normal), 2X or 3X.

[FAST LOADING](system.md), when ON, runs a tape or disk load as fast as your
phone can, with the sound off. It's OFF to start with. A game that reads its
disk while you play also runs flat out and silent for that moment.

[AUDIO](system.md) has MUTE and SPEAKER. The Atari has no sound card to add.

## The picture {#picture}

The Atari's whole screen is the picture, as wide and as tall as the game
draws it, so there's no border to show or hide.

## RESET {#reset}

<span class="kbd">SYS</span> → **RESET** switches the Atari off and on again,
with the disk and cartridge in as they are now, so the game starts again. A
program or tape starts again from its file.
