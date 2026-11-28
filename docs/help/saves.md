A save state is a snapshot of the whole machine at one moment. Later you can go
back to exactly that moment. This works in every game, even in games that
can't save on their own.

## Saving

1. Tap <span class="kbd">SAVES</span> on the toolbar.
2. Tap **★ SAVE**.

The message "★ State saved!" tells you it worked.

Each save state keeps:

- A picture of the screen.
- A copy of what is in every drive, exactly as it was.
- The machine's model, the input mode and the custom profile.
- The screen size, the video mode, the shader, the speed and the sound
    settings.

<div class="warn">You can only save while a game is running from a drive. With
no disk at all, you see "No disk loaded". You can keep up to
<strong>128</strong> save states. To make room, delete old ones.</div>

Good to know:

- Save as often as you like. Each save is a new entry in the list.
- Saves of the same game share their copies of a disk. A disk that hasn't
    changed between saves doesn't take extra space.
- A game on a big disk, such as a hard disk, saves the whole disk with each
    save state. These saves use more storage, so delete the ones you no longer
    need.

## Loading

1. Tap <span class="kbd">SAVES</span> on the toolbar.
2. Tap **▶ LOAD**. The **SAVE STATES** list opens.

The list shows the saves of every machine together. The one you played most
recently is at the top.

<div class="screenshot"><img alt="The SAVE STATES list. Callout 1 is just left of the FIND button at the top right. Callout 2 is beside the first entry, an AUTOSAVE SESSION of the Atari game Space Invaders, saved 29 minutes ago, with nothing in the drives. Callout 3 is beside the second entry, a save of Bruce X, saved 1 hour ago, with the cartridge BruceX.car. A third entry, another save of Bruce X, is below. Each entry has a picture of the game on its left. RESUME, EXPORT FILES, DELETE and SELECT are along the bottom" src="screenshots/08-save-states-annotated.jpg"/></div>

<p class="caption">Above: The SAVE STATES list, with an autosave of <strong>Space Invaders</strong> and two saves of <strong>Bruce X</strong>.</p>

<ul class="callout-list">
<li><strong>FIND</strong> - shows only the saves whose game or disk names contain what you type</li>
<li><strong>The AUTOSAVE SESSION</strong> - the game as it was when you last left the app. It is marked in amber and always comes first</li>
<li><strong>A save state</strong> - when it was saved, the game, and what was in each drive</li>
</ul>

Each save in the list shows:

- On the left, a picture of the screen.
- When it was saved, for example "Saved 5m ago" or "Saved 2d ago". After a
    week, it shows the date.
- The game that was running. This is the game you started with BOOT, even if
    you later put another game's disk in a drive.
- Each drive's name, followed by the full name of the file in it. A long name
    scrolls.

To choose a save, tap it. It turns green. Tap it again to unchoose it. Then
use the buttons along the bottom:

<table class="gesture-table">
<tr><th>Button</th><th>What it does</th></tr>
<tr><td>RESUME</td><td>Carries on from the chosen save. Its disks are put back in the drives</td></tr>
<tr><td>EXPORT FILES</td><td>Copies the save's files back into your library folder. See <a href="#export-files">EXPORT FILES</a></td></tr>
<tr><td>DELETE</td><td>Deletes the chosen save. It asks first</td></tr>
<tr><td>SELECT</td><td>Lets you tick several saves and delete them together. A long-press on a save does the same, and ticks it. See <a href="#deleting-saves">Deleting several saves at once</a></td></tr>
</table>

Good to know:

- The **AUTOSAVE SESSION** (2) is there only if the app kept one. It doesn't
    count towards the 128 save states. See [Picking up where you left
    off](#resume).
- After you type in **FIND** (1), the top of the list shows how many saves
    match, for example **3 OF 128**. Tap **CLEAR** to see them all again.
- **★ LOAD SAVE** on a game's [title page](library.md#title-page) opens the
    same list, showing only that game's saves.

## Deleting several saves at once {#deleting-saves}

1. In the SAVE STATES list, tap **SELECT**. Each save gets a tick box, and the
    buttons along the bottom change. Or long-press a save: selecting starts
    with that save ticked, as [in the library](library.md#deleting-cards).
2. Tap the saves you want to delete, to tick them. Tap a ticked save to
    untick it. The top of the list shows how many are ticked.
3. Tap **DELETE (n)**, where n is the number ticked. It asks first, and tells
    you how many saves of each game will go.

The buttons while you select:

<table class="gesture-table">
<tr><th>Button</th><th>What it does</th></tr>
<tr><td>PICK…</td><td>Ticks saves by a rule. See the rules below. What was ticked before is unticked</td></tr>
<tr><td>ALL / NONE</td><td>Ticks every save in the list, or none</td></tr>
<tr><td>DELETE (n)</td><td>Deletes the ticked saves, after asking</td></tr>
<tr><td>DONE</td><td>Goes back to the normal list without deleting anything</td></tr>
</table>

The rules in **PICK…**:

- **SAVED MORE THAN 30 DAYS AGO**, **90 DAYS AGO** or **1 YEAR AGO** - ticks
    the saves older than that. Some old saves were made before Pocket6502
    recorded when a save was made. For those, it goes by when they were last
    played. That is the date the list shows.
- **EACH GAME: ALL BUT THE NEWEST 1** or **THE NEWEST 3** - keeps each game's
    newest save, or newest three, and ticks the rest.

A rule only ticks saves. Nothing is deleted until you tap DELETE, so you can
check the ticks first and change them.

Neither the rules nor **ALL** ever tick the **AUTOSAVE SESSION**. To delete
it, tick it yourself.

<div class="tip">SELECT only works on the saves you can see in the list. To
delete all of one game's saves: use <strong>FIND</strong> to show only that
game, then tap <strong>ALL</strong>, then <strong>DELETE</strong>. Saves that
FIND hides are never deleted.</div>

## When your files have changed since the save

A save state keeps its own copy of each disk, as it was when you saved. When
you resume the save, that copy goes back into your files.

This matters if the game wrote to the disk after you made the save state. For
example, you saved your progress inside the game later on. Resuming the older
save state puts the older disk back, and that later progress is lost.

So Pocket6502 asks first, with one of these questions:

- **ROLL BACK FILE?** - the file has changed since the save. Tap **PROCEED**
    to replace it with the copy from the save state. The newer changes are
    lost.
- **FILE NOT FOUND** - the file was moved, renamed or deleted from your
    folder. You can still play from the save state's own copy. Anything the
    game saves then goes only into that copy.

<div class="tip">Want to keep the newer disk too? Make a new save state before
you resume the old one. The new save keeps its own copy of the newer disk, so
you can go back to it later.</div>

## EXPORT FILES {#export-files}

**EXPORT FILES** copies the files stored in a save state back into your
library folder. They keep their original names and folders.

Use it to get a disk back from a save, or to recover a file you deleted. If a
file with the same name is already there, Pocket6502 asks before it replaces
it.

The button is greyed out for old saves made before this feature existed.

## Picking up where you left off {#resume}

When you leave Pocket6502 with a game running, the app keeps the game as your
**AUTOSAVE SESSION**. Leaving means pressing the home button, switching to
another app, or turning the screen off. The Back button on the main screen
leaves the app the same way.

What happens when you come back:

- **The app was still running in the background** - the game carries on.
- **Android closed the app, or you swiped it away** - the start screen shows
    a **▶ CONTINUE** panel at the bottom. This is with the
    [AUTOSAVE SESSION setting](#autosave-session) at **OFFER ON START**, as it
    starts.
- **Android closed only the machine** - this can happen on the C64, the
    Atari and the Amiga, which each run in a process of their own. A message
    says the machine stopped, and the **▶ CONTINUE** panel shows.

[SYS → POWER OFF](system.md#power-off) also keeps the game as your AUTOSAVE
SESSION, the same way.

<div class="screenshot"><img alt="The start screen with the CONTINUE panel along the bottom. Callout 1 is just left of the panel, beside its picture of a compilation disk's boot menu. Callout 2 is to the right of ▶ CONTINUE. Callout 3 is at the right end of the panel, beside three lines: the games on the disk (Burnout, Formula 1 Racer, Intlgranprix) scrolling as the name; APPLE IIE ORIGINAL · 22 NOV 10:26 AM; and D1: followed by the disk's file name. Callout 4 is above the panel's top right corner, over the ✕" src="screenshots/19-continue-annotated.jpg"/></div>

<p class="caption">Above: The CONTINUE panel after the app was closed with a compilation disk running. The toolbar and the keyboard still work around it.</p>

<ul class="callout-list">
<li><strong>The picture</strong> - the screen as it was when you left</li>
<li><strong>▶ CONTINUE</strong> - tap anywhere on the panel to carry on exactly where you were, with the same disks, machine and settings</li>
<li><strong>The details</strong> - the game, then the machine's model with the date and time, then the disk in each drive. Long names scroll</li>
<li><strong>✕</strong> - hides the panel</li>
</ul>

You don't have to use the panel. The toolbar works as usual. If you start a
game any other way, the panel goes away.

Good to know:

- The AUTOSAVE SESSION stays in <span class="kbd">SAVES</span> → **▶ LOAD**,
    even after the panel is hidden. It is at the top of the list. You can
    resume it or delete it there.
- There is only one AUTOSAVE SESSION. Each time you leave, it is replaced. It
    isn't one of the 128 save states. For a moment you want to keep, use
    **★ SAVE**.
- If you eject every disk before you leave, there is nothing to continue.
- The AUTOSAVE SESSION works like a save state. If your disk changed since,
    for example because you edited it on a computer, you see the same
    **ROLL BACK FILE?** question.

## AUTOSAVE SESSION setting {#autosave-session}

This setting chooses what happens to your game when you leave the app.

1. Tap <span class="kbd">SAVES</span> on the toolbar. Next to
    **AUTOSAVE SESSION**, the menu shows your current choice.
2. Tap **AUTOSAVE SESSION**. A page with the four choices opens. Your current
    choice is marked **ACTIVE**.
3. Tap a choice. It counts straight away.

<div class="screenshot"><img alt="The AUTOSAVE SESSION page of the SAVES menu, open over the title screen of Bard's Tale III. It lists &lt; SAVES, then OFFER ON START marked ACTIVE, AUTO RESUME, SAVE ONLY and OFF" src="screenshots/30-autosave-session.jpg"/></div>

<p class="caption">Above: The AUTOSAVE SESSION page, with OFFER ON START chosen.</p>

<table class="gesture-table">
<tr><th>Choice</th><th>What it does</th></tr>
<tr><td>OFFER ON START</td><td>Keeps the game when you leave, and shows <strong>▶ CONTINUE</strong> on the start screen. This is how it starts</td></tr>
<tr><td>AUTO RESUME</td><td>Keeps the game when you leave. When the app opens, it goes straight back into the game, with a short <em>Resuming …</em> message</td></tr>
<tr><td>SAVE ONLY</td><td>Keeps the game when you leave, but shows nothing on the start screen. You find it in ▶ LOAD, as AUTOSAVE SESSION</td></tr>
<tr><td>OFF</td><td>Doesn't keep the game, and shows nothing on the start screen</td></tr>
</table>

Good to know:

- Choosing **OFF** doesn't delete an AUTOSAVE SESSION kept earlier. It stays
    in ▶ LOAD until you resume it or delete it. It isn't offered on the start
    screen.
- With **AUTO RESUME**, if a file changed since you left, the app still asks
    **ROLL BACK FILE?** first.
- This setting is only about the AUTOSAVE SESSION. It never changes your
    ★ SAVE save states.
