## Loading Disks {#loading-disks}

Tap <span class="kbd">LIBRARY</span> on the toolbar to open your game library.
It shows your disks as **title cards**: all the disks of one game are one
card, with a clean name, instead of a long list of file names.

<div class="screenshot"><img alt="Disk library with numbered callouts: the drives, Change Folder, Asimov Library, the title count and FIND, REFRESH, LIST, and the title cards, among them three compilations marked 3 PROGRAMS, 4 PROGRAMS and 6 PROGRAMS" src="screenshots/03-library-grid-annotated.jpg"/></div>

<p class="caption">Above: The disk library, with compilation disks (<strong>3 PROGRAMS</strong>, <strong>4 PROGRAMS</strong>, <strong>6 PROGRAMS</strong>), games with several disks (<strong>2 DISKS</strong>), and pictures set for some cards.</p>

<ul class="callout-list">
<li><strong>Drives</strong> - what's in D1, D2 and HD, with ⏏ to take a disk out. To put a disk in, use the buttons on its <a href="#title-page">title page</a></li>
<li><strong>Set Folder / Change Folder</strong> - choose the folder where your disk images live</li>
<li><strong>Asimov Library</strong> - browse and download disks from the online Asimov archive</li>
<li><strong>Top bar</strong> - how many titles, FIND, REFRESH, <strong>☰ LIST</strong> and <strong>✕</strong> to close</li>
<li><strong>Title cards</strong> - one per game. Tap one to open its page</li>
</ul>

With more than 24 cards, an **A-Z** strip on the right lets you tap a letter
to jump there, or slide your finger up and down it: the cards follow as you
go, and a big letter beside the strip shows where you are.

### The first time you open a folder

Making the cards means reading every file name in the folder, which can take a
while in a big folder, so Pocket6502 waits for you. The first time, a banner
says **Title cards aren't built for this folder yet**. Tap **BUILD**. You'll
see "Reading your disks… 1200 of 5000" while it works. The cards are kept, so
next time they show at once.

- If you add, delete or rename disks outside the app, the banner says
    **Folder changed.** Tap **UPDATE** to bring the cards up to date
- **REFRESH** on the top bar does the same at any time. Use it if the cards
    look out of date and no banner shows
- Disks you download with the Asimov Library are added straight away
- Subfolders show as folder cards. Tap one to open it, and **.. (back)** to
    go back up. Folders are how you sort games into groups of your own (see
    [Organising games your own way](#organising))

### Reading a card

- **The picture** is one you chose with [SET AS PICTURE](#pictures). Until
    then the card shows the name on a coloured background, always the same
    colour for the same game
- **The strip under the picture**: **IN D1**, **IN D2** or **IN HD** (amber)
    when one of its disks is in a drive, and on the right how many disks it
    has (**6 DISKS**), **HD** for a hard disk, or **4 PROGRAMS** (amber) for a
    disk with several games or programs on it (see [Disks with several
    programs](#programs))
- **Under the name**: the subtitle (*Secret of the Inner Sanctum* under
    *Might and Magic*), tags from the file name (*4am crack*), or "5 of 8
    disks" when some of the game's disks aren't in the folder
- Long names get two lines. A name that doesn't fit scrolls once, then ends
    in "…". The full name is on the title page
- **IIgs** cards are Apple IIgs games. They stay in the list, but this
    emulator can't run them

<div class="tip">Names, disk numbers and boot disks come from a list of the
Asimov archive built into the app, so disks downloaded with the
<a href="#asimov-library">Asimov Library</a> nearly always get the right title.
Other disks are grouped by their file names: <em>Ultima V - Disk 1</em>,
<em>ultima_v_disk2</em> and <em>Side B</em> are understood. If a disk lands on
the wrong card, see <a href="#fixing-cards">Fixing a card</a>. Your files are
never renamed or moved.</div>

### Searching with FIND {#find}

The disk library, the profile list and the Asimov Library all search the same
way. Tap **FIND** and start typing: the list shows only what matches as you
type, with how many match (e.g. *12 / 340*). Case doesn't matter. Tap
**CLEAR** to empty the box and see everything again.

In the disk library FIND looks at the titles, the games on a compilation disk
and the file names, so *choplifter* also finds a disk named
*angel-1\_choplifter\_minitman\_phaserfire.dsk*.

### The title page {#title-page}

Tap a card to open its page. This is where you start the game and put its
disks in the drives.

<div class="screenshot"><img alt="The title page of a game with several disks, with numbered callouts: the picture, the name and disk count, the BOOT, LOAD SAVE and PROGRAMS ON DISK buttons, the disk rows with ★ BOOT on the disk BOOT starts, ☆ BOOT on the others, D1 and D2 buttons and MOVE TO TITLE, and RENAME" src="screenshots/20-title-page-annotated.jpg"/></div>

<p class="caption">Above: The page of <strong>Ultima V</strong>, with all 8 disks in the folder and none in a drive yet.</p>

<ul class="callout-list">
<li><strong>The picture</strong>, or "▣ NO PICTURE YET" and instructions on how to set one.
  <strong>CLEAR PICTURE</strong> under it removes a picture</li>
<li><strong>Name and facts</strong> - the name (at most two lines; a longer
  one ends in "…"), subtitle, tags and how many disks, then
  what its disks are doing:
    <ul>
<li><em>playing now</em> - this game is running</li>
<li><em>in D1</em> (as in the screenshot above), <em>in D2</em> or
      <em>in HD</em> - its disks are in those drives, but the game isn't
      running (for example, you put a disk in but haven't started it, or you
      swapped one in while playing another game)</li>
<li>nothing - none of its disks are in a drive</li>
</ul>
</li>
<li><strong>The buttons</strong> - <strong>▶ BOOT</strong> starts the game.
  <strong>★ LOAD SAVE</strong> shows only this game's save states; loading one
  takes you straight to the game. <strong>PROGRAMS ON DISK</strong> lists what's
  on the disk (see <a href="#programs">Disks with several programs</a>). A disk
  with several programs also has <strong>▶ START A PROGRAM</strong>. If the
  buttons don't fit on one line, they carry on on the next</li>
<li><strong>The disks</strong> - under a line, one row each, in order, with
  D1 / D2 (or HD) buttons and <strong>MOVE TO TITLE</strong>. On a game with
  several disks, each one BOOT could start also has a BOOT mark:
  <strong>★ BOOT</strong>, lit, on the disk BOOT starts, and
  <strong>☆ BOOT</strong> on the others (see <a href="#booting">Starting a game</a>)</li>
<li><strong>RENAME</strong> - change the name shown on the card, up to 80
  characters. <strong>ORIGINAL NAME</strong> brings back the first name; SAVE
  stays grey while the box is empty. Your files aren't renamed</li>
</ul>

### Starting a game (BOOT) {#booting}

Tap **▶ BOOT**. The boot disk goes into **D1** (or **HD** for a hard-disk
game) and the Apple II starts it.

- **Which disk:** for games in the built-in Asimov list, the disk the game
    starts from (*Program*, *Boot*, *Disk 1*). Otherwise Pocket6502 picks the
    likeliest disk: one named *boot*, *program*, *master* or *player*, then
    the lowest disk number or side A, then the first name A-Z
- The disk BOOT starts has a lit **★ BOOT** on its row. To start from
    another disk, tap **☆ BOOT** on that row: it lights up, and BOOT starts
    that disk from now on. This works on any card, including games in the
    built-in list. Tap ☆ BOOT on the list's own disk to go back to it
- When Pocket6502 can only guess, no ★ BOOT is lit and the page says *BOOT
    asks which disk · or tap ☆ BOOT on one to choose*. Tapping **▶ BOOT** then
    lists the disks, with **▶** on the likeliest one. The disk you pick is
    remembered, so BOOT doesn't ask again
- A disk you [moved onto the card](#fixing-cards) from another game is never
    BOOT's pick, even if its name reads *Disk 1*. To start from it, tap its
    **☆ BOOT**
- Disks of **other games** are taken out of the drives (and any saves on
    them are written back to your files). Disks of the same game stay where
    they are
- BOOT starts the game straight away (or as soon as you pick a disk, when it
    asks), even if another game is running. To come back to the game you're
    playing, make a save state with <span class="kbd">SAVES</span> → **★
    SAVE** before you open the library

<div class="screenshot"><img alt="Which disk do you want to start from? BOOT will start it from now on. Over the A Question of Scruples (4am crack) page: ▶ Disk A, then Disk B, then CANCEL" src="screenshots/31-boot-asks.jpg"/></div>

<p class="caption">Above: <strong>▶ BOOT</strong> on the 4am crack of <em>A Question of
Scruples</em>, which isn't in the built-in list. The <strong>▶</strong> marks
the likeliest disk; the one you pick gets the lit ★ BOOT.</p>

### Putting a disk in a drive

Each disk row has **D1** and **D2** buttons (**HD** for a hard disk). Tap one
to put that disk in that drive; the button lights up. Tap a lit button to take
the disk out again. This is how you put the second disk of a two-disk game in
D2, or swap disks while you play.

During a game, the **D1 ▾** and **D2 ▾** lights on the toolbar are quicker:
see [Swapping disks quickly](getting-started.md#quick-swap). And if you open
the library while a game with several disks is running, it opens straight on
that game's page.

### Missing disks

For games in the built-in list, Pocket6502 knows all of the game's disks, so
the page also lists the ones that aren't in this folder, greyed out, marked
*not in this folder*.

- If the missing disk is in **another folder whose cards you've built**, the
    row says where it is, such as *in folder "More"*, and its D1 / D2 buttons
    still work. A folder here is a real folder on your phone, such as a
    subfolder of your disk folder, not another card. A disk in the folder you
    chose with Set Folder says *in folder* and that folder's name, or *in your
    main disk folder* if your phone doesn't give the name
- If you moved the disk onto **another card** in this folder with [MOVE TO
    TITLE](#fixing-cards), the row says *on the* … *card* (for example *on the
    Bandits card*) and has no D1 / D2 buttons. Open that card and use **Put
    back** to bring it home
- If the **boot disk** is missing, the page says so and the button becomes
    **▶ BOOT ANOTHER DISK**, which asks which disk to start from
- If a disk was deleted or renamed since the cards were built, BOOT or D1 /
    D2 shows a **PROBLEM** message saying the file isn't in its folder any
    more. Nothing in the drives changes, so a game you're playing carries on.
    The **Folder changed** banner then offers **UPDATE**

### Fixing a card {#fixing-cards}

Names can fool the grouping. A disk you renamed (*wastboot\_mine.dsk*) isn't
found in the built-in list any more, and *zork\_1*, *zork\_2* and *zork\_3*
look like three disks of one game. You can fix both by hand. The fixes are
kept in the app; your files aren't changed.

**Moving a disk to another card:**

1. Open the title page of the card the disk is on now
2. Tap **MOVE TO TITLE** on that disk's row
3. Pick the card it belongs on, or **New title** to give it a card of its own

<div class="screenshot"><img alt="The Ultima V title page with a callout on the MOVE TO TITLE button of the Program disk row" src="screenshots/23-move-to-title-button.jpg"/></div>

<p class="caption">Above: <strong>MOVE TO TITLE</strong> (1) is at the end of every
disk row that's in the folder. Greyed-out missing disks don't have it. Tap it to
choose where the disk goes.</p>

<div class="screenshot"><img alt="The MOVE TO TITLE dialog for boulderdash_1.dsk with callouts: 1 on New title at the top, 2 on the first of the other titles in the folder" src="screenshots/22-move-to-title-annotated.jpg"/></div>

<p class="caption">Above: The list that opens, for a Boulder Dash disk.</p>

<ul class="callout-list">
<li><strong>New title</strong> - gives the disk a card of its own, for a disk
  wrongly joined to another game. Not shown when the disk already has a card to
  itself</li>
<li><strong>The other cards</strong> in this folder, with how many disks each
  has. Tap one to move the disk there. If that game has missing disks, it then
  asks <strong>As which disk?</strong>: pick one (for example <em>Boot</em>) and
  the disk takes its place, so BOOT works again. <strong>Just add it</strong>
  keeps the disk's own name</li>
</ul>

**Putting a disk back:** if you moved a disk to the wrong card, open the card
it's on now. Here, *boulderdash\_1.dsk* was moved onto **Bandits**:

<div class="screenshot"><img alt="The Bandits title page: rows 1 Bandits, bandits.dsk with ★ BOOT lit and 2 Disk 1, boulderdash_1.dsk with ☆ BOOT. Callout 1 on the boulderdash_1.dsk row; callout 2 on that row's MOVE TO TITLE button" src="screenshots/24-moved-disk-annotated.jpg"/></div>

<p class="caption">Above: The Bandits page. The moved disk is just another row. BOOT
still starts bandits.dsk (★ BOOT); tap ☆ BOOT on the moved disk to start from it
instead (see <a href="#booting">Starting a game</a>).</p>

<ul class="callout-list">
<li><strong>The moved disk</strong> - boulderdash_1.dsk, which doesn't
  belong to Bandits</li>
<li>Its <strong>MOVE TO TITLE</strong> - tap it</li>
</ul>

<div class="screenshot"><img alt="The MOVE TO TITLE dialog for boulderdash_1.dsk with callouts: 1 on Put back, Undo the move: back where the catalog puts it; 2 on New title" src="screenshots/25-put-back-annotated.jpg"/></div>

<p class="caption">Above: The list for a disk you've moved.</p>

<ul class="callout-list">
<li><strong>Put back</strong> (in amber) - shown only for a disk you've moved
  to another card or to a New title. It returns the disk to the card it was on
  before, here Boulder Dash, and clears any <strong>As which disk?</strong>
  choice</li>
<li><strong>New title</strong> - as above, a card of its own</li>
</ul>

<div class="tip">A move is kept for that file name. If you rename the file
again, the move is forgotten and the disk is grouped afresh.</div>

### Organising games your own way {#organising}

A card is always **one game**: its disks, one BOOT, one picture, its saves. To
sort games into groups of your own, such as *RPG* or *Action*, use **folders**
on your phone, not cards:

1. In your phone's Files app, make folders inside your disk folder, for
    example *RPG* and *Action*
2. Move the disk files into them: all of Ultima I-V and your SSI games into
    *RPG*, Bandits and Galaxian into *Action*
3. In Pocket6502, tap **UPDATE** (or **REFRESH**). Each folder shows as a
    folder card; tap one and **BUILD** it the first time

Inside each folder, disks are grouped into games as usual, so Ultima V's disks
are still one Ultima V card with its own BOOT.

<div class="tip">Organise first, then play. Pictures, RENAME, MOVE TO TITLE
and PROGRAMS ON DISK are kept per folder, so they don't follow a disk to a new folder. A save
state made before the move still loads, from its own copy of the disk, but
what the game writes to disk then doesn't reach the file you moved.</div>

Don't use **MOVE TO TITLE** to make a shelf like *RPG* out of one card: BOOT
would only start one of the games, and the moved disks lose their names and
their place in their own game.

### Disks with several programs {#programs}

Some disks hold several games or programs: compilations, cracked collections,
utility disks. Their card lists the programs (*Congo · Cyclod · Gold Rush …*)
and says **4 PROGRAMS** in amber. **BOOT** starts the disk, and you pick the
program from its own menu, as on a real Apple II. Or skip the menu with [START
A PROGRAM](#start-a-program).

A card is one **title**; the games and programs on its disk are **programs**.
So the library counts *28 TITLES*, and a compilation's card says *6 PROGRAMS*.

<div class="screenshot"><img alt="The page of the compilation disk Autobahn, Burnout, Formula 1 Racer, Intlgr…, playing now: callout 1 on the name, cut off with … after two lines; 2 on START A PROGRAM next to BOOT; 3 on PROGRAMS ON DISK next to LOAD SAVE" src="screenshots/26-compilation-page-annotated.jpg"/></div>

<p class="caption">Above: The page of a compilation disk with six driving games. Its name lists them all, so it stops after two lines.</p>

<ul class="callout-list">
<li><strong>The name</strong> - a compilation's name can list every game, so
  it stops after two lines with "…". PROGRAMS ON DISK shows them all</li>
<li><strong>▶ START A PROGRAM</strong> - starts one program, skipping the
  disk's menu</li>
<li><strong>PROGRAMS ON DISK</strong> - the card's list of programs</li>
</ul>

### PROGRAMS ON DISK {#programs-on-disk}

Tap **PROGRAMS ON DISK** on a title page to see and change the list of
programs for its card. It opens **Programs on this disk**, with two sides,
like a file manager:

<div class="screenshot"><img alt="Programs on this disk: ON THE DISK (6) on the left says Everything the disk lists is on the card; ON THE CARD (7) on the right has the line ✓ linked, ! fix, ? no file, tap to pick file, then Formula 1 Racer, Gran Prix, Spy Hunter, Burnout, Night Driver and Autobahn, each with a tick before it, and Bolo with a question mark. Callouts: 1 ON THE DISK, 2 ON THE CARD, 3 the line that explains the icons, 4 the icon before a program, 5 the Add a program box, 6 SAVE and CANCEL" src="screenshots/27-programs-on-disk-annotated.jpg"/></div>

<p class="caption">Above: <strong>Programs on this disk</strong> for the same disk. All six of the disk's files are on the card, each with a ✓; <em>Bolo</em> was typed in, and its <strong>?</strong> says no file on this disk has that name.</p>

<ul class="callout-list">
<li><strong>ON THE DISK</strong> (left) - the files the disk's catalog lists
  that aren't on the card yet. Tap one to move it to the card. A long name
  scrolls sideways when you swipe it. A file a program already uses isn't
  listed, even when the names are written differently (<em>Beach Head</em> on
  the card uses <em>BEACH-HEAD</em>)</li>
<li><strong>ON THE CARD</strong> (right) - the card's programs, numbered.
  Tap a name to change it, <strong>▲</strong> / <strong>▼</strong> to move it,
  <strong>✕</strong> to remove it (a file from the disk goes back to the left).
  Tap an empty part of the screen, or <strong>Done</strong> on the keyboard,
  when you've finished typing</li>
<li><strong>The line under ON THE CARD</strong> - what the three icons mean</li>
<li><strong>The icon before each program</strong> - whether
  <a href="#start-a-program">START A PROGRAM</a> knows which file to start it
  from: <strong>✓</strong> it does, <strong>!</strong> (amber) it needs fixing,
  <strong>?</strong> no file. Tap it to pick the file (see
  <a href="#linking">Linking a program to its file</a>)</li>
<li><strong>Add a program…</strong> and <strong>ADD</strong> - type a name
  the disk doesn't list, for example when it can't be read</li>
<li><strong>SAVE</strong> keeps your changes; <strong>CANCEL</strong> (or
  Back) leaves the card as it was</li>
</ul>

- **ADD ALL FROM DISK**, under the left side when it lists files, moves all
    of them to the card at once
- A name that's already on the card can't be added again, even written
    differently: *Beach-head* is the same as *Beach Head*
- A card can list up to **64** programs, each up to 80 characters
- With no programs listed, the card shows as one title. List two or more and
    it shows them, with **N PROGRAMS**
- The left side reads 5.25" disks: *.dsk*, *.do*, *.po*, *.2mg*, *.nib*,
    *.woz*, and *.zip* / *.gz* holding one of these, with DOS 3.3 or ProDOS on
    them. For a hard disk, a copy-protected disk or another kind of disk it
    says **Can't read this disk**: type the programs on the right instead
- For a game with several disks, the left side lists the files of all of
    them
- Like the other fixes, the list is kept in the app, for this folder. Your
    files aren't changed

### START A PROGRAM {#start-a-program}

On a disk with several programs, **▶ START A PROGRAM** starts one of them
straight away, without going through the disk's menu. Tap it and pick from
**Start which program?**:

<div class="screenshot"><img alt="The Start which program? dialog: rows for Formula 1 Racer, Gran Prix, Spy Hunter, Burnout, Night Driver and Autobahn, each with its file and Binary under it and a START button; the note that it skips the disk's menu; the amber line 1 program has no file. Link it in PROGRAMS ON DISK; and CANCEL and PROGRAMS ON DISK buttons" src="screenshots/28-start-which-program.jpg"/></div>

<p class="caption">Above: <strong>Start which program?</strong> The list scrolls; <em>Bolo</em> isn't in it, so the amber line says one program has no file.</p>

- Each row shows the program, the file it starts and the file's type (*OIL
    BARON · Applesoft BASIC*). Tap **▶ START**
- Pocket6502 starts that file instead of the disk's menu. A message says
    *Starting …*. The disk itself is never changed
- It's best effort. If it can't start the file, the disk simply boots to its
    own menu, and you pick the program there
- Some programs need the menu to set things up first. If one doesn't run
    properly this way, use **BOOT**
- If some of the card's programs have no file to start, an amber line under
    the list says how many, with a **PROGRAMS ON DISK** button next to
    **CANCEL** to link them

**When it's offered:**

- The card lists two or more programs, and at least one of them has a file
    it can start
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
II Plus and IIe don't have it built in. BOOT works only if the disk's own menu
loads it.</div>

### Linking a program to its file {#linking}

START A PROGRAM needs to know which file on the disk each program is. In
PROGRAMS ON DISK, the icon before each program shows how it stands, and a line
under **ON THE CARD** explains the three:

<table class="gesture-table">
<tr><th>The icon</th><th>What it means</th></tr>
<tr><td>✓</td><td>It has a file: you moved it across from the disk, or picked it (it stays linked if you change the program's name). Or a file has the same name, ignoring case, spaces and punctuation (<em>Spy's Demise</em> and <em>SPYS DEMISE</em>): change the name and that link is lost</td></tr>
<tr><td>! (amber)</td><td>It needs fixing: more than one file has that name, or the file it was linked to has gone (for example the disk was replaced). Until you pick one, it isn't offered</td></tr>
<tr><td>? (dim)</td><td>No file has that name. Pick one, or it isn't offered</td></tr>
</table>

Tapping the icon opens **Start "…" from which file?**: the files it can start,
with the names closest to the program's at the top, and **●** on the one in
use. With several disks, each file also says which disk it's on. Your pick is
kept when you tap **SAVE**.

<div class="screenshot"><img alt='The Start "Formula 1 Racer" from which file? dialog: ● FORMULA 1 RACER at the top, then ○ GRAN PRIX, SPY HUNTER, BURNOUT, NIGHT DRIVER and AUTOBAHN, each marked Binary, and CANCEL' src="screenshots/29-link-file.jpg"/></div>

<p class="caption">Above: Picking the file for <strong>Formula 1 Racer</strong>. The ● shows the file it uses now.</p>

<div class="tip">To keep a program out of START A PROGRAM, remove it from the
card with <strong>✕</strong>.</div>

### Apple IIgs games {#iigs-games}

Apple IIgs games carry an **IIgs** badge on their card. BOOT switches to the
IIgs by itself, and back to your Apple II model for an Apple II game. The page
has a **ROM** row: **AUTO** (the default: ROM 03 if it's in your ROM folder,
else ROM 01), **03** or **01**. Some old IIgs games only start on ROM 01;
choose it once and BOOT always starts that game on it. You need only the ROM
the game uses. If the one you chose isn't in your ROM folder, the page says
so, and BOOT opens SYS → ROMS. RESET and saves keep the ROM the IIgs is
running on.

<div class="screenshot"><img alt="The page of the Apple IIgs game Alien Mind, 4 disks: BOOT, LOAD SAVE and PROGRAMS ON DISK, then the ROM row with AUTO lit, 03 and 01, and under it AUTO starts it on ROM 01: it only runs on that one. Below, the disk rows Disk 1 with ★ BOOT, Disk 2 and Disk 3 with ☆ BOOT" src="screenshots/42-iigs-title-page.jpg"/></div>

<p class="caption">Above: The page of <strong>Alien Mind</strong>. Under the ROM
row, the page says which ROM AUTO picks for this game, and why.</p>

### The IIgs System disk (GS/OS) {#iigs-system-disk}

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
subfolder of the disk folder.</p>

### The file list

Prefer plain file names? Tap **☰ LIST** on the top bar for the list of files
in the folder, and **▦ GRID** to go back to the cards. The Asimov Library also
uses this layout. The list is also where you rename folders and delete disks
and folders: see [Renaming and deleting](#renaming-deleting).

<div class="screenshot"><img alt="The file list with numbered callouts: drives, eject, Change Folder, Asimov Library, the files in the folder, and close" src="screenshots/03-disk-browser-annotated.jpg"/></div>

<p class="caption">Above: The file list with <strong>Wavy Navy</strong> in drive D1.</p>

<ul class="callout-list">
<li><strong>Drives</strong> - D1, D2 and HD. Tap a drive to choose where the next disk goes</li>
<li><strong>Eject (⏏)</strong> - removes the disk from that drive</li>
<li><strong>Padlock</strong> (D1 and D2, next to ⏏) - tap it to write-protect
  the disk, so the game can read it but not change it. Closed on a silver
  patch, like the write-protect stickers on real floppies, while on; open
  while off. Same as <strong>WRITE PROTECT</strong> in the drive's quick swap
  menu</li>
<li><strong>Set Folder / Change Folder</strong> - choose the folder where your disk images live</li>
<li><strong>Asimov Library</strong> - browse and download disks from the online Asimov archive</li>
<li><strong>Your disks</strong> - folders and disk images in your folder</li>
<li><strong>✕</strong> - close the disk library</li>
</ul>

In the list, the target drive works like this:

1. Tap **Set Folder** (the first time) and choose the folder that holds your
    disk images
2. Tap the drive you want: **D1**, **D2** or **HD**. It's highlighted
3. Tap a disk in the list on the right. It goes into the highlighted drive

<!-- Python-Markdown merges adjacent lists -->

- Tap a folder to open it; tap **← ..** at the top to go back
- The header shows how many items the folder has, e.g. **LOCAL (29)**
- The disk that's in the highlighted drive is highlighted in the list
- Each disk has a coloured badge showing its type (DSK, WOZ, NIB, 2MG, HDV,
    ZIP…)
- Long names scroll so you can read them
- Drag the scroll bar on the right to move quickly through a long list

<div class="tip">When <strong>HD</strong> is the target, only hard-disk images
(<span class="kbd">.hdv</span>) are listed. When D1 or D2 is the target, they're
hidden.</div>

#### Renaming and deleting {#renaming-deleting}

Long-press a folder or a disk in the list to select it. While something is
selected, a tap selects or drops more, and the top bar shows how many:

- **RENAME** - with one folder selected, gives it a new name. Its cards,
    your edits and pictures, and those of the folders inside it, go with it
- **DELETE** - deletes everything selected, after asking. A folder goes with
    everything in it. This can't be undone
- **CANCEL** - selects nothing

<div class="tip">Disks can't be renamed here: the library knows a game's disks
by their file names, so a renamed disk would lose its card. A disk that's in a
drive can't be deleted, and nor can the folder it's in, until you eject it.</div>

<div class="tip">Some games use two floppies. Put the boot disk in D1 and the
other disk in D2. To swap a disk, just tap a different one - you don't need to
eject first. During a game, tapping <strong>D1 ▾</strong> or <strong>D2 ▾</strong>
on the toolbar is quicker; see <a href="getting-started.md#quick-swap">Swapping disks quickly</a>.</div>

### Games that save to disk

When you insert a disk, Pocket6502 copies it into the app's own storage and
the game runs from that **working copy**. Your disk image file isn't touched
while you play.

When a game saves (high scores, saved games, characters), the change goes into
the working copy first. Pocket6502 then copies it back to your file
automatically when you:

- swap or eject the disk
- leave the app (switch away or go to the home screen)
- load a save state
- close the app

Only disks that have changed are written back. If your file can't be written
(for example, it was moved or deleted), a **PROBLEM** message tells you which
disk, and the changes are kept in the app's storage instead.

<div class="warn">Don't copy a disk image off your phone while the game is
running. Your file only gets the game's latest saves after one of the moments
above, so leave the app first.</div>

### Asimov Library {#asimov-library}

Tap **Asimov Library** to browse the online Asimov Apple II archive. Search a
folder with [FIND](#find), then tap ⬇ to download a disk. Disks are saved into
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

#### Zip files {#asimov-zips}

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

<div class="warn">Set a disk folder first. Without one, the button reads
<strong>Asimov Library · Set Folder</strong> and asks you to choose a folder.</div>

### Pictures {#pictures}

Give a card a picture of the game itself, taken from the screen while you
play:

1. Play the game until the screen shows something you like: the title screen,
    a map, your party
2. Tap <span class="kbd">SAVES</span> → **▣ SET AS PICTURE**
3. A message says **Picture set for** and the game's name, so you can see it
    went to the right card

<div class="screenshot"><img alt="The GAME menu open over The Bard's Tale III title screen: SAVE, LOAD, SET AS PICTURE, and AUTOSAVE SESSION with OFFER next to it" src="screenshots/21-game-menu.jpg"/></div>

<p class="caption">Above: The <strong>SAVES</strong> menu over the title screen of <strong>The Bard's Tale III</strong>, a good picture for its card.</p>

- The picture goes to the game you started with BOOT (or loaded from a save
    state), even if you've swapped other disks in since
- It stays until you set another one, or tap **CLEAR PICTURE** on the title
    page. Pictures are never replaced on their own
- If the running disk isn't in your disk folder (for example, you deleted
    the file), it says **This disk isn't in your disk folder** and nothing
    changes. With no game running, the item is greyed out
- Pictures are kept in the app's storage, not in your disk folder. If you
    rename the game's files, the card may go back to its plain cover

<div class="tip">Pocket6502 never downloads box art or screenshots. Every
picture is one you took.</div>
