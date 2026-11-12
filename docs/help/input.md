## Input Modes {#input-modes}

Tap <span class="kbd">INPUT</span> on the toolbar to choose how you type and
play. The app remembers your choice, and opens with it next time; the first
time, it opens in Full mode with the keys hidden; tap the keyboard button to
show them.

<table class="gesture-table">
<tr><th>Menu item</th><th>What it does</th></tr>
<tr><td>SPLIT</td><td>The Apple's keys on the left and right strips, one per key, on three layers; see <a href="#split">Split</a></td></tr>
<tr><td>FULL</td><td>A large keyboard over the whole screen (the first time the app opens, with the keys hidden)</td></tr>
<tr><td>CONTROLLER</td><td>Play with a game controller, using the buttons of the profile in use. The strips stay empty; see <a href="#controller">Controller</a></td></tr>
<tr><td>TOUCHSCREEN</td><td>The profile's own controls on the strips. If you have no profile yet, this creates one; to use a ready-made one, see <a href="profiles.md#builtin-profiles">Built-in game profiles</a></td></tr>
<tr><td>WORDS</td><td>Type a whole command a word at a time, with words suggested as you type, then send it with RETURN; for adventures and BASIC. See <a href="#words">Words</a></td></tr>
<tr><td>PROFILES</td><td>Opens the <a href="profiles.md#profiles">profile manager</a>, where you choose, edit and share profiles. Shows the name of the profile in use</td></tr>
<tr><td>HAPTICS</td><td>Makes the phone vibrate when you press on-screen controls. Off until you turn it on; see <a href="#haptics">Haptics</a></td></tr>
<tr><td>PASTE</td><td>Types the text on your phone's clipboard into the Apple II, e.g. a BASIC program; see <a href="#paste">Pasting Text</a></td></tr>
</table>

<div class="screenshot"><img alt="The INPUT menu open over Wavy Navy: SPLIT, FULL, CONTROLLER, TOUCHSCREEN marked ACTIVE, WORDS, PROFILES with The Bard's Tale next to it, then HAPTICS marked OFF; PASTE is further down" src="screenshots/32-input-menu.jpg"/></div>

<p class="caption">Above: the <strong>INPUT</strong> menu. TOUCHSCREEN is the mode in use, and PROFILES shows the profile in use.</p>

### Split {#split}

The Apple's keys sit on the two strips beside the game, one key per button, in
three **layers**. Every key goes straight to the Apple the moment you touch
it, and stays down while your finger is on it, as on a real keyboard, so
holding a key repeats it.

<div class="screenshot"><img alt="Split mode: the ABC layer, A to M on the left strip and N to Z on the right, beside the Apple's screen" src="screenshots/04-split-mode.jpg"/></div>

<p class="caption">Above: Split mode while playing <strong>Wavy Navy</strong>, on the ABC layer.</p>

The key next to **RETURN**, bottom right, changes the layer. It's named for
the layer it goes to: **123**, then **KEYS**, then **ABC** again.

<table class="gesture-table">
<tr><th>Layer</th><th>Left strip</th><th>Right strip</th></tr>
<tr><td>ABC</td><td>A to M, then <strong>CTRL</strong> and <strong>ESC</strong></td><td>N to Z, then <strong>⇧</strong> (SHIFT) and <strong>CAPS</strong>. On the II and II Plus: <span class="kbd">'</span> and <strong>REPT</strong></td></tr>
<tr><td>123</td><td>1 to 9 and 0 like a phone's number pad, with <span class="kbd">. , $ " :</span></td><td><span class="kbd">+ - * / ^ =</span>, then <span class="kbd">( ) ; &lt; &gt; # ? ' !</span></td></tr>
<tr><td>KEYS</td><td>TAB, <span class="kbd">^C</span>, <span class="kbd">^S</span>, OA, SA and DEL, then the arrow keys near your thumb</td><td><span class="kbd">&amp; @ % _ ` ~ [ ] \ { } |</span></td></tr>
</table>

The bottom row stays the same on every layer: **←** and **SPACE** on the left,
the layer key and **RETURN** on the right. A key the model doesn't have (TAB,
DEL, OA, SA, ↑ and ↓ on the II and II Plus) is left blank. Keys light up while
you touch them.

#### CTRL, ⇧ and REPT

- **Tap** one, then another key: it stays down for that one key, then lets
    go. CTRL then C sends <span class="kbd">^C</span>; on the IIe with CAPS
    off, ⇧ then a letter types one capital. It's lit while it waits; tap it
    again to cancel
- **Hold** it while you tap other keys, as on a real keyboard: it lets go
    when you do
- **REPT** (II and II Plus) works the same way: tap it, then hold the key
    you want to repeat

### Words {#words}

For text adventures, BASIC and anything else you type commands into. You build
the whole command first, a word at a time, with words suggested as you type;
nothing goes to the Apple until you tap **RETURN**, which types the line in
one go. Words starts as soon as a game is running; before that, its keys are
dimmed and the bar says **START THE MACHINE TO TYPE**.

<div class="screenshot"><img alt="Words mode with the DOS 3.3 CATALOG listing on screen: A to M with . and , on the left strip, N to Z with ' and ? on the right; under the Apple's screen the bar shows the book at its left, RU being typed, underlined, then the wheel button and the words RUN, RUB and RUNNING" src="screenshots/37-words.jpg"/></div>

<p class="caption">Above: Words at BASIC's prompt. CATALOG was typed and sent;
now <strong>RU</strong> is being typed, and the bar offers words that start
with it.</p>

#### The strips

Each letter has its own key: A to M on the left, N to Z on the right, with
<span class="kbd">. ,</span> and <span class="kbd">' ?</span>. Under them,
**←** and **SPACE** on the left, the layer key and **RETURN** on the right.
The layer key works as in [Split](#split): **123** for digits and symbols,
**KEYS** for the rarer symbols (and **CAPS** on a IIe), **ABC** for the
letters again.

#### The bar

The bar sits on its own row under the Apple's screen, so it hides none of the
game. At its far left is the **book**, which picks the [word
lists](#word-lists). Next to it is your command so far, in the case the Apple
will get it, with the word you're typing underlined. On the right are up to
three words that start with what you've typed:

- **Tap a word** to finish the word you're typing with it
- **SPACE** keeps just the letters you typed, as a word
- **←** deletes a letter; hold it to keep deleting. With no letters left, it
    opens the last word again so you can change it
- **RETURN** types the whole line into the Apple, then empties the bar

A long command keeps its end in view, where you're typing; its start fades out
at the left. A line stops growing at 239 characters, the most the Apple's own
line input takes. A long word in the bar is cut with its end fading out, so
your command always keeps its room; tapping it still gives the whole word.
While the machine is off, the bar shows only the book and **START THE MACHINE
TO TYPE**.

#### Word lists {#word-lists}

Words suggests from the word lists that are on. Tap the **book** at the left
of the bar to see them all and switch each one **ON** or **OFF**; the menu
stays open while you switch.

- **ENGLISH**: about 50,000 words, for text adventures. On until you switch
    it off
- **APPLESOFT BASIC**, **INTEGER BASIC**, **DOS 3.3** and **PRODOS**: their
    commands, such as CATALOG, BRUN, PR#6 and CALL -151 (and C600G, the
    Monitor's command to start the disk in slot 6). While one is on, its
    commands come before English words: with DOS 3.3 on, CATALOG comes before
    CAT
- Any list can be off, English too, if you only want BASIC or DOS. With
    every list off, the book dims, and only the words on the screen and your
    own words are suggested
- The lists you pick are kept for each kind of Apple (II and II Plus, IIe,
    IIgs), and a save state keeps them: loading it puts them back

<div class="screenshot"><img alt="The book's menu open over the CATALOG listing: ENGLISH ON, APPLESOFT BASIC OFF, INTEGER BASIC OFF, DOS 3.3 ON and PRODOS OFF, with the book lit at the left of the bar" src="screenshots/39-word-lists.jpg"/></div>

<p class="caption">Above: the word lists, with DOS 3.3 switched on beside
English.</p>

#### The word wheel {#word-wheel}

When more words fit than the bar has room for, a **wheel button** (a ring of
dots) shows at the left of the bar's words. Tap it and the **word wheel**
opens over the Apple's screen: up to eight words in a ring, the best at the
top, then clockwise. The bar's three are the wheel's first three.

<div class="screenshot"><img alt="The word wheel open over the CATALOG listing: RUN at the top with a thicker border, then clockwise RUB, RUNNING, RULES, RUSSIAN, RU, RULE and RUSSIA in an oval ring, × in the middle, and the wheel button lit in the bar, with the book at its left" src="screenshots/38-word-wheel.jpg"/></div>

<p class="caption">Above: the word wheel for <strong>RU</strong>. Tap a word
to use it; <strong>×</strong> in the middle, or anywhere outside the words,
closes it.</p>

- It follows your typing: type another letter and its words change
- It closes by itself once a word goes in, or when no word starts with what
    you've typed
- Tap the wheel button again to close it

#### Tapping words on the screen

Tap any word the game printed to put it into your command: handy for names and
words no dictionary knows. A word is everything between spaces, so commands
come whole (<span class="kbd">PR#6</span>, <span class="kbd">$300</span>),
less the punctuation around them (<span class="kbd">LAMP.</span> gives LAMP).
This works on text: a text screen, or the four lines of text under a game's
graphics. Words a game draws into its graphics can't be read.

Words on the screen are also suggested in the bar and on the wheel, ahead of
most English words, while they're on the screen and for a while after.

#### Your own words

A word you send that none of the [word lists](#word-lists) that are on has (a
game's name for a place, a spell, a character) is kept as one of **your
words** and suggested next time, in every game. They have a **dashed border**.
To forget one, flick it away, in the bar or on the wheel; it won't be
suggested again, even when the game prints it, until you send it again. Words
learns only from what you send, never from what a game prints.

#### How words are suggested

From the [word lists](#word-lists) that are on, commonest first, then:

- The commands of BASIC, DOS 3.3 or ProDOS, while their list is on, come
    before English words
- At the start of a command, verbs and directions come first (GET, LOOK,
    NORTH); after the first word, nouns do
- Small words like THE and A come last
- The word you've typed in full comes first

### Full

A large keyboard fills the game area, with the Apple's screen behind it at the
biggest size that fits. The toolbar stays at the bottom, below the keys, as in
the other modes. To leave Full mode, choose another mode from **INPUT**.

The **keyboard button** next to the drive lights on the toolbar works in two
ways:

- **From Split, Controller, Touchscreen or Words** it pulls the Full
    keyboard down for a moment, and tapping it again goes back to what you
    had. For example, in **Ultima V** with your custom controls: tap it, type
    what you want to say to someone, tap it again, and you're back in
    Touchscreen. If you leave the app with the keyboard pulled down, it's
    still pulled down when the app opens, and tapping the button still goes
    back. A save state made with the keyboard pulled down loads the same way
- **In Full mode chosen from INPUT** (or when the app opens in Full mode) it
    hides the keys, for example to read a long passage in a text adventure,
    and tapping it again brings them back. You stay in Full mode, so the game
    doesn't move. While the keys are hidden nothing can be typed. If you leave
    the app with them hidden, they're still hidden when it opens

The button is lit while the keys are showing.

- **◑ 90%** (top right) opens a slider that sets how see-through the keys
    are, from 30% to 100% in 5% steps. The keys change as you drag. Tap
    anywhere else to close it; that tap doesn't type. Your choice is
    remembered
- While a toolbar menu is open, the keys and the ◑ button step aside so the
    menu is easy to read. They come back when the menu closes
- Screens you open from the toolbar, like the disk library or Save States,
    cover the keyboard. Close them and you're back typing
- Some keys have short names: **CTL** (CTRL), **SHF** (SHIFT), **CAP**
    (CAPS) and **␣** (SPACE)

<div class="screenshot"><img alt="Full keyboard over Taipan's title screen with the KEYBOARD OPACITY slider open at 45% under the ◑ 45% button, and the toolbar along the bottom" src="screenshots/05-full-keyboard.jpg"/></div>

<p class="caption">Above: Full mode over <strong>Taipan</strong>, with the opacity slider open at 45% so the game shows through the keys.</p>

### Touchscreen

Shows the controls from your custom profile: keys, a D-pad, a joystick and
paddle buttons, placed wherever you like on the two strips. Build them in the
[Custom Input Editor](profiles.md#custom-input-editor). A connected game
controller works at the same time, so on a handheld you can use its buttons
and the screen together.

<table class="gesture-table">
<tr><th>Control</th><th>How it works</th></tr>
<tr><td>Key</td><td>Pressed while your finger is on it</td></tr>
<tr><td>D-pad</td><td>Eight directions and a centre. Slide your finger to change direction. If the centre has a key, lifting your finger off a direction taps it once, e.g. the key a game uses to stop your character walking (see <a href="profiles.md#custom-input-editor">Keys on a D-pad</a>). You can change this per D-pad (see <a href="profiles.md#dpad-settings">D-pad settings</a>)</td></tr>
<tr><td>Joystick</td><td>Works like the Apple II joystick and springs back to the centre when you let go. The ring shows the dead zone</td></tr>
<tr><td>B0, B1, B0+B1</td><td>The joystick's fire buttons. B0+B1 presses both</td></tr>
</table>

### Controller {#controller}

Play with a USB or Bluetooth game controller, or a handheld's built-in
buttons. Choose <span class="kbd">INPUT</span> → **CONTROLLER**. The
controller uses the buttons of the profile in use; the strips beside the game
stay empty. With no profile in use, the built-in **Gamepad** profile is used:

<table class="gesture-table">
<tr><th>Controller</th><th>On the Apple II</th></tr>
<tr><td>Left stick</td><td>The joystick</td></tr>
<tr><td>D-pad</td><td>The arrow keys (← and → only on the II and II Plus)</td></tr>
<tr><td>A, B</td><td>The joystick's fire buttons, B0 and B1</td></tr>
<tr><td>START, SELECT</td><td>RETURN and ESC</td></tr>
</table>

The first time the app sees a controller, it asks **Use the controller?**. YES
switches to Controller; it asks only once for each controller, so a handheld's
built-in buttons are asked about once. Switch back any time with
<span class="kbd">INPUT</span> → **TOUCHSCREEN**.

<div class="screenshot"><img alt="The CONTROLLER FOUND popup over Wavy Navy: Use the controller? Switch any time in INPUT → CONTROLLER / TOUCHSCREEN, with NO and YES buttons" src="screenshots/34-use-controller.jpg"/></div>

<p class="caption">Above: what you see the first time a controller is connected.</p>

A profile without controller buttons of its own, such as the built-in game
profiles, uses the Gamepad profile's buttons above. To set them yourself, edit
a profile and switch the editor to **CONTROLLER**; see [Setting a controller's
buttons](profiles.md#controller-buttons).

## How the Keyboard Behaves {#keyboard}

The keyboard matches the model you're running. The **II** and **II Plus** use
the Apple II keyboard; the **IIe Original** and **IIe Enhanced** use the IIe
keyboard. The **IIgs** has the IIe's keys, with **OPTION** where the IIe has
SA.

<table class="gesture-table">
<tr><th>Key</th><th>What to know</th></tr>
<tr><td>CAPS</td><td>IIe and IIgs. It starts <strong>on</strong>, so letters are capitals. Turn it off for lowercase. The key lights up while it's on</td></tr>
<tr><td>SHIFT, CTRL</td><td>Hold them down while you tap another key, e.g. SHIFT+1 for <span class="kbd">!</span>. In <a href="#split">Split</a> you can also tap one, then the key</td></tr>
<tr><td>Holding a key</td><td>On the IIe a key repeats if you hold it. On the II and II Plus, hold <strong>REPT</strong> as well to repeat (in Split, tap REPT, then hold the key)</td></tr>
<tr><td>OA, SA</td><td>IIe only. The Open Apple and Solid Apple keys, which are also the joystick's two buttons</td></tr>
<tr><td>OA, OPTION</td><td>IIgs only. Its Apple and Option keys, which are also the joystick's two buttons</td></tr>
<tr><td>RESET</td><td>Hold CTL and tap RESET for Ctrl-Reset, which stops a program. RESET on its own does nothing. The toolbar's SYS → RESET restarts the machine instead</td></tr>
<tr><td>Only on the IIe and IIgs</td><td>TAB, DEL, CAPS, OA, ↑ and ↓; SA on the IIe, OPTION on the IIgs</td></tr>
<tr><td>Only on the II</td><td>REPT</td></tr>
</table>

<div class="screenshot"><img alt="The Full keyboard over Battle Chess on the Apple IIgs, at 90% opacity: ESC to RESET along the top, CTL, SHF and CAP down the left, and OA, the space bar and OPTION along the bottom, with the arrow keys" src="screenshots/43-iigs-keyboard.jpg"/></div>

<p class="caption">Above: The Full keyboard on the IIgs, over <strong>Battle Chess</strong>:
<strong>OA</strong> and <strong>OPTION</strong> each side of the space bar.</p>

## Physical Keyboard &amp; Mouse {#physical-keyboard}

Connect a USB or Bluetooth keyboard and type straight into the Apple II.
There's nothing to turn on, and the on-screen controls keep working alongside
it.

<table class="gesture-table">
<tr><th>Your keyboard</th><th>On the Apple II</th></tr>
<tr><td>Letters</td><td>Capitals on the II and II Plus. On the IIe and IIgs they follow the on-screen <strong>CAPS</strong> key: capitals while it's on (the default), what you type while it's off</td></tr>
<tr><td>Numbers and symbols</td><td>The character your keyboard types, so <span class="kbd">@</span> and <span class="kbd">"</span> come out right on any layout</td></tr>
<tr><td>Ctrl + a key</td><td>The control key, e.g. Ctrl+C sends <span class="kbd">^C</span></td></tr>
<tr><td>Enter, Esc, Tab, Space</td><td>RETURN, ESC, TAB (IIe and IIgs) and SPACE</td></tr>
<tr><td>Arrow keys</td><td>The Apple arrow keys. The II and II Plus only have ← and →</td></tr>
<tr><td>Backspace</td><td>← (as in AppleWin)</td></tr>
<tr><td>Delete</td><td>DEL (IIe and IIgs)</td></tr>
<tr><td>Left Alt, Right Alt</td><td>Open Apple and Solid Apple on the IIe, Apple and Option on the IIgs, which are also the joystick's two buttons</td></tr>
<tr><td>Ctrl + SysRq (Print Screen)</td><td>Ctrl-Reset</td></tr>
</table>

### Menus, dialogs and the mouse

The keyboard types into the game only while the game is showing. While a menu,
dialog or editor is open, keys go to the app instead. For example, you can
type a key's new name in the editor without the game seeing it.

Use the toolbar and every other screen with touch or a mouse: a click works
like a tap, and the scroll wheel scrolls lists such as the disk library. The
mouse pointer hides itself after a few seconds.

### A mouse for the Apple IIgs {#iigs-mouse}

In builds with the Apple IIgs, the Apple's screen is the IIgs mouse's
**touchpad**, like a laptop's: the pointer moves from where it is, and never
jumps to your finger.

<table class="gesture-table">
<tr><th>On the Apple's screen</th><th>On the IIgs</th></tr>
<tr><td>Drag</td><td>Moves the pointer; a fast swipe goes up to 3× further</td></tr>
<tr><td>Tap</td><td>Click</td></tr>
<tr><td>Tap twice</td><td>Double-click</td></tr>
<tr><td>Tap, then touch again and drag</td><td>Drag with the button down</td></tr>
<tr><td>Touch and hold still</td><td>Button down (a buzz) until you lift your finger</td></tr>
</table>

**Finger in the way?** In mouse games such as Arkanoid your finger covers what
it moves. Choose **INPUT → TOUCHSCREEN** and the built-in **Mouse** profile:
the left strip becomes a touchpad (the same gestures as the Apple's screen)
and the right strip the mouse button, held down while your thumb is on it. To
change sides, sizes, or add keys beside them, duplicate the profile and edit
it: the palette's **MOUSE** row has **TOUCHPAD** and **MOUSE BUTTON**, any
number of each, and a pinch across makes a control wider, up and down taller.

<div class="screenshot"><img alt="Arkanoid starting on the Apple IIgs with the Mouse profile: the left strip is one tall TOUCHPAD, the right strip one tall MOUSE BUTTON, and the Apple's screen between them" src="screenshots/40-iigs-mouse-profile.jpg"/></div>

<p class="caption">Above: The <strong>Mouse</strong> profile, starting <strong>Arkanoid</strong>.
Your left thumb moves the pointer, your right thumb clicks.</p>

With a USB or Bluetooth mouse, **click the Apple's screen** to give your mouse
to the IIgs: your phone's own mouse pointer disappears, and the mouse moves
the IIgs pointer and its button clicks. The first time a mouse goes over the
Apple's screen, a hint says so. A note says how to get it back, and a
**MOUSE** badge stays on the toolbar while the IIgs has it.

<table class="gesture-table">
<tr><th>To get the mouse back</th><th></th></tr>
<tr><td>Right-click (or middle-click)</td><td>The IIgs mouse has one button, so the others are free for this</td></tr>
<tr><td><span class="kbd">F12</span></td><td>On a keyboard</td></tr>
<tr><td>Touch the screen</td><td>The touch still does what it does</td></tr>
<tr><td>Open a menu or dialog, or leave the app</td><td>The mouse comes back by itself</td></tr>
</table>

Keys your phone uses itself, such as Back, volume, media and brightness keys,
and shortcuts with the Windows or search key, keep working as usual.

<div class="tip">Holding a key repeats it the way the Apple II does: on its own on
the IIe, and while you hold the on-screen <strong>REPT</strong> key on the II and
II Plus.</div>

## Haptics {#haptics}

Haptics makes your phone vibrate briefly when you press an on-screen control,
so you can feel each press without looking. Turn it on in
<span class="kbd">INPUT</span> → **HAPTICS**. It's off until you turn it on.

<div class="screenshot"><img alt="The HAPTICS page of the INPUT menu: HAPTICS ON, a STRENGTH slider at 23%, a LENGTH slider at 21 ms, and the note BUZZES ON TOUCH CONTROLS ONLY" src="screenshots/15-haptics.jpg"/></div>

<p class="caption">Above: INPUT → HAPTICS with haptics on, and the STRENGTH and LENGTH sliders.</p>

<table class="gesture-table">
<tr><th>Setting</th><th>What it does</th></tr>
<tr><td>HAPTICS</td><td>Turns vibration on or off. Turning it on makes the phone vibrate once so you know it works</td></tr>
<tr><td>STRENGTH</td><td>How strong each vibration is. Some phones can only vibrate at one strength; there it's greyed out with <strong>THIS PHONE CAN ONLY CHANGE LENGTH</strong>, and LENGTH changes how strong it feels</td></tr>
<tr><td>LENGTH</td><td>How long each vibration lasts, from 5 to 50 ms. Short vibrations feel crisp; long ones blur together when you press quickly</td></tr>
</table>

Each time you let go of a slider, the phone vibrates once with the new
setting. Haptic settings are global.

### What makes the phone vibrate

<table class="gesture-table">
<tr><th>Control</th><th>When</th></tr>
<tr><td>Keys</td><td>When you press one, on the strips, the full keyboard and custom controls</td></tr>
<tr><td>D-pad</td><td>Each time your finger moves into a new direction, and when the centre key is pressed</td></tr>
<tr><td>B0, B1, B0+B1</td><td>When you press one</td></tr>
<tr><td>Joystick</td><td>Once as the stick leaves the dead zone (the ring in the middle), the moment it starts moving your character</td></tr>
</table>

A physical keyboard never makes the phone vibrate. If nothing vibrates, check
your phone's vibration settings: when vibration is turned off for the whole
phone, Pocket6502 can't make it vibrate either. On a device without vibration,
HAPTICS shows **N/A**.

## Pasting Text {#paste}

Paste types the text on your phone's clipboard into the Apple II, as if you
typed it yourself. It's handy when you write BASIC or assembly on a computer,
or with a coding assistant, and want to run it on the Apple II without typing
it all again.

1. Copy the text on your phone, or send it from your computer (with clipboard
    sync, a messaging app or email) and copy it there
2. Get the Apple II ready for it. For a BASIC program, type
    <span class="kbd">NEW</span> at the <span class="kbd">]</span> prompt; for
    an editor or assembler, open it where you want the text to go
3. Tap <span class="kbd">INPUT</span> → **PASTE**. A preview shows what will
    be typed
4. Tap **PASTE**. The Apple II types it in, line by line

Paste types into whatever is on the screen, just like your own typing. It
doesn't know which program is running, so in a game the text becomes key
presses.

### The preview

Before anything is typed, the preview shows the first few lines and tells you
about the text:

<div class="screenshot"><img alt="The PASTE preview dialog: the first 8 lines of a BASIC program, '... 2 MORE LINES', '178 CHARACTERS · 10 LINES', '12 CHANGED TO PLAIN TEXT (QUOTES, DASHES, TABS)', an unticked UPPERCASE switch, and CANCEL and PASTE buttons" src="screenshots/16-paste-preview.jpg"/></div>

<p class="caption">Above: The preview for a short BASIC program copied with curly quotes and a long dash, which were changed to plain text.</p>

<table class="gesture-table">
<tr><th>You see</th><th>What it means</th></tr>
<tr><td>CHARACTERS · LINES</td><td>How much will be typed. Each line ends with RETURN</td></tr>
<tr><td>CHANGED TO PLAIN TEXT</td><td>Curly quotes, long dashes, tabs and similar characters were changed to the plain ones the Apple II has, e.g. “ ” to <span class="kbd">"</span>. Copied code often contains these</td></tr>
<tr><td>LEFT OUT</td><td>Characters with no Apple II equivalent, such as accented letters and emoji. They aren't typed</td></tr>
<tr><td>OVER 239 CHARACTERS</td><td>Shown in amber. The Apple II accepts at most 239 characters per line, so BASIC cuts these lines short. You can still paste, but split long lines first if you can</td></tr>
<tr><td>UPPERCASE</td><td>Tap to switch. When ticked, letters are typed as capitals</td></tr>
</table>

**UPPERCASE** starts ticked on the II and II Plus, which have no lowercase
letters. On the IIe it starts unticked, so text is typed as written. Tick it
if your program is in lowercase and BASIC answers <span class="kbd">?SYNTAX
ERROR</span>. UPPERCASE changes every letter, including text inside quotes.

If nothing in the clipboard can be typed, or it's over 64 KB, the **PASTE**
button is greyed out.

### While it's pasting

- The Apple II runs at its fastest speed (390%), and a bar at the bottom of
    the display shows **PASTING 87 / 214 · TAP TO CANCEL**. When the paste
    ends, your own speed setting comes back
- Each character is typed only when the program is ready for it, and there's
    a short pause after each line, so nothing gets lost
- Your own typing is ignored until the paste ends, so it can't mix into the
    text

<div class="screenshot"><img alt="A BASIC program being typed in line by line, with the bar PASTING 1392 / 1675 · TAP TO CANCEL along the bottom of the Apple's screen" src="screenshots/17-paste-progress.jpg"/></div>

<p class="caption">Above: A 65-line BASIC program being pasted. The bar at the bottom shows how far it has got; tap it to cancel.</p>

**To stop a paste**, tap the bar. Opening a menu or dialog, RESET and loading
a save state stop it too. What's already typed stays on the screen; a
half-typed line waits for you to finish it or delete it. Switching to another
app only pauses the paste; it carries on when you come back.

<div class="tip">Typing in a short machine-language program? Enter the Monitor
with <span class="kbd">CALL -151</span>, then paste lines like
<span class="kbd">300: A9 C1 20 ED FD 60</span> and run it with
<span class="kbd">300G</span>.</div>
