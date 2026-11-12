## Save States {#save-states}

A save state freezes the whole machine at any moment, so you can come back to
exactly that point later - even in games that have no save feature of their
own.

### Saving

Tap <span class="kbd">SAVES</span> → **★ SAVE**. A message confirms "★ State
saved!". Each save state keeps:

- A picture of the screen
- A copy of every disk in D1, D2 and HD, exactly as it was
- The Apple model, input mode and custom profile
- The Apple's screen size, video mode, shader, speed and sound settings

<div class="warn">You need a game running from a disk to save. With no disk at
all you'll see "No disk loaded". You can keep up to <strong>128</strong> save
states; delete old ones to make room.</div>

<div class="tip">Hard-disk games like <em>Nox Archaist</em> save the whole hard
disk with each save state, so these saves use more storage (up to 32 MB each).
Delete saves you no longer need.</div>

<div class="tip">Save as often as you like. Each save is a new entry, and saves
of the same game share their disk copies, so they don't take extra space for
disks that haven't changed.</div>

### Loading

Tap <span class="kbd">SAVES</span> → **▶ LOAD** to see your **SAVE STATES**.
The one you played most recently is at the top.

<div class="screenshot"><img alt="Save States list with FIND and CLOSE at the top: AUTOSAVE SESSION in amber first, Saved 38m ago, the A2-FS1 compilation (Apple Panic, Sabotage, Raster Blaster); then a save of the Autobahn compilation from 3 days ago and a save of Drol from 23 Oct 2026; RESUME, EXPORT DISKS, DELETE and SELECT along the bottom" src="screenshots/08-save-states.jpg"/></div>

<p class="caption">Above: The save states list. At the top, the <strong>AUTOSAVE SESSION</strong> of a compilation disk (<strong>Apple Panic</strong>, <strong>Sabotage</strong>, <strong>Raster Blaster</strong>); under it, saves of the driving compilation and <strong>Drol</strong>, each with its picture, when it was saved, the game, and the disk in D1.</p>

- Each save shows its picture, when it was made ("Saved 5m ago", "Saved 2d
    ago", or a date after a week), the game that was running, and the full
    file names of the disks in **D1:**, **D2:** and **HD:**. Long names scroll
- The game is the one you started with BOOT, even if you swapped another
    game's disk into a drive later
- Tap a save to select it (green). Tap again to deselect
- The entry marked **AUTOSAVE SESSION** (amber), if there is one, comes
    first: the game as it was when you last left the app (see [Picking up
    where you left off](#resume)). It doesn't count towards the 128
- **★ LOAD SAVE** on a game's [title page](library.md#title-page) opens the
    same list showing only that game's saves
- **FIND** at the top narrows the list to the saves whose game or disk names
    contain what you type. The top shows how many match, e.g. **3 OF 128**;
    **CLEAR** shows them all again

<table class="gesture-table">
<tr><th>Button</th><th>What it does</th></tr>
<tr><td>RESUME</td><td>Carry on from the selected save, with its disks put back in the drives</td></tr>
<tr><td>EXPORT DISKS</td><td>Copy the save's disks back into your disk folder (see below)</td></tr>
<tr><td>DELETE</td><td>Delete the selected save (asks first)</td></tr>
<tr><td>SELECT</td><td>Tick several saves to delete them together (see below)</td></tr>
</table>

### Deleting several saves at once {#deleting-saves}

Tap **SELECT**. Each save gets a tick box, the top shows how many are ticked,
and the buttons along the bottom change:

<table class="gesture-table">
<tr><th>Button</th><th>What it does</th></tr>
<tr><td>PICK…</td><td>Ticks saves by a rule (below), in place of what was ticked</td></tr>
<tr><td>ALL / NONE</td><td>Ticks every save shown, or none</td></tr>
<tr><td>DELETE (n)</td><td>Deletes the ticked saves, after asking. The question lists how many of each game</td></tr>
<tr><td>DONE</td><td>Back to the normal list, nothing deleted</td></tr>
</table>

Tap a save to tick or untick it. The rules in **PICK…**:

- **SAVED MORE THAN 30 DAYS AGO**, **90 DAYS AGO** or **1 YEAR AGO**. Saves
    from before Pocket6502 recorded when they were made go by when they were
    last played, the date the list shows
- **EACH GAME: ALL BUT THE NEWEST 1** or **THE NEWEST 3**: keeps each game's
    newest saves and ticks the rest

Rules only tick, so you can check and change the ticks before you delete. They
never tick the **AUTOSAVE SESSION**, and neither does **ALL**; tick it
yourself to delete it.

<div class="tip">Everything in SELECT works on the saves shown. To delete one
game's saves, <strong>FIND</strong> the game first, then <strong>ALL</strong>
and <strong>DELETE</strong>. Saves hidden by FIND are never deleted.</div>

### When your disk has changed since the save

A save state keeps its own copy of each disk, as it was when you saved, and
resuming puts that copy back. So if a game saved to the disk after you made
the save state (for example, you saved in the game later), resuming takes your
disk back to the older copy and the later game saves are lost. Pocket6502 asks
first:

- **ROLL BACK DISK?** - the disk has changed since the save. **PROCEED**
    replaces it with the copy from the save state, and the newer changes are
    lost
- **DISK FILE NOT FOUND** - the disk was moved, renamed or deleted from your
    folder. You can still play from the save state's own copy, but anything
    the game saves goes only into that copy

<div class="tip">Want to keep the newer disk too? Make a new save state before
you resume the old one. The new save keeps its own copy of the newer disk, so you
can go back to it later.</div>

### EXPORT DISKS

Writes the disks stored in a save state back into your disk folder, with their
original names and folders. Use it to get back a disk from a save, or to
recover a disk you deleted. If a file is already there, Pocket6502 asks before
replacing it.

The button is greyed out for older saves made before this feature existed.

### Picking up where you left off {#resume}

When you leave Pocket6502 (home button, switching apps, screen off) with a
game running, it quietly keeps the game as your **AUTOSAVE SESSION**. If the
app was still running in the background when you come back, the game just
carries on. If Android closed the app while you were away, or you swiped it
away, the next time you open Pocket6502 a **▶ CONTINUE** panel waits at the
bottom of the start screen. [SYS → POWER OFF](system.md#power-off) keeps the
session the same way.

<div class="screenshot"><img alt="The start screen with the CONTINUE panel along the bottom of the screen: a picture of the Autobahn compilation's boot menu, ▶ CONTINUE, its games (Autobahn, Burnout, Formula 1 Racer, Intlgranprix) scrolling as the name, APPLE IIE ENHANCED · 2 NOV 4:02 PM, D1: the disk's file name, and ✕ at the top right" src="screenshots/19-continue.jpg"/></div>

<p class="caption">Above: <strong>CONTINUE</strong> after the app was closed with a compilation disk running. A long name scrolls. The toolbar and keyboard still work around it.</p>

- It shows the screen when you left, the game, the Apple model, the date and
    time, and the disks in each drive. Long names scroll
- **Tap the panel** to carry on exactly where you were: disks, machine and
    settings
- Nothing waits for it. The toolbar works as usual, and starting a game any
    other way hides the panel. **✕** hides it too
- Hidden or not, the session stays in <span class="kbd">SAVES</span> → **▶
    LOAD**, at the top, marked **AUTOSAVE SESSION**. Resume or delete it there
- It's one slot: each time you leave, it's replaced. It isn't one of the 128
    save states
- Eject every disk before leaving and there's nothing to continue
- The Back button on the main screen leaves the emulator the same way as the
    home button, so the current game is saved

<div class="tip">The AUTOSAVE SESSION works like a save state, so if your disk
changed since (for example, you edited it on a computer), you'll see the same
<strong>ROLL BACK DISK?</strong> question. And it's only one slot: for a point
you want to keep, use <strong>★ SAVE</strong>.</div>

### AUTOSAVE SESSION setting {#autosave-session}

Tap <span class="kbd">SAVES</span> → **AUTOSAVE SESSION** to choose what
happens. The menu shows the current choice next to it; the page marks it
**ACTIVE**. A change counts straight away.

<div class="screenshot"><img alt="The AUTOSAVE SESSION page of the GAME menu: &lt; GAME, then OFFER ON START marked ACTIVE, AUTO RESUME, SAVE ONLY and OFF" src="screenshots/30-autosave-session.jpg"/></div>

<table class="gesture-table">
<tr><th>Choice</th><th>What it does</th></tr>
<tr><td>OFFER ON START</td><td>The default. Saves the session when you leave, and shows <strong>▶ CONTINUE</strong> on the start screen</td></tr>
<tr><td>AUTO RESUME</td><td>Saves the session, and goes straight back into the game when the app opens, with a short <em>Resuming …</em> message</td></tr>
<tr><td>SAVE ONLY</td><td>Saves the session, but offers nothing on start. It's in ▶ LOAD as AUTOSAVE SESSION when you want it</td></tr>
<tr><td>OFF</td><td>Doesn't save the session at all, and offers nothing on start</td></tr>
</table>

- With **OFF**, a session saved earlier isn't deleted. It stays in ▶ LOAD as
    AUTOSAVE SESSION until you resume or delete it, and it isn't offered on
    start
- **AUTO RESUME** still asks **ROLL BACK DISK?** first if a disk changed
    since you left
- The setting is about the session only. Your ★ SAVE save states are never
    affected
