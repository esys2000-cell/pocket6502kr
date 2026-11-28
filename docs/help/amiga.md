Pocket6502 emulates the Commodore Amiga. There are two machines:

- **A500** - the default. Most Amiga games were made for it. It has
    Kickstart 1.3.
- **A1200** - the later Amiga, with the AGA chips and more colours. It has
    Kickstart 3.1. It runs games made for the A1200, and many A500 games,
    but not all.

Each machine comes in two versions. One is the European (PAL) machine. Most
Amiga games were made for it. The other is the American one, marked
**NTSC**, which draws 60 pictures a second.

To choose the model, tap <span class="kbd">SYS</span> → **MODEL** and look
under **AMIGA**. Every Amiga game starts on the model you used last. A game's
page can change that for one game (see
[What a game starts on](library.md#game-model)).

A WHDLoad game always starts on an A1200: the A500 can't run WHDLoad. If you
last used an A500, it starts on the A1200. Its card is marked **A1200**.

Which model to pick:

- Start with the A500. Use the A1200 for games made for it (AGA games).
- A game made for an American Amiga may run slowly on a PAL Amiga, or its
    picture may not fit. Use the NTSC model for it.

## ROMs {#roms}

The Amiga needs your own copy of its Kickstart ROM. Each machine needs its
own. Put the files in your ROM folder (see [ROM SETUP](system.md#roms)). Any
names will do: each ROM is recognized by its size and SHA-256, as in the
table below. Sizes are in bytes.

<table class="gesture-table rom-table">
<tr><th>File</th><th>Size</th><th>Needed for</th><th>SHA-256</th></tr>
<tr><td>kick13.rom</td><td>262,144</td><td>A500: Kickstart 1.3 (34.5)</td><td class="hash">ee05862d8102a08436ac4056da7d549db31625c7d47b24dfb7b3c9a5c113ca53</td></tr>
<tr><td>kick13.rom</td><td>524,288</td><td>A500: the same Kickstart 1.3, saved twice over, as many copies are</td><td class="hash">1d68ba18412501d2a4b307a0a632b94a50b839c2c7c5ff2df6de2c38b99a921f</td></tr>
<tr><td>kick31.rom</td><td>524,288</td><td>A1200: Kickstart 3.1 (40.68)</td><td class="hash">6d43840d4099a74170ea0f0425b6257c3891ebcaa39c4d1840075a9ab22b5707</td></tr>
</table>

Good to know:

- An NTSC model uses the same Kickstart as its PAL model.
- The A1200 needs the A1200's own Kickstart 3.1. The A500's or A600's
    Kickstart 3.1 won't do.
- There is no built-in stand-in for Kickstart. Without yours, the model
    can't start.

WHDLoad games also need two free files, under **SUPPORT FILES** in ROM
SETUP. See [WHDLoad games](#whdload).

<div class="screenshot"><img alt="ROM SETUP at the Amiga's rows. Under AMIGA 500, A500 and A500 NTSC are READY, and kick13.rom is PRESENT. Under AMIGA 1200, A1200 and A1200 NTSC are READY, and kick31.rom is PRESENT. Under SUPPORT FILES, WHDLoad_usr.lha, WHDLOAD 20.1, and skick346.lha, KICKSTART TABLES, are both PRESENT" src="screenshots/amiga-05-rom-setup.jpg"/></div>

<p class="caption">Above: the Amiga's Kickstarts in ROM SETUP, and WHDLoad's two files under <strong>SUPPORT FILES</strong>.</p>

## Files it takes {#files}

<table class="gesture-table">
<tr><th>Files</th><th>What they are</th></tr>
<tr><td><em>.adf</em></td><td>Floppy disks</td></tr>
<tr><td><em>.adz</em>, <em>.dms</em></td><td>Packed floppy disks. They are always write-protected (see <a href="#packed-disks">Packed disks</a>)</td></tr>
<tr><td><em>.lha</em></td><td>WHDLoad games, on the A1200 (see <a href="#whdload">WHDLoad games</a>)</td></tr>
</table>

An *.adf* can also be inside a *.zip* or a *.gz*.

Hard drive files (*.hdf*) can't be used yet.

## Drives {#drives}

The Amiga has two floppy drives. Each has a light, and WRITE PROTECT, on the
toolbar. The A1200 also has a hard drive.

<table class="gesture-table">
<tr><th>Drive</th><th>What it is</th></tr>
<tr><td>DF0</td><td>The Amiga's own drive. The Amiga starts from the disk in it</td></tr>
<tr><td>DF1</td><td>The extra drive many owners plugged in. Games with two or more disks can read the next disk from it, so you swap disks less</td></tr>
<tr><td>HD</td><td>Only on the A1200: a WHDLoad game. The A1200 starts from it before DF0. It goes in when the Amiga starts</td></tr>
</table>

What happens when you put a disk in while a game is running:

- **DF0** - the disk goes in straight away, as on a real Amiga. When a game
    asks for its next disk, put that disk in DF0.
- **DF1** - nothing changes yet. The disk goes in the next time the Amiga
    starts, or after RESET.

### Packed disks {#packed-disks}

An *.adz* or *.dms* disk is packed. The Amiga can't save into a packed disk.
So its **WRITE PROTECT** stays on. If you try to switch it off, a message
tells you why.

A disk inside a *.zip* or a *.gz* also stays write-protected. The Amiga runs
it from an unpacked copy, so anything it saved would go to that copy, not to
your file.

To save games on a disk:

1. Unpack it to an *.adf*.
2. Put the *.adf* in the drive.

## WHDLoad games {#whdload}

WHDLoad runs floppy games installed on a hard drive. Each game is one *.lha*
file. There are no disks to swap, games load fast, and they save to the hard
drive. Most Amiga games can be found this way.

WHDLoad games run on the **A1200**: WHDLoad needs Kickstart 2.0 or later, and
the A500 has 1.3. A500 games run on the A1200 too. A game that needs the
A500's own Kickstart starts it inside WHDLoad, from your Kickstart 1.3.

WHDLoad games need two free files, as well as your Kickstarts. They are
listed in ROM SETUP under **AMIGA 1200**, in **SUPPORT FILES**:

<table class="gesture-table">
<tr><th>File</th><th>What it is</th><th>Where from</th></tr>
<tr><td>WHDLoad_usr.lha</td><td>WHDLoad itself, version 18.2 or later</td><td><a href="https://whdload.de/">whdload.de</a></td></tr>
<tr><td>skick346.lha</td><td>WHDLoad's tables for Kickstart 1.3 and 3.1, for games that start a Kickstart</td><td><a href="https://aminet.net/package/util/boot/skick346">Aminet</a></td></tr>
</table>

Keep their names as they are: Pocket6502 looks for these two files by name.

To get them:

1. Open <span class="kbd">SYS</span> → **ROMS**. If you BOOT a WHDLoad game
    without them, ROM SETUP opens by itself and shows you the two rows.
2. Tap **GET** on each file's row. The app downloads it from its makers'
    site into your ROM folder, and the row fills up as it comes in.
3. If the app asks you to choose your ROM folder again, tap **CHOOSE
    FOLDER** and pick the same folder. You only do this once.

You can also download the files yourself and put them in your ROM folder.
Any newer WHDLoad will do. Each row shows the version it found, such as
**WHDLOAD 20.1**.

To play a WHDLoad game:

1. Put its *.lha* file in your disk folder.
2. Tap BOOT on its card. It starts on the A1200, from HD.

Good to know:

- A game's saves go in WHDLoad's own save folder, not into its *.lha* file.
    The *.lha* file is never changed.
- A WHDLoad game starts as it would on a real Amiga from its icon: the
    icon says which version to start, and with which of WHDLoad's settings.
- Some *.lha* files hold more than one version of a game, such as one for
    the A500's chips and one for the A1200's, each with its own icon. Then
    BOOT asks **Which program do you want to start?** and lists them by
    their icons' names, each time.
- To start another version than BOOT's, add the versions in
    [PROGRAMS](library.md#programs-on-disk), then use
    [START A PROGRAM](library.md#start-a-program). A name you give a version
    there is the name BOOT's question shows too.
- To start the game again, use <span class="kbd">SYS</span> → **RESET**.

<div class="screenshot"><img alt="The question Which program do you want to start? over the Pacman Twins game page, listing Pacman and Pacman AGA, with a CANCEL button" src="screenshots/amiga-07-boot-asks.jpg"/></div>

<p class="caption">Above: a <em>.lha</em> with two versions of a game. BOOT asks which one to start.</p>

## The library {#library}

The Amiga's games are named from their file names. All the disks of one game
share one card, when their names say so, such as **Disk 1** and **Disk 2**.

You can download Amiga games from **Online Libraries**, under **AMIGA**:
floppy disks and WHDLoad games, in one list. See [Amiga games
online](library.md#amiga-online). The games you download from it are
named as the library names them, with all of a game's disks on one card.

## The keyboard {#keyboard}

The on-screen keyboard has the keys of the A500's keyboard (US). Along the
top are ESC, the ten function keys, DEL and HELP. The cursor keys are beside
the bottom rows. The number pad isn't shown.

<div class="screenshot"><img alt="The full keyboard at 45% opacity over Kickstart 1.3's picture of a hand holding a Workbench disk. The top row has ESC, F1 to F10, DEL and HELP; CTL and CAPS start the third row; the bottom row has ALT, the Amiga keys and the space bar, and the cursor keys are at the right" src="screenshots/amiga-02-keyboard.jpg"/></div>

<p class="caption">Above: the Amiga's keyboard over Kickstart's insert-disk picture.</p>

<table class="gesture-table">
<tr><th>Key</th><th>What it does</th></tr>
<tr><td>HELP</td><td>The Amiga's HELP key. What it does is up to the program</td></tr>
<tr><td>DEL</td><td>Deletes the character under the cursor</td></tr>
<tr><td>BKSP</td><td>Back space. It deletes the character before the cursor</td></tr>
<tr><td>The two A keys</td><td>The left and right Amiga keys. Use them with another key. For example, the right Amiga key and a letter chooses a menu item</td></tr>
<tr><td>ALT</td><td>The left and right ALT keys. Use them with another key</td></tr>
<tr><td>SHF, CTL</td><td>SHIFT and CTRL. Use them with another key. For example, SHIFT and 1 types <span class="kbd">!</span></td></tr>
<tr><td>CAPS</td><td>The Amiga's own CAPS LOCK</td></tr>
</table>

### In Split {#split-keys}

In [Split](input.md#split), the Amiga's keys are on three layers:

<table class="gesture-table">
<tr><th>Layer</th><th>Left strip</th><th>Right strip</th></tr>
<tr><td>ABC</td><td>A to M, then <strong>CTRL</strong> and <strong>ESC</strong></td><td>N to Z, then <strong>SHF</strong> (SHIFT) and <strong>CAPS</strong></td></tr>
<tr><td>123</td><td>Digits and symbols</td><td>More symbols</td></tr>
<tr><td>KEYS</td><td>F1 to F10, HELP and DEL; the left Amiga key, ALT and TAB</td><td>The rarer symbols, then the cursor keys, near your thumb, with ESC and CAPS beside ↑</td></tr>
</table>

This table is for the A–Z letter layout. In the TUNED layout, CTRL, ESC,
SHIFT and CAPS are all on the right strip (see
[Letter layouts](input.md#letter-layouts)).

### Your own keyboard {#physical-keys}

You can type on a USB or Bluetooth keyboard (see
[Physical Keyboard &amp; Mouse](input.md#physical-keyboard)). Each key
works as the Amiga key in the same place on the keyboard.

<table class="gesture-table">
<tr><th>Your keyboard</th><th>On the Amiga</th></tr>
<tr><td>Letters, numbers, symbols, Space, Enter, Tab, Esc</td><td>The same keys</td></tr>
<tr><td>F1 to F10</td><td>F1 to F10</td></tr>
<tr><td>Backspace</td><td>BKSP</td></tr>
<tr><td>Delete</td><td>DEL</td></tr>
<tr><td>Insert</td><td>HELP</td></tr>
<tr><td>The Windows keys, Page Up and Page Down</td><td>The Amiga keys</td></tr>
<tr><td>Home and End</td><td>The number pad's <span class="kbd">(</span> and <span class="kbd">)</span></td></tr>
<tr><td>Shift, Ctrl, Alt, Caps Lock</td><td>SHIFT, CTRL, ALT and CAPS LOCK</td></tr>
<tr><td>Arrow keys</td><td>The cursor keys</td></tr>
</table>

## Typing: Words and Paste {#typing}

- **Words** - [Words](input.md#words) has a
    [word list](input.md#word-lists) for the Amiga, called **AMIGADOS**. It
    has the Shell's commands from Workbench 1.3 and 3.1, such as
    <span class="kbd">DIR</span>, <span class="kbd">COPY</span> and
    <span class="kbd">LOADWB</span>. It also has the names of the drives and
    folders they use, such as <span class="kbd">DF0:</span> and
    <span class="kbd">S:STARTUP-SEQUENCE</span>, and their options, such as
    <span class="kbd">ALL</span> and <span class="kbd">TO</span>. While it's
    on, its commands are offered before English words.
- **Tapping words on the screen** - this doesn't work on the Amiga. The Amiga
    draws its text as pictures, so there are no words to read. With the
    mouse plugged in, a tap on the Amiga's screen is a mouse click instead.
- **Line length** - a line can be at most **255** characters long, the most
    the Shell takes. This is true for lines you type with Words and lines
    you paste.
- **Paste** - [Paste](input.md#paste) types each character with the Amiga's
    keys. A character the Amiga's keys can't type is left out.

<div class="screenshot"><img alt="Words in Split over Kickstart's picture. The word lists menu is open above the Words bar, with ENGLISH ON and AMIGADOS ON. The bar offers DIR, DIR DF0: and DIR DF1:" src="screenshots/amiga-06-word-lists.jpg"/></div>

<p class="caption">Above: the <strong>AMIGADOS</strong> word list switched on. The bar offers its commands.</p>

## Control ports {#ports}

The Amiga has two control ports, for the mouse and a joystick. To choose
what's in each port, tap <span class="kbd">SYS</span> → **CONTROL PORTS**.
It has one row for each port. Tap a row to choose what's in that port.

<div class="screenshot"><img alt="The SYSTEM menu's CONTROL PORTS page over Kickstart's picture, in Split: PORT 1 MOUSE and PORT 2 JOYSTICK" src="screenshots/amiga-04-control-ports.jpg"/></div>

<p class="caption">Above: the mouse in PORT 1 and the joystick in PORT 2, as they start.</p>

<table class="gesture-table">
<tr><th>Device</th><th>What it is</th></tr>
<tr><td>MOUSE</td><td>The Amiga's mouse, with a left and a right button. It only fits <strong>PORT 1</strong>, where it starts</td></tr>
<tr><td>JOYSTICK</td><td>A joystick with one fire button. It starts in <strong>PORT 2</strong>, the port most games read</td></tr>
<tr><td>NOTHING</td><td>An empty port</td></tr>
</table>

If a game's joystick does nothing, try it in the other port. A joystick in
PORT 1 takes the mouse's place.

Good to know:

- The ports stay as you set them, for every game.
- Sometimes a profile on the strips has a joystick, but no port has one. Then
    an amber [hint](getting-started.md#hints) on the joystick tells you,
    once.

## The mouse {#mouse}

With the **MOUSE** in PORT 1:

- The Amiga's screen is the mouse's touchpad. Drag on it to move the pointer.
    Tap it to click the left button.
- **LEFT** and **RIGHT** controls on the strips are the mouse's two
    buttons. A button stays pressed while your thumb is on it. To drag
    something, hold LEFT and drag on the screen.

To add a TOUCHPAD, LEFT or RIGHT to your own profile, look in the **MOUSE**
row of the controls editor.

You can also use your own USB or Bluetooth mouse:

1. Click the Amiga's screen. Your mouse now works as the Amiga's. Its left
    and right buttons are the Amiga's buttons.
2. To get your mouse back, press <span class="kbd">F12</span>.

## Controller {#controller}

When no profile is in use, a [controller](input.md#controller) uses the
built-in **Gamepad** profile:

<table class="gesture-table">
<tr><th>Controller</th><th>On the Amiga</th></tr>
<tr><td>Left stick</td><td>The joystick</td></tr>
<tr><td>D-pad</td><td>The cursor keys</td></tr>
<tr><td>A, B</td><td>The joystick's fire button</td></tr>
<tr><td>START, SELECT</td><td>RETURN and ESC</td></tr>
</table>

## Built-in profiles {#builtin-profiles}

The Amiga comes with these profiles:

<table class="gesture-table">
<tr><th>Profile</th><th>What it has</th></tr>
<tr><td>Gamepad</td><td>Only a controller's buttons (see <a href="#controller">Controller</a>)</td></tr>
<tr><td>Joystick</td><td>A joystick and its <strong>FIRE</strong> button</td></tr>
<tr><td>Mouse</td><td>A touchpad on the left strip, with LEFT and RIGHT, the mouse's buttons, side by side on the right. Keep the MOUSE in PORT 1</td></tr>
</table>

Joystick and Mouse also have F1 and SPACE at the top left, and RETURN and
ESC at the top right. These are the keys games ask for most often.

There is also a [built-in game profile](profiles.md#builtin-profiles) for
**Ultima IV**. Its D-pad moves you with the cursor keys. On the left strip
are 1 to 8 and 0 for your party, SPACE to pass a turn, F1 for the music and
F2 for the sound effects. On the right strip are the commands, A to Z, with
their names.

<div class="screenshot"><img alt="Speedball 2's arena, YEAR: typing in over it, with the built-in Joystick profile: F1 and SPACE at the top of the left strip, RETURN and ESC at the top of the right, the joystick at the bottom left and FIRE at the bottom right" src="screenshots/amiga-01-joystick.jpg"/></div>

<p class="caption">Above: <strong>Speedball 2</strong> with the built-in <strong>Joystick</strong> profile.</p>

## Speed and sound {#speed}

These settings are in <span class="kbd">SYS</span> (see [System](system.md)):

<div class="screenshot"><img alt="The SYS menu in Split over Kickstart's picture, listing RESET, POWER OFF, SPEED 1X, FAST LOADING OFF, AUDIO 100%, CONTROL PORTS MOUSE · JOY, MODEL A500 and ROMS USER SUPPLIED" src="screenshots/amiga-03-sys-menu.jpg"/></div>

<p class="caption">Above: the Amiga's SYS menu.</p>

- **SPEED** - 0.5X, 1X (normal speed), 2X or 3X.
- **FAST LOADING** - when it's ON, the drives read a disk at once, instead of
    at a real drive's speed. Games load in seconds, and the sound stays on.
    It's OFF at first. A few games and demos need a real drive's speed: if
    one stops while it loads, switch FAST LOADING off.
- **AUDIO** - has MUTE and SPEAKER. The drives make no noise.

## The picture {#picture}

[BORDER](view.md) shows or hides the Amiga's border. The border is the edge
of the picture round the game's screen, in the game's background colour.

- **SHOW** - the whole picture, as far as a TV could show it. This is how it
    starts.
- **HIDE** - only the part of the picture the game draws on, made as big as
    it can be in the shape of a TV's picture. Each game draws a different
    size of screen. The part shown follows the game, so a game that draws a
    bigger screen still fits.

## RESET {#reset}

<span class="kbd">SYS</span> → **RESET** switches the Amiga off and on
again. It starts again from the disk in DF0, with the disks that are in both
drives now.
