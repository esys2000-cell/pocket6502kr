Pocket6502 lets you play the games of old home computers on your Android
phone or tablet. It copies the real computers, so the games run as they did
back then.

Each computer has its own page under **Your machines** in the contents. Some
computers came in several models, and you can choose which one to use. You
choose it in <span class="kbd">SYS</span> → **MODEL**. When you start a game
from your library, the app starts the right computer for it.

The app runs with the phone held sideways. This is what you see while a game
runs.

<div class="screenshot"><img alt="The app running the game Wavy Navy. Callout 1 is on the strip of keys on the left, 2 on the game's picture in the middle, 3 on the strip of keys on the right, 4 at the left end of the row of buttons along the bottom, and 5 just above the drive lights at the right end of that row" src="screenshots/01-main-screen-annotated.jpg"/></div>

<p class="caption">Above: The game <strong>Wavy Navy</strong>, with the keys from the built-in <strong>The Bard's Tale</strong> set of controls.</p>

<ul class="callout-list">
<li><strong>Left strip</strong> - keys you tap to play. Here: number keys, some named keys and a D-pad</li>
<li><strong>The computer's screen</strong> - where the game shows</li>
<li><strong>Right strip</strong> - more keys. Here: game commands such as FIGHT, RUN and CAST</li>
<li><strong>Toolbar</strong> - the buttons SYS, SAVES, LIBRARY, INPUT, VIEW and HELP</li>
<li><strong>Drive lights</strong> - they light up when a disk is being read or written</li>
</ul>

You can change what is on the two strips (1 and 3). You can show a keyboard
there, or controls you make yourself. See [Input Modes](input.md#input-modes).

## What you need {#what-you-need}

Before you can play, you need two kinds of files:

1. **ROM files** for the computer you want to use. ROMs are the computer's
    own built-in software. The app doesn't come with them, so you add your
    own. See [ROM files](system.md#roms), and your computer's page to see
    which ones it needs.
2. **Game files.** Most games come as disk files. Some computers also take
    tapes, cartridges or program files. Your computer's page lists the kinds
    it takes. Zip files work too.

<div class="tip">You can also use a USB or Bluetooth keyboard and mouse. See
<a href="input.md#physical-keyboard">Physical Keyboard &amp; Mouse</a>. Game
controllers work too, and so do the buttons on a gaming handheld. See
<a href="input.md#controller">Controller</a>.</div>

## The Toolbar {#toolbar}

The toolbar is the row of buttons under the computer's screen. If some of
its buttons are cut off at the edge, swipe the toolbar sideways to see them.

<div class="screenshot"><img alt="The toolbar. From left to right: SYS, SAVES, LIBRARY, INPUT, VIEW, then HELP cut off by the edge, an amber 2X badge, the keyboard button, and the drive lights D1, D2 and T11" src="screenshots/02-toolbar.jpg"/></div>

<p class="caption">Above: The toolbar. HELP is cut off on the right, so you would swipe to see it. The amber <strong>2X</strong> means the game is running at double speed.</p>

This is what each button does:

<table class="gesture-table">
<tr><th>Button</th><th>What it does</th></tr>
<tr><td>SYS</td><td>Settings for the computer: reset, power off, speed, sound, what is plugged into it, the model and the ROMs. See <a href="system.md">The machine's settings</a>.</td></tr>
<tr><td>SAVES</td><td>Saving and loading your game with <strong>★ SAVE</strong> and <strong>▶ LOAD</strong> (see <a href="saves.md">Saving your game</a>). <strong>▣ SET AS PICTURE</strong> gives the game's card a picture (see <a href="library.md#pictures">Pictures</a>). <strong>AUTOSAVE SESSION</strong> is explained in <a href="saves.md#autosave-session">AUTOSAVE SESSION setting</a>.</td></tr>
<tr><td>LIBRARY</td><td>Opens your games. See <a href="library.md">Your games: the library</a>.</td></tr>
<tr><td>INPUT</td><td>How you play: SPLIT, FULL, CONTROLLER, TOUCHSCREEN or WORDS. Also your sets of controls (profiles), the buzz when you tap a key (haptics), and pasting text. See <a href="input.md#input-modes">Input Modes</a>.</td></tr>
<tr><td>Keyboard button</td><td>The button with a keyboard on it, next to the drive lights. In most modes it pulls the full keyboard down over the strips. Tap it again to go back. If you chose FULL in INPUT, it hides and shows the keys instead. See <a href="input.md#input-modes">Input Modes</a>.</td></tr>
<tr><td>VIEW</td><td>How the picture looks: its size, colours, border and screen effects. See <a href="view.md">The picture and shaders</a>.</td></tr>
<tr><td>HELP</td><td><strong>ABOUT</strong> shows the app's version, a link to this help, the source code, licences and notices. <strong>HINTS</strong> and <strong>RESET HINTS</strong> are explained in <a href="#hints">Hints</a>.</td></tr>
</table>

How the menus work:

- Each item shows its current setting on the right.
- The option you chose is marked **ACTIVE**.
- An item with **>** opens a page. Tap **&lt;** at the top to go back.

<div class="tip">The game pauses while a menu or a full-screen page is open.
It carries on when you close it.</div>

### Drive lights

The drive lights are at the right end of the toolbar. In the picture above
they read **D1 ● ▾ D2 ● ▾ T11**. This is what they mean:

- **D1** and **D2** are the names of the computer's drives. Your computer's
    page says which drives it has.
- The dot after each name is that drive's light.
- The **▾** after each light opens that drive's menu. See [Swapping disks
    quickly](#quick-swap).
- **T11** is the track that the busy drive is on. A disk is divided into
    tracks, and the number changes as the drive moves.

While a drive works, a letter after the track says what it is doing. The
light changes colour too:

<table class="gesture-table">
<tr><th>You see</th><th>It means</th></tr>
<tr><td>Green light and R</td><td>The drive is reading.</td></tr>
<tr><td>Red light and W</td><td>The drive is writing. The game is saving to the disk.</td></tr>
<tr><td>Dim light</td><td>The drive is doing nothing.</td></tr>
</table>

When a drive is write-protected, its name has a silver background. A
write-protected disk can be read but not changed. Its light still shows when
it's reading. To turn write protect on or off, see **WRITE PROTECT** in
[Swapping disks quickly](#quick-swap).

<div class="screenshot"><img alt="The right end of the toolbar. D1, its light and its ▾ sit on a silver background. D2 looks as usual. The track reads T22" src="screenshots/36-write-protect.jpg"/></div>

<p class="caption">Above: <strong>D1</strong> is write-protected, so it has a silver background. <strong>D2</strong> is not.</p>

### Swapping disks quickly {#quick-swap}

Many games come on more than one disk. When a game asks for another disk,
you can change it without opening the library:

1. On the toolbar, tap the **▾** next to the drive's name. The drive's menu
    opens.
2. Tap the disk you want. It goes into the drive.

<div class="screenshot"><img alt="The D1 menu, open over the game Wasteland. Callout 1 is beside WRITE PROTECT, which reads OFF. Callout 2 is beside wastboot.dsk, which is marked IN DRIVE. Callout 3 is beside wastmst2.dsk, in the list of other disks. Callout 4 is beside BROWSE FILES at the bottom" src="screenshots/18-quick-swap-annotated.jpg"/></div>

<p class="caption">Above: The menu for drive <strong>D1</strong>, while playing <strong>Wasteland</strong>.</p>

<ul class="callout-list">
<li><strong>WRITE PROTECT</strong> - tap it to switch it ON or OFF</li>
<li><strong>The disk in the drive</strong> - always at the top, marked IN DRIVE</li>
<li><strong>Other disks</strong> - tap one to put it in the drive</li>
<li><strong>BROWSE FILES</strong> - opens the library to choose any file for this drive</li>
</ul>

You don't need to take the old disk out first. Anything the game saved on the
old disk is kept.

**Which disks the menu lists**

The app looks at the names of the disks in the same folder, and lists the
ones that seem to belong to the same game. It understands names like these:

- Numbered disks and sides: *Ultima V - Disk 1*, *ultima\_v\_disk2*,
    *Side B*, *2 of 4*.
- Disks named for what is on them: *ultima\_v\_castle*,
    *bards\_tale\_iii\_boot*.
- Tags added to the name: *(4am crack)*, *\[!\]*.

If no other disk's name matches, the menu lists every disk in the folder. The
names most like the disk in the drive come first. That's what happened in the
picture: Wasteland's disks are called *wastboot*, *wastmst1*, *wastmst2* and
so on, which isn't a pattern the app knows.

The app only goes by the names, so now and then it guesses wrong. For
example, *zork\_1*, *zork\_2* and *zork\_3* look like three disks of one
game, but they are three different games. If you keep each game in its own
folder, the menu is always right.

**WRITE PROTECT (1)**

Write protect works like covering the notch on a real floppy disk. The game
can still read the disk, but it can't change it.

- Tap **WRITE PROTECT** to switch it **ON** or **OFF**.
- While it's on, the drive's name on the toolbar has a silver background.
- You can set it before the game starts, or when nothing is running.
- It stays on after RESET and POWER OFF.
- A save state remembers it. Loading the save, or tapping **▶ CONTINUE**,
    turns it back on. Saves made before this version of the app don't have
    it.
- It turns off when the disk is taken out or swapped. It also turns off
    when you start a game from the library, because the disk goes in fresh.
- Only disk drives have it.
- Some disks always stay write-protected. For example, some computers run a
    zipped disk from an unzipped copy. The game's saves would never reach
    your zip file, so the disk stays protected. If you try to switch it off,
    the app tells you why. Your computer's page lists these disks.

**Good to know**

- Long disk names scroll so you can read them all.
- A long list of disks scrolls on its own. The rows above and below it
    always stay on screen.
- If the drive is empty, or its disk is no longer in your library folder,
    tapping the drive opens the library instead, ready to fill that drive.
- On some drives, a disk you put in while a game runs is only used at the
    next start or RESET. Your computer's page says which drives.
- A tape deck has its own keys at the top of its menu while a game runs
    with a tape in: PLAY, STOP, REWIND, FORWARD and COUNTER. See [The tape
    deck](commodore-64.md#tape-deck).

### Speed badge

The speed badge is the amber box next to the drive lights, like the **2X**
in the toolbar picture. It only shows when the computer isn't running at
normal speed. It tells you how fast it runs: **2X** is twice as fast, and
**0.5X** is half as fast. At normal speed (1X) there's no badge.

To change the speed, use <span class="kbd">SYS</span> → **SPEED**. See [The
machine's settings](system.md).

### Hints {#hints}

The first time you meet something that isn't obvious, a hint pops up to
explain it. A hint is a bubble with an arrow that points at the part it's
about. The part has a frame round it. Some hints also show a hand doing what
you should do: tap, hold, slide or pinch.

For example, the first time you choose **INPUT → CONTROLLER**, a hint
points at both strips and tells you why they are empty.

How hints work:

- Each hint shows only **once**. Tap it to close it, or carry on with what
    you were doing.
- Only one hint shows at a time. If a screen has more, the next one comes a
    moment after the last one goes.
- A hint only shows for the screen in front. It never shows through a menu,
    a popup, or a screen laid over another one.
- <span class="kbd">HELP</span> → **HINTS** turns hints **ON** or **OFF**.
    They are on when you first install the app.
- <span class="kbd">HELP</span> → **RESET HINTS** shows every hint again, as
    if you were new to the app.

Where you'll see hints:

- **While playing**
    - the strips in each **INPUT** mode, and that a controller also works
        with **TOUCHSCREEN**
    - WORDS: its bar, the word wheel, words on the screen, your own words
        and word lists
    - the keyboard button
    - making the computer's screen bigger or smaller
    - the drive lights: swapping disks, a write-protected disk, a tape
        deck's keys
    - saving, and carrying on where you left off
    - the speed badge
    - dragging the toolbar when some buttons are cut off
    - a joystick, touchpad or DIAL on the strips when nothing is plugged in
        for it
- **The library**
    - making your game cards, FIND, the A-Z strip, a folder that has
        changed, and ☰ LIST
    - a game's page: BOOT, what BOOT starts the game on, a game whose files
        could be for more than one machine, the drive buttons,
        MOVE TO TITLE, a picture, the game's saves, and disks with several
        games on them
    - downloading from an online library
- **The file list** - holding a folder or disk to select it, and what you
    can do with the files you selected
- **Programs on this disk** - moving programs onto the game's card, the
    ✓ / ! / ? buttons, the file picker they open, and SAVE
- **Save states** - SELECT to delete several saves at once, and EXPORT
    FILES
- **The custom input editor**
    - the TOUCHSCREEN and CONTROLLER views
    - dragging controls onto the strips, changing them and renaming them
    - ⇧ SHIFT and CTRL keys
    - ARRANGE
    - setting controller buttons
    - the ⚙ on the D-pad and sticks, and a fire button's ⚙ (TURBO)
    - SAVE
- **ROM Setup** - SELECT FOLDER, what a red ROM means, RESCAN, and
    **HELP ›**, which opens [ROM files](system.md#roms) in this help
- **Popups** - which disk to start, ORIGINAL NAME, programs not yet listed,
    and a pasted line that's too long
