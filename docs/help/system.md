The **SYS** menu holds the controls for the machine itself: restarting it,
switching it off, its speed, its sound, its model and its ROMs.

To open it, tap <span class="kbd">SYS</span> on the toolbar at the bottom of
the screen.

<div class="screenshot"><img alt="The SYS menu open over the title screen of A Question of Scruples. It lists RESET, POWER OFF, SPEED 1X, AUDIO S 100% MB 100%, MODEL IIe Original and ROMS USER SUPPLIED" src="screenshots/35-sys-menu.jpg"/></div>

<p class="caption">Above: The SYS menu while playing <strong>A Question of Scruples</strong> on an Apple IIe. This machine has no FAST LOADING and no ports item.</p>

Some items show their current setting on the right, for example **1X** next to
**SPEED**. An item with a **&gt;** opens a page of its own.

<table class="gesture-table">
<tr><th>Item</th><th>What it does</th></tr>
<tr><td>RESET</td><td>Restarts the machine and the game in its drives. If the machine isn't running yet, RESET starts it</td></tr>
<tr><td>POWER OFF</td><td>Switches the machine off and takes you back to the start screen. It is greyed out when nothing is running. See <a href="#power-off">Switching off</a></td></tr>
<tr><td>SPEED &gt;</td><td>How fast the machine runs. 1X is the real machine's speed. Your machine's page lists the speeds it has</td></tr>
<tr><td>FAST LOADING</td><td>Only on the C64, the Atari and the Amiga. It makes tapes and disks load in seconds instead of minutes. See the list below</td></tr>
<tr><td>AUDIO &gt;</td><td>The sound. You can mute it or change the speaker's volume. If the machine has a sound card, its volume is here too</td></tr>
<tr><td>Ports &gt;</td><td>Only on a machine with ports for a joystick, a mouse or paddles. It is named as on the machine. It shows what is plugged into each port. Your machine's page lists them</td></tr>
<tr><td>MODEL &gt;</td><td>Chooses which machine and model you use. See the list below</td></tr>
<tr><td>ROMS &gt;</td><td>Opens <a href="#roms">ROM SETUP</a></td></tr>
</table>

More about some of the items:

- **SPEED** - the app remembers your choice. When the speed isn't 1X, the
    toolbar shows it in amber, for example **2X**. Loading a save state also
    brings back the speed it was saved at.
- **FAST LOADING ON** - while the machine loads from a tape or a disk, it runs
    as fast as your phone can, with the sound off. Some games load more while
    you play, for example their next level. Those loads are fast too. On the
    Amiga, the drives read each disk at once instead, and the sound stays on.
- **FAST LOADING OFF** - loading runs at the speed set in **SPEED**. You hear
    the music some games play while they load. This is how it starts. The app
    remembers your choice.
- **MODEL** - the page lists every model of every machine, under the maker's
    name (**APPLE**, **COMMODORE**, **ATARI**, **AMIGA**). Your machine's page
    lists its models.
- **Changing the model** - the new model starts switched off. If a game is
    running, it is switched off first, the same way as with **POWER OFF**. To
    start the new model, tap **RESET**, or start a game with **BOOT**.

### Switching off {#power-off}

**POWER OFF** switches the machine off. Use it when you want to change disks
and take your time, with no game running that could write to a disk while you
swap it.

It switches off straight away, without asking, because nothing is lost:

- The game is kept as your [AUTOSAVE SESSION](saves.md#resume), the same as
    when you leave the app. This doesn't happen if the
    [AUTOSAVE SESSION](saves.md#autosave-session) setting is **OFF**.
- Anything the game wrote to its disks is saved to your files.
- The disks stay in the drives. A disk you set to **WRITE PROTECT** stays
    write-protected, also when you continue the game.

You are back on the start screen. From there you can:

- Tap **▶ CONTINUE** to go back into the game. It shows when AUTOSAVE SESSION
    is **OFFER ON START** or **AUTO RESUME**. With AUTO RESUME the app doesn't
    go back in by itself this time, because you switched off on purpose.
- Or change disks in the [library](library.md), and tap **BOOT** to start
    the game from the beginning.

## ROM files {#roms}

A ROM is the built-in software of a real machine. Pocket6502 doesn't include
any machine's ROMs. You supply your own. Only use ROMs from hardware you own.

The Atari 8-bit doesn't need any. It has free replacements built in, called
AltirraOS and Altirra BASIC. If you have Atari's own ROMs, it uses those
instead.

The **ROM SETUP** screen opens by itself when the model you chose is missing
ROMs, or a game you start needs files that aren't there. It scrolls to those
files, and their rows pulse for a few seconds so you can find them. You can
also open it at any time with <span class="kbd">SYS</span> →
**ROMS**. Next to ROMS, the menu says **USER SUPPLIED**. On an Atari with no
ROMs of its own, it says **BUILT IN**.

Each machine's page lists the files it needs:
[Apple II](apple-ii.md#roms) (including the IIgs),
[Commodore 64](commodore-64.md#roms), [Atari 8-bit](atari-8-bit.md#roms) and
[Amiga](amiga.md#roms).

<div class="screenshot"><img alt="The ROM SETUP screen. Callout 1 is between the title ROM SETUP and the HELP button, above the instructions and the folder name. Callout 2 is to the right of the APPLE II models II, II Plus, IIe Original and IIe Enhanced, all READY. Callout 3 is above the buttons CHANGE FOLDER, RESCAN and CLOSE. Callout 4 is on the row for the file Apple2_Plus.rom, in the list of ROM files. Callout 5 is just left of PRESENT on the row for Apple2.rom" src="screenshots/09-rom-setup-annotated.jpg"/></div>

<p class="caption">Above: ROM SETUP with the ROMs for every Apple II model found.</p>

<ul class="callout-list">
<li><strong>The title and HELP ›</strong> - under the title, the screen says what it needs from you and shows your ROM folder. HELP › opens this part of the help</li>
<li><strong>The models</strong> - each model of the machine, with READY or MISSING. A model is MISSING while any ROM it needs is missing</li>
<li><strong>The buttons</strong> - SELECT FOLDER (CHANGE FOLDER once you have chosen one), RESCAN and CLOSE. The Back button also closes the screen</li>
<li><strong>A ROM</strong> - its name, its size and the models it is for</li>
<li><strong>Its status</strong> - whether the file was found and is correct</li>
</ul>

### Setting up ROMs

1. Put your ROM files in a folder on your phone, for example in Downloads.
2. Tap **SELECT FOLDER** (3).
3. Choose that folder.

Pocket6502 looks through the folder, and the folders inside it, for the ROMs
your machine's page lists. It recognizes each ROM by its contents: the file
must be exactly the right size, and its SHA-256 must match the known ROM. The
file's name doesn't matter. Call it anything.

Each ROM file in the list shows one status (5):

- **PRESENT** - the ROM is in your folder.
- **MISSING** - no file in your folder has this ROM's contents. A different
    version of the ROM doesn't count: its contents are different.
- **WRONG SIZE** or **WRONG HASH** - the copy Pocket6502 keeps of the ROM is
    damaged. Tap **RESCAN** to copy it again from your folder.
- **ALTIRRAOS** or **ALTIRRA BASIC** - only on the Atari. You don't have
    Atari's own ROM, so the built-in replacement is used instead.
- **WRONG FILE** - only for a support file (see below). A file of its name
    and kind is in your folder, but it isn't the right one, or it's too old.
    The row says why.

### How the list is arranged

The list has a heading for each machine: **APPLE II**, **APPLE IIgs**,
**COMMODORE 64**, **ATARI 8-BIT**, **AMIGA 500** and **AMIGA 1200**. Under
each heading:

1. The machine's models, each READY or MISSING (2).
2. Its **MACHINE ROMS**.
3. Its **CHARACTER ROMS**.
4. Its **CONTROLLER FIRMWARE**, if the machine has any. Disk drives and hard
    disks need it.
5. Its **SUPPORT FILES**, if the machine has any. These are free files from
    their makers that some games need, such as WHDLoad for the Amiga's
    WHDLoad games.

You need the ROMs for at least one model to start.

### Support files {#support-files}

A support file isn't a ROM: it's free software that some games need. Its
row shows the version found, such as **WHDLOAD 20.1**, because any recent
version will do.

While one is missing, its row has a **GET** button. Tap it to download the
file from its makers' site into your ROM folder. If you chose your ROM
folder before the app could save in it, a message first asks you to choose
it again: tap **CHOOSE FOLDER** and pick the same folder. You only do this
once.

You can also download the file yourself and put it in your ROM folder. A
version of the app without the online libraries has no GET button: the row
says where to get the file instead.

### Good to know

- The name in the list is how Pocket6502 refers to the ROM. Your file can be
    called anything. Support files are the exception: they keep the name
    they're downloaded under, such as **WHDLoad_usr.lha**.
- You can check a file yourself. Run <span class="kbd">sha256sum</span> on
    Linux, <span class="kbd">shasum -a 256</span> on macOS, or
    <span class="kbd">certutil -hashfile &lt;file&gt; SHA256</span> on Windows.
    Compare the result with the SHA-256 on your machine's page.

<div class="tip">Added a ROM file to the folder? Starting a model that needs
it finds it by itself. Replaced or removed one? Tap <strong>RESCAN</strong>.
While the folder is checked, ROM SETUP says <strong>Checking your ROM
folder…</strong> and its buttons wait.</div>

<div class="warn">Sometimes the ROM folder can't be read, for example after it
was moved. Pocket6502 keeps using the ROMs it already copied. If RESCAN, or a
start that needs a new ROM, says it can't read the folder, tap
<strong>CHANGE FOLDER</strong> and choose the folder again.</div>
