Pocket6502 emulates these Apple II models:

- **Apple II**
- **Apple II Plus**
- **Apple IIe Original**
- **Apple IIe Enhanced** - the model you get until you choose another.
- **Apple IIgs** - only in builds that include it. See [Apple IIgs
    games](#iigs-games).

To choose a model, tap <span class="kbd">SYS</span> → **MODEL**.

Some games only run on some models. If a game is in the app's built-in list,
**▶ BOOT** starts it on a model it runs on. That's its **AUTO** model:

- **Prince of Persia** needs a 128K Apple IIe. It starts on the IIe Enhanced,
    even if SYS → MODEL is the II Plus.
- A few early games, such as **Choplifter**, start on the II Plus or the IIe
    Original. Some of their versions don't run on the IIe Enhanced.

Games that run on every model start on the one you last chose in SYS →
MODEL. That can be the IIgs too: it's one of the Apple II's models. To start
one game on another model, such as an Apple II game on the IIgs, see [What a
game starts on](library.md#game-model).

## ROMs {#roms}

These are the ROM files that [ROM Setup](system.md#roms) looks for on the
Apple II. Sizes are in bytes.

<div class="tip">Pocket6502 is built on
<a href="https://github.com/audetto/AppleWin">audetto's AppleWin port</a>. This
is not the Windows AppleWin. Pocket6502 needs the same ROM files as audetto's
port, with the same contents. Your files can have any names: Pocket6502
recognizes each ROM by its size and SHA-256.<br/>
audetto's port also has ROMs for other machines and cards. Pocket6502 doesn't
use them.<br/>
The Apple IIgs runs on <a href="https://kegs.sourceforge.net/">KEGS</a>
instead. Its ROMs are the last two in the table.</div>

<table class="gesture-table rom-table">
<tr><th>File</th><th>Size</th><th>Needed for</th><th>SHA-256</th></tr>
<tr><td>Apple2.rom</td><td>12,288</td><td>Apple II</td><td class="hash">f34e573b9de203203ac4a8c6cab7ab0f974facf13c40bf6e362fbb92197199f9</td></tr>
<tr><td>Apple2_Plus.rom</td><td>12,288</td><td>Apple II Plus</td><td class="hash">fc3e9d41e9428534a883df5aa10eb55b73ea53d2fcbb3ee4f39bed1b07a82905</td></tr>
<tr><td>Apple2e.rom</td><td>16,384</td><td>Apple IIe Original</td><td class="hash">1fb812584c6633fa16b77b20915986ed1178d1e6fc07a647f7ee8d4e6ab9d40b</td></tr>
<tr><td>Apple2e_Enhanced.rom</td><td>16,384</td><td>Apple IIe Enhanced</td><td class="hash">aab38a03ca8deabbb2f868733148c2efd6f655a59cd9c5d058ef3e0b7aa86a1a</td></tr>
<tr><td>Apple2_Video.rom</td><td>2,048</td><td>Apple II, II Plus (characters)</td><td class="hash">08f5d22230481019844492dde0a29a018cb193712a9e4a43770a3870608f28de</td></tr>
<tr><td>Apple2e_Enhanced_Video.rom</td><td>4,096</td><td>Apple IIe Original, Enhanced (characters)</td><td class="hash">52c3b87900ac939f6525402cab1ccfd8f8259290fc6df54da48fb4c98ae3ed0f</td></tr>
<tr><td>DISK2.rom</td><td>256</td><td>Disk drives (all models)</td><td class="hash">de1e3e035878bab43d0af8fe38f5839c527e9548647036598ee6fe7ec74d2a7d</td></tr>
<tr><td>DISK2-13sector.rom</td><td>256</td><td>Disk drives (all models)</td><td class="hash">2d2599521fc5763d4e8c308c2ee7c5c4d5c93785b8fb9a4f7d0381dfd5eb60b6</td></tr>
<tr><td>HDC-SmartPort.bin</td><td>256</td><td>Hard disks</td><td class="hash">f7d8f6da8f2a7a09c51b7f3d55e624a6b0272055d8b74b0eab552b174579b9c7</td></tr>
<tr><td>AppleIIgs_ROM03.rom</td><td>262,144</td><td>Apple IIgs (ROM 03), in builds with it</td><td class="hash">01398a51b3aa16c40bb3d5df43494316cc12eebb87871712cecc396e1beb2df8</td></tr>
<tr><td>AppleIIgs_ROM01.rom</td><td>131,072</td><td>Apple IIgs (ROM 01), in builds with it</td><td class="hash">34cd454c6201bfd26839d6ace2ff6b1231e09d6279e49b4890311756dc3825fb</td></tr>
</table>

The IIgs needs only one of its two ROMs:

- **ROM 03** is the newer one. The IIgs uses it when you have it.
- **ROM 01** is the older one. A few old IIgs games only run on it. See
    [Apple IIgs games](#iigs-games).

## Files it takes {#files}

- Floppy disks: <span class="kbd">.dsk</span> <span class="kbd">.do</span>
    <span class="kbd">.po</span> <span class="kbd">.nib</span>
    <span class="kbd">.woz</span> <span class="kbd">.2mg</span>
    <span class="kbd">.2img</span>
- Hard disks: <span class="kbd">.hdv</span>
- Compressed disks: <span class="kbd">.zip</span> <span class="kbd">.gz</span>

## Drives {#drives}

The Apple II has three drives. The first two have a light on the toolbar.

<table class="gesture-table">
<tr><th>Drive</th><th>What goes in it</th><th>On the toolbar</th></tr>
<tr><td>D1</td><td>A floppy disk. BOOT starts a floppy game from this drive</td><td>A light and WRITE PROTECT</td></tr>
<tr><td>D2</td><td>A floppy disk. Use it for a game's second disk</td><td>A light and WRITE PROTECT</td></tr>
<tr><td>HD</td><td>A hard disk. If you put one in while a game runs, the Apple only sees it after the next start or RESET</td><td>No light</td></tr>
</table>

## Disks that stay write-protected {#always-protected}

On the IIgs, two kinds of disk are always write-protected:

- **A zipped disk** (*.zip* or *.gz*). The IIgs runs it from an unzipped copy.
    Anything the game saved would go to the copy, never to your file.
- **A *.nib* disk.** The IIgs can only read these.

If you try to switch write protection off, the app tells you which of the two
it is.

To save games on one of these disks:

- For a zipped disk, unzip it first.
- For a *.nib* disk, play it on a II, II Plus or IIe. Or use a *.dsk* or
    *.woz* copy of the game.

## Programs on a disk {#programs}

[PROGRAMS](library.md#programs-on-disk) lists the files on a 5.25"
disk. It reads these disk files:

- *.dsk*, *.do*, *.po*, *.2mg*, *.nib* and *.woz*
- *.zip* and *.gz* holding one of the above

The disk must have DOS 3.3 or ProDOS on it. PROGRAMS can't read a hard
disk.

[START A PROGRAM](library.md#start-a-program) starts one file straight from
the list. You can use it when all of these are true:

- The file is on a **DOS 3.3** disk.
- The file is an Applesoft BASIC program, an Integer BASIC program, a binary
    program, or a text (EXEC) file.
- The Apple is a **II Plus** or a **IIe**. You choose it in
    <span class="kbd">SYS</span> → **MODEL**. The original Apple II can't use
    START A PROGRAM.
- It's not a hard disk, and not an Apple IIgs game.

Good to know:

- ProDOS disks show their files in PROGRAMS. You can't start them
    from there.
- Some disks have their own menu instead of DOS, for example *Beautiful Boot*.
    Their binary programs start without DOS. Their BASIC programs need DOS, so
    they usually end up at the disk's menu.
- A program started this way skips the Apple's start-up. So you don't hear
    the beep before the game.

<div class="warn"><strong>Integer BASIC</strong> programs are marked
<em>won't start directly</em>. They need Integer BASIC loaded first. The II
Plus and IIe don't have it built in. Use BOOT instead. BOOT only works if the
disk's own menu loads Integer BASIC.</div>

## Apple IIgs games {#iigs-games}

An Apple IIgs game has an **IIgs** badge on its card. You can see these
badges in the picture under [The IIgs System disk](#iigs-system-disk).

You don't need to change the model yourself:

- **▶ BOOT** on a IIgs game switches to the IIgs.
- **▶ BOOT** on an Apple II game switches to the model it starts on.

The game's page says what BOOT starts it on, under the buttons (1). Tap it:
the **ROM** row of the window that opens shows which IIgs ROM BOOT starts the
game on.

<div class="screenshot"><img alt="The page of the Apple IIgs game Alien Mind. Callout 1 is just right of the box under the buttons, which reads ROM AUTO · IIgs ROM 01 with a › at its right end. Below the box are the game's four disks: Disk 1 with a lit ★ BOOT, then Disk 2, Disk 3 and Save" src="screenshots/42-iigs-title-page-annotated.jpg"/></div>

<p class="caption">Above: The page of <strong>Alien Mind</strong>, an Apple IIgs game.</p>

<ul class="callout-list">
<li><strong>What BOOT starts it on</strong> - tap it to choose another ROM</li>
</ul>

**ROM** has three settings:

- **AUTO** - the app chooses. It uses ROM 03 if it's in your ROM folder.
    Otherwise it uses ROM 01. This is the setting every game starts with.
- **03** - the game always starts on ROM 03.
- **01** - the game always starts on ROM 01. Some old IIgs games only start
    on this ROM. Choose it once, and BOOT always uses it for that game.

How to change it is in [What a game starts on](library.md#game-model).

Good to know:

- You only need the ROM that the game uses.
- If the ROM you chose isn't in your ROM folder, the page tells you. BOOT then
    opens SYS → ROMS so you can add it.
- RESET and save states keep the ROM the IIgs is running on.

## The IIgs System disk (GS/OS) {#iigs-system-disk}

Most IIgs games start by themselves. Some games on a 3.5" disk or a hard disk
need GS/OS to start them. GS/OS is the IIgs's operating system, and it comes
on a System disk, such as *System 6.0.1*.

You choose your System disk once. To choose it:

1. Start the IIgs.
2. Tap <span class="kbd">LIBRARY</span> on the toolbar. The drives panel, on the
    left, has a **GS/OS** row (1) under D1, D2 and HD. While it's empty, it says *tap to choose*.
3. Tap the **GS/OS** row.
4. Tap your System disk in the list.

<div class="screenshot"><img alt="The disk browser while the IIgs runs. On the left, the drives panel: D1 holds Arkanoid.2mg, D2 and HD are empty, and a fourth row, GS/OS, holds GSOS-System601 with an eject button. Callout 1 is just below the GS/OS row. On the right are the cards of the IIgs folder. Callout 2 is beside the IIgs badge on the 1942 card. Callout 3 is beside the IN D1 label on the Arkanoid card" src="screenshots/41-iigs-system-disk-annotated.jpg"/></div>

<p class="caption">Above: The disk browser while the IIgs runs. The IIgs games here are in a subfolder of the library folder.</p>

<ul class="callout-list">
<li><strong>The GS/OS row</strong> - holds your System disk</li>
<li><strong>The IIgs badge</strong> - this card is an Apple IIgs game</li>
<li><strong>IN D1</strong> - Arkanoid starts by itself, so it stayed in D1 and the System disk wasn't used</li>
</ul>

On the GS/OS row:

- Tap the row again to choose another System disk.
- Tap its **⏏** button to forget the System disk.
- If the disk is no longer in your folder, the row says *(missing)*.

### What BOOT does with it

When a game needs GS/OS, BOOT puts the System disk in D1 and the game in D2. A
message says *Started with the System disk in D1. Your game is in D2.*

D2 must be empty for this. If it isn't, take its disk out and press RESET.

Games that start by themselves start as they are, without the System disk.

### When you haven't chosen a System disk

A game that needs GS/OS opens the **IIgs SYSTEM DISK** window. It has two
buttons:

- **CHOOSE DISK** - choose your System disk. The game then starts again with
    it.
- **START WITHOUT** - start the game without GS/OS.

A disk that doesn't start GS/OS can't be your System disk. The app tells you
if you choose one.

## Asimov Library {#asimov-library}

Asimov is an online archive of Apple II disks. You can download its disks
straight into your library folder.

1. Tap **Online Libraries**, then **APPLE II**.
2. Open folders to find the game. To search the folder you're in, use
    [FIND](library.md#find).
3. Tap **⬇** on a disk to download it.
4. Tap **✕** to go back to your own disks.

The disk is saved into the folder you were viewing. It shows up on the cards
straight away, with its proper title. If a file with the same name is already
there, the app asks **REPLACE DISK FILE?** instead of saving a second copy.

When you tap ⬇, it changes to **…**. The right end of the row then says what's
happening:

<table class="gesture-table">
<tr><th>You see</th><th>What it means</th></tr>
<tr><td>STARTING</td><td>The app is checking whether the disk is already in your folder</td></tr>
<tr><td>QUEUED</td><td>Up to 3 disks download at once. This one is waiting for its turn</td></tr>
<tr><td>CONNECTING</td><td>The app is asking Asimov for the disk</td></tr>
<tr><td>42% (or 84 KB)</td><td>The disk is downloading, and a bar fills the row. You see KB instead of % when Asimov doesn't say how big the disk is</td></tr>
<tr><td>WAITING…</td><td>Nothing has arrived for 5 seconds. The connection is slow. The download carries on by itself, or stops after 30 seconds</td></tr>
<tr><td>SAVING</td><td>The disk is being saved in your folder</td></tr>
<tr><td>UNPACKING</td><td>The download is a zip. The disks inside it are being saved in your folder (see <a href="#asimov-zips">Zip files</a>)</td></tr>
<tr><td>✓</td><td>Done. The disk is on the cards</td></tr>
<tr><td>✕ FAILED</td><td>The line under the name says why, for example <em>No connection to Asimov</em>. Tap ✕ to try again</td></tr>
</table>

If you close the Asimov Library, any unfinished downloads stop. Only the disks
that finished are saved in your folder. When you open it again, every row
shows ⬇ again. Your downloads are on the cards.

### Zip files {#asimov-zips}

When you download a <span class="kbd">.zip</span> from Asimov, the app unpacks
it. You get the disks that were inside it, not the zip.

While it works, the row says **UNPACKING**. When it's done:

- The row lists each disk it saved, under *Unpacked into your folder*.
- The right end of the row says how many disks, for example **2 DISKS**.

Good to know:

- All the disks from one zip share one card.
- The zip's notes and pictures aren't kept.
- FIND finds a zip by the names of the disks that were in it.
- A zip with no disk in it is saved as it is.

Why the app unpacks zips: the emulator can only use the first disk in a zip.
It also can't save to a zip that holds more than one file. So a 2-disk game
like *A Question of Scruples*, left zipped, would be stuck on disk A and
write-protected. Unpacked, each disk can go in its own drive, and the game can
save to it.

If some of the disks are already in your folder, the app asks **REPLACE DISK
FILES?** once for the whole zip:

- **REPLACE** - the downloaded disks replace yours.
- **SKIP** - your disks are kept. Only the new ones are saved.
- **CANCEL** - nothing is saved.

<div class="warn">You need a library folder first. Without one, the button
reads <strong>Online Libraries · Set Folder</strong>, and tapping it asks you
to choose a folder.</div>

## The keyboard {#keyboard}

The on-screen keyboard matches the model you're running:

- The **II** and **II Plus** have the Apple II keyboard.
- The **IIe Original** and **IIe Enhanced** have the IIe keyboard.
- The **IIgs** has the IIe's keys, with **OPTION** where the IIe has **SA**.

<div class="screenshot"><img alt="The Full keyboard over the game Battle Chess on the Apple IIgs. The keys run from ESC to RESET along the top. Callout 1 is on the left end of the space bar, next to OA. Callout 2 is on the right end of the space bar, next to OPTION. Callout 3 is below CAP, which is lit, at the bottom left" src="screenshots/43-iigs-keyboard-annotated.jpg"/></div>

<p class="caption">Above: The Full keyboard on the IIgs, over <strong>Battle Chess</strong>.</p>

<ul class="callout-list">
<li><strong>OA</strong> - the Apple key, left of the space bar</li>
<li><strong>OPTION</strong> - the Option key, right of the space bar</li>
<li><strong>CAP</strong> - CAPS. It's lit, so letters type as capitals</li>
</ul>

<table class="gesture-table">
<tr><th>Key</th><th>What to know</th></tr>
<tr><td>CAPS</td><td>IIe and IIgs only. It starts <strong>on</strong>, so letters type as capitals. Turn it off to type lowercase. The key is lit while it's on</td></tr>
<tr><td>SHIFT, CTRL</td><td>You use these with another key. For example, SHIFT+1 types <span class="kbd">!</span>. There are three ways to use them: tap one, then tap the next key; hold it while you tap other keys; or hold it on its own until a bar shows, to lock it. See <a href="input.md#modifiers">CTRL, ⇧ and the other keys you hold</a></td></tr>
<tr><td>Holding a key</td><td>On the IIe, a key repeats while you hold it. On the II and II Plus, hold <strong>REPT</strong> as well. Or tap REPT, then hold the key. REPT doesn't lock</td></tr>
<tr><td>OA, SA</td><td>IIe only. The Open Apple and Solid Apple keys. They are also the joystick's two buttons</td></tr>
<tr><td>OA, OPTION</td><td>IIgs only. The Apple and Option keys. They are also the joystick's two buttons</td></tr>
<tr><td>RESET</td><td>Hold CTL and tap RESET. This is Ctrl-Reset, which stops a program. RESET on its own does nothing. To restart the machine, use SYS → RESET on the toolbar</td></tr>
<tr><td>Only on the IIe and IIgs</td><td>TAB, DEL, CAPS, OA, ↑ and ↓. Also SA on the IIe, and OPTION on the IIgs</td></tr>
<tr><td>Only on the II and II Plus</td><td>REPT</td></tr>
</table>

### In Split {#split-keys}

In [SPLIT](input.md#split), the keys are on two strips, one each side of the
screen. With the A–Z letter layout, they are:

<table class="gesture-table">
<tr><th>Layer</th><th>Left strip</th><th>Right strip</th></tr>
<tr><td>ABC</td><td>A to M, then <strong>CTRL</strong> and <strong>ESC</strong></td><td>N to Z, then <strong>⇧</strong> (SHIFT) and <strong>CAPS</strong>. On the II and II Plus: <span class="kbd">'</span> and <strong>REPT</strong> instead</td></tr>
<tr><td>KEYS</td><td>ESC, CAPS and RESET; TAB, <span class="kbd">^C</span>, <span class="kbd">^S</span>; OA, SA and DEL; then the arrow keys, near your thumb, laid out as on the IIe</td><td><span class="kbd">&amp; @ % _ ` ~ [ ] \ { } |</span></td></tr>
</table>

Good to know:

- With the TUNED letter layout, the four machine keys of the ABC layer are
    all on the right strip. See [Letter layouts](input.md#letter-layouts).
- The II and II Plus have no TAB, DEL, OA, SA, ↑ or ↓. Those places are blank
    on these models.
- On the IIe with CAPS off, tap ⇧ and then a letter to type one capital.
- **REPT** (II and II Plus) works like CTRL and ⇧. Tap it, then hold the key
    you want to repeat.

### Your own keyboard {#physical-keys}

You can type on a USB or Bluetooth keyboard. See [Physical Keyboard &amp;
Mouse](input.md#physical-keyboard). On the Apple II, its keys work like this:

<table class="gesture-table">
<tr><th>Your keyboard</th><th>On the Apple II</th></tr>
<tr><td>Letters</td><td>Always capitals on the II and II Plus. On the IIe and IIgs, they follow the on-screen <strong>CAPS</strong> key. While CAPS is on (as it starts), you get capitals. While it's off, you get what you type</td></tr>
<tr><td>Numbers and symbols</td><td>The character your keyboard types. So <span class="kbd">@</span> and <span class="kbd">"</span> come out right, whatever your keyboard's layout</td></tr>
<tr><td>Ctrl + a key</td><td>That control key. For example, Ctrl+C sends <span class="kbd">^C</span></td></tr>
<tr><td>Enter, Esc, Tab, Space</td><td>RETURN, ESC, TAB (IIe and IIgs only) and SPACE</td></tr>
<tr><td>Arrow keys</td><td>The Apple's arrow keys. The II and II Plus only have ← and →</td></tr>
<tr><td>Backspace</td><td>← (as in AppleWin)</td></tr>
<tr><td>Delete</td><td>DEL (IIe and IIgs only)</td></tr>
<tr><td>Left Alt, Right Alt</td><td>On the IIe, Open Apple and Solid Apple. On the IIgs, Apple and Option. They are also the joystick's two buttons</td></tr>
<tr><td>Ctrl + SysRq (Print Screen)</td><td>Ctrl-Reset</td></tr>
</table>

## Typing: Words and Paste {#typing}

[Words](input.md#words) has four [word lists](input.md#word-lists) for the
Apple:

- **APPLESOFT BASIC**
- **INTEGER BASIC**
- **DOS 3.3**
- **PRODOS**

They hold the Apple's own commands, such as CATALOG, BRUN, PR#6 and CALL -151.
There is also C600G, the Monitor's command to start the disk in slot 6.

While a list is on, its commands come before English words. For example, with
DOS 3.3 on, CATALOG comes before CAT.

Good to know:

- A line you type in Words or paste can be at most **239** characters long.
    That's the most the Apple takes on one line.
- [Paste](input.md#paste) runs the Apple at 390% speed while it types.
- In Paste, **UPPERCASE** starts ticked on the II and II Plus, because they
    have no lowercase letters. On the IIe it starts unticked.

<div class="tip">Typing in a short machine-language program? Enter the Monitor
with <span class="kbd">CALL -151</span>. Then paste lines such as
<span class="kbd">300: A9 C1 20 ED FD 60</span>. Run the program with
<span class="kbd">300G</span>.</div>

## Controller {#controller}

When you haven't chosen a profile, a [controller](input.md#controller) uses
the built-in **Gamepad** profile:

<table class="gesture-table">
<tr><th>Controller</th><th>On the Apple II</th></tr>
<tr><td>Left stick</td><td>The joystick</td></tr>
<tr><td>D-pad</td><td>The arrow keys. The II and II Plus only have ← and →</td></tr>
<tr><td>A, B</td><td>The joystick's fire buttons, B0 and B1</td></tr>
<tr><td>START, SELECT</td><td>RETURN and ESC</td></tr>
</table>

## A mouse for the Apple IIgs {#iigs-mouse}

In builds with the Apple IIgs, the Apple's screen works as the IIgs mouse's
**touchpad**. It works like a laptop's touchpad. The pointer moves from where
it is. It never jumps to your finger.

<table class="gesture-table">
<tr><th>On the Apple's screen</th><th>On the IIgs</th></tr>
<tr><td>Drag</td><td>Moves the pointer. A fast swipe moves it up to 3 times further</td></tr>
<tr><td>Tap</td><td>A click</td></tr>
<tr><td>Tap twice</td><td>A double-click</td></tr>
<tr><td>Tap, then touch again and drag</td><td>A drag with the button held down</td></tr>
<tr><td>Touch and hold still</td><td>The button goes down (you feel a buzz). It stays down until you lift your finger</td></tr>
</table>

### When your finger is in the way

In mouse games such as *Arkanoid*, your finger covers what it's moving. The
built-in **Mouse** profile fixes this. To use it, choose **INPUT →
TOUCHSCREEN**, then **Mouse**.

<div class="screenshot"><img alt="Arkanoid starting on the Apple IIgs with the Mouse profile. The left strip is one tall area labelled TOUCHPAD, with callout 1 above its label. The right strip is one tall area labelled MOUSE BUTTON, with callout 2 above its label. The Apple's screen is between them" src="screenshots/40-iigs-mouse-profile-annotated.jpg"/></div>

<p class="caption">Above: The <strong>Mouse</strong> profile, while <strong>Arkanoid</strong> starts.</p>

<ul class="callout-list">
<li><strong>TOUCHPAD</strong> - your left thumb moves the pointer here. It takes the same gestures as the Apple's screen</li>
<li><strong>MOUSE BUTTON</strong> - the mouse button is down while your right thumb is on it</li>
</ul>

You can change the layout. For example, swap the sides, change the sizes, or
add keys beside them:

1. Duplicate the **Mouse** profile, and edit the copy.
2. In the palette, the **MOUSE** row has **TOUCHPAD** and **MOUSE BUTTON**.
    You can add as many of each as you like.
3. To resize a control, pinch it. Pinch across to make it wider. Pinch up and
    down to make it taller.

### A USB or Bluetooth mouse

1. Click the Apple's screen. Your phone's own mouse pointer disappears.
2. Your mouse now moves the IIgs pointer, and its button clicks on the IIgs.

The first time your mouse goes over the Apple's screen, a hint tells you this.
After you click, a note says how to get your mouse back. A **MOUSE** badge
stays on the toolbar while the IIgs has your mouse.

<table class="gesture-table">
<tr><th>To get your mouse back</th><th></th></tr>
<tr><td>Right-click (or middle-click)</td><td>The IIgs mouse has only one button, so the others are free for this</td></tr>
<tr><td><span class="kbd">F12</span></td><td>On a keyboard</td></tr>
<tr><td>Touch the screen</td><td>The touch still does its usual job too</td></tr>
<tr><td>Open a menu or a window, or leave the app</td><td>The mouse comes back by itself</td></tr>
</table>

## Built-in profiles {#builtin-profiles}

Every Apple tab has these three profiles. The tabs are APPLE II, APPLE IIe and
APPLE IIgs.

<table class="gesture-table">
<tr><th>Profile</th><th>What it has</th></tr>
<tr><td>Gamepad</td><td>Only a controller's buttons (see <a href="input.md#controller">Controller</a>)</td></tr>
<tr><td>Joystick</td><td>A joystick and both of its buttons. Also ESC, SPACE and RETURN, the keys games ask for most</td></tr>
<tr><td>Paddles</td><td>A DIAL and PADDLE FIRE, with the same three keys</td></tr>
</table>

### Joystick and paddles

On the Apple, the joystick and the paddles are the same thing:

- Moving the stick left and right turns paddle 0.
- Moving the stick up and down turns paddle 1.
- The stick's buttons are the paddles' buttons.

The **DIAL** turns paddle 0. Use it for paddle games such as *Little Brick
Out*. Move your finger round the dial in a circle. When you let go, the dial
stays where you left it, as a real paddle's knob does.

**PADDLE FIRE** is button 0.

You can add a DIAL and PADDLE FIRE to any custom profile. In the
[editor](profiles.md#custom-input-editor), they're under **PADDLES**. On the
IIgs, that row is called **MOUSE OR PADDLES**.

### Game profiles

These [built-in game profiles](profiles.md#builtin-profiles) are for the Apple
II:

- Beyond Castle Wolfenstein
- BurgerTime
- Choplifter
- Drol
- Karateka
- Lode Runner
- Montezuma's Revenge
- Nox Archaist (Apple IIe only)
- Prince of Persia (Apple IIe only)
- The Bard's Tale (Apple IIe only)
- Ultima IV
- Ultima V
- Wavy Navy
- Zaxxon

Most of them are on both the APPLE II and the APPLE IIe tabs. Nox Archaist,
Prince of Persia and The Bard's Tale need an Apple IIe, so they're only on the
APPLE IIe tab.

The APPLE IIgs tab also has the **Mouse** profile. See [A mouse for the Apple
IIgs](#iigs-mouse).

## Example: Nox Archaist {#example-nox}

*Nox Archaist* is a modern Apple II role-playing game. It uses almost the
whole keyboard. A custom profile can put all of its commands on the two
strips, with names, so you don't need the manual.

This layout comes with the app, as the built-in **Nox Archaist** profile. See
[Built-in game profiles](profiles.md#builtin-profiles).

<div class="screenshot"><img alt="Nox Archaist's title screen with its profile. The left strip has ESC, ATK, CAST and RET at the top, then the numbers 1 to 9 and 0, Y, N, TAB, FIRE, plus and minus, then a round D-pad with SPC in the middle. The right strip has ⇧1 to ⇧6, ⇧0 and ⇧8 at the top, then named commands such as BRD, DIG, GET, LOOK, SRCH and TALK, then QLOG and HELP, and ESC, SPC and RET at the bottom. Callouts 1, 2 and 3 are inside the game screen's left edge, beside the left strip's top row, its numbers and its D-pad. Callouts 4, 5 and 6 are inside the game screen's right edge, beside the right strip's ⇧ keys, its commands and its bottom rows" src="screenshots/10-nox-archaist-annotated.jpg"/></div>

<p class="caption">Above: <strong>Nox Archaist</strong> with its profile.</p>

### What's on each strip

<ul class="callout-list">
<li><strong>Left, top row</strong> - <span class="kbd">ESC</span> <span class="kbd">ATK</span> <span class="kbd">CAST</span> <span class="kbd">RET</span>. Attack and cast are one tap away</li>
<li><strong>Left, middle</strong> - <span class="kbd">0</span> to <span class="kbd">9</span>, and <span class="kbd">Y</span> <span class="kbd">N</span> for menus and yes-or-no questions. Then <span class="kbd">TAB</span> <span class="kbd">FIRE</span> <span class="kbd">+</span> <span class="kbd">-</span></li>
<li><strong>Left, the D-pad</strong> - the arrows walk. Tap the centre for <span class="kbd">SPC</span>, which passes a turn</li>
<li><strong>Right, top</strong> - <span class="kbd">⇧1</span> to <span class="kbd">⇧6</span> choose a party member. <span class="kbd">⇧0</span> and <span class="kbd">⇧8</span> are the game's other Shift commands</li>
<li><strong>Right, middle</strong> - the commands, by name: <span class="kbd">BRD</span> <span class="kbd">DIG</span> <span class="kbd">GET</span> <span class="kbd">HIDE</span> <span class="kbd">JUMP</span> <span class="kbd">LOOK</span> <span class="kbd">OPEN</span> <span class="kbd">SRCH</span> <span class="kbd">TALK</span> <span class="kbd">WAIT</span> <span class="kbd">EXIT</span> <span class="kbd">SAVE</span> <span class="kbd">USE</span> and more</li>
<li><strong>Right, bottom</strong> - <span class="kbd">QLOG</span> (the quest log) and <span class="kbd">HELP</span>. Below them, a spare <span class="kbd">ESC</span> <span class="kbd">SPC</span> <span class="kbd">RET</span></li>
</ul>

Movement and fighting are on the left. Everything else is on the right. So
both thumbs share the work.

### How it's made

The profile uses features from [Custom Profiles](profiles.md#profiles):

- **Renamed keys.** <span class="kbd">LOOK</span> is the
    <span class="kbd">L</span> key with a new name, so it still sends L. The
    same goes for <span class="kbd">ATK</span> (A), <span class="kbd">SRCH</span>
    (S), <span class="kbd">QLOG</span> (/) and the rest. See [Renaming a
    key](profiles.md#custom-input-editor).
- **⇧ SHIFT keys.** <span class="kbd">⇧1</span> is the
    <span class="kbd">!</span> key from the ⇧ SHIFT row, where it's already
    named ⇧1. One tap sends Shift-1. You don't need to hold SHIFT.
- **Keys on a D-pad.** The four directions are arrow keys, and the centre is
    SPC. Both [D-pad settings](profiles.md#dpad-settings), PRESS ON LIFT and
    PRESS WHEN SLIDING IN, are off. So letting go of a direction doesn't pass
    a turn by accident.

<div class="tip">Play Nox Archaist on the <strong>IIe Enhanced</strong> model,
which is the one you get until you choose another. The game needs the memory
of a 128K Apple IIe. Make your own profiles for it on the APPLE IIe
tab.</div>

<div class="tip">Made a good layout? <strong>SHARE</strong> sends it as a
<span class="kbd">.pocket6502profile</span> file. A friend can then get the
same keys with one tap. See <a href="profiles.md#profiles">Custom
Profiles</a>.</div>

## Speed and sound {#speed}

[SPEED](system.md) has these choices:

- On the Apple II: 0.5X, 1X (normal speed), 2X or 3X.
- On the IIgs: 1 MHz, 2.8 MHz (normal speed) or 8 MHz. 8 MHz is like a real
    IIgs with an accelerator card.

The IIgs speed and the Apple II speed are remembered separately.

[AUDIO](system.md) has MUTE, and separate volumes for the SPEAKER and the
MOCKINGBOARD.

### The IIgs's Mockingboard {#iigs-mockingboard}

The Mockingboard is a sound card. The II and IIe always have one in slot 4. A
real IIgs has its mouse port in slot 4 instead. So on the IIgs, you choose.

On the IIgs, SYS → AUDIO has a **MOCKINGBOARD** row. It says **ON** or
**OFF**. Until you've run a IIgs, it says *START THE IIgs FIRST*.

To switch it on:

1. Tap the **MOCKINGBOARD** row. The app asks **MOCKINGBOARD ON?**
2. Tap **SWITCH ON**. The IIgs restarts with the Mockingboard.

Its volume is then the **MB VOLUME** slider under the row. Switching the
Mockingboard off restarts the IIgs too.

The app asks first because the Mockingboard changes things:

- The Mockingboard takes the place of the mouse port. IIgs programs can still
    use the mouse. Apple II programs that look for a mouse in slot 4 won't
    find one.
- Some Apple II games don't work with a Mockingboard on a IIgs, for example
    Ultima IV and V. This happens on a real IIgs too. If a game crashes or
    hangs, switch the Mockingboard off, or play the game on the IIe.

## The picture {#picture}

- [VIDEO](view.md) has IDEAL, MON, TV, B&amp;W, AMBER, GREEN and WHITE. TV is
    the one you start with. VIDEO isn't on the Apple IIgs, which always shows
    its own colours.
- [BORDER](view.md) is only for the Apple IIgs. The IIgs has a border round
    its screen. The program picks its colour, for example blue in GS/OS and
    black in many games.

## Tips {#tips}

- **Lowercase on the IIe.** CAPS starts on. Turn it off if a game or program
    expects lowercase letters.
