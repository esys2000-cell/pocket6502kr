## Input Modes {#input-modes}

Tap <span class="kbd">INPUT</span> on the toolbar to choose how you type and
play. The app remembers your choice, and opens with it next time; the first
time, it opens in Full mode with the keys hidden; tap the keyboard button to
show them.

<table class="gesture-table">
<tr><th>Menu item</th><th>What it does</th></tr>
<tr><td>SPLIT</td><td>The machine's keys on the left and right strips, one per key, on three layers; see <a href="#split">Split</a></td></tr>
<tr><td>FULL</td><td>A large keyboard over the whole screen (the first time the app opens, with the keys hidden)</td></tr>
<tr><td>CONTROLLER</td><td>Play with a game controller, using the buttons of the profile in use. The strips stay empty; see <a href="#controller">Controller</a></td></tr>
<tr><td>TOUCHSCREEN</td><td>The profile's own controls on the strips. If you have no profile yet, this creates one; to use a ready-made one, see <a href="profiles.md#builtin-profiles">Built-in game profiles</a></td></tr>
<tr><td>WORDS</td><td>Type a whole command a word at a time, with words suggested as you type, then send it with RETURN; for adventures and BASIC. See <a href="#words">Words</a></td></tr>
<tr><td>PROFILES</td><td>Opens the <a href="profiles.md#profiles">profile manager</a>, where you choose, edit and share profiles. Shows the name of the profile in use</td></tr>
<tr><td>HAPTICS</td><td>Makes the phone vibrate when you press on-screen controls. Off until you turn it on; see <a href="#haptics">Haptics</a></td></tr>
<tr><td>PASTE</td><td>Types the text on your phone's clipboard into the machine, e.g. a BASIC program; see <a href="#paste">Pasting Text</a></td></tr>
</table>

<div class="screenshot"><img alt="The INPUT menu open over Wavy Navy: SPLIT, FULL, CONTROLLER, TOUCHSCREEN marked ACTIVE, WORDS, PROFILES with The Bard's Tale next to it, then HAPTICS marked OFF; PASTE is further down" src="screenshots/32-input-menu.jpg"/></div>

<p class="caption">Above: the <strong>INPUT</strong> menu. TOUCHSCREEN is the mode in use, and PROFILES shows the profile in use.</p>

### Split {#split}

The machine's keys sit on the two strips beside the game, one key per button,
in three **layers**. Every key goes straight to the machine the moment you
touch it, and stays down while your finger is on it, as on a real keyboard, so
holding a key repeats it.

<div class="screenshot"><img alt="Split mode: the ABC layer, A to M on the left strip and N to Z on the right, beside the machine's screen" src="screenshots/04-split-mode.jpg"/></div>

<p class="caption">Above: Split mode while playing <strong>Wavy Navy</strong>, on the ABC layer.</p>

The key next to **RETURN**, bottom right, changes the layer. It's named for
the layer it goes to: **123**, then **KEYS**, then **ABC** again.

<table class="gesture-table">
<tr><th>Layer</th><th>Left strip</th><th>Right strip</th></tr>
<tr><td>ABC</td><td>A to M, then two of the machine's keys, such as CTRL</td><td>N to Z, then two more, such as <strong>⇧</strong> (SHIFT; <strong>SHF</strong> on the C64)</td></tr>
<tr><td>123</td><td>1 to 9 and 0 like a phone's number pad, with <span class="kbd">. , $ " :</span></td><td><span class="kbd">+ - * / ^ =</span>, then <span class="kbd">( ) ; &lt; &gt; # ? ' !</span></td></tr>
<tr><td>KEYS</td><td>The machine's other keys, with the arrow keys near your thumb</td><td>The rarer symbols the machine has</td></tr>
</table>

Your machine's page shows what's on ABC and KEYS. The bottom row stays the
same on every layer: **←** and **SPACE** on the left, the layer key and
**RETURN** on the right. A key the model doesn't have is left blank. Keys light
up while you touch them.

#### Letter layouts {#letter-layouts}

**Hold** the layer key to switch how the letters are laid out; a message
names the layout. Hold it again to switch back. Your choice is
kept, and Words uses it too.

- **A–Z** - A to M on the left, N to Z on the right, as in the table above
- **TUNED** - for QWERTY typists: each letter is on the side QWERTY has it
    (Q W E R T, A S D F G and Z X C V B on the left), near the keys it's
    next to on QWERTY, with the commonest letters nearest your thumbs. The
    machine's two extra keys from the left strip move to the right strip,
    with the other two

#### CTRL, ⇧ and the other keys you hold {#modifiers}

These work the same way on Split's strips and on the Full keyboard:

<table class="gesture-table">
<tr><th>Do this</th><th>What it does</th></tr>
<tr><td><strong>Tap</strong> it, then another key</td><td>It stays down for that one key, then lets go. CTRL then C sends <span class="kbd">^C</span>. It's lit while it waits; tap it again to cancel</td></tr>
<tr><td><strong>Hold</strong> it while you tap other keys</td><td>Down until you let go, as on a real keyboard</td></tr>
<tr><td><strong>Hold</strong> it on its own until a bar shows on it, then let go</td><td><strong>Locked</strong>: it stays down for every key you type, until you tap it again</td></tr>
</table>

Lock SHIFT to type a row of capitals or graphics without tapping it before each
key, or lock CTRL for a run of control keys. The phone vibrates as a key locks
(if HAPTICS is on). Only CTRL, ⇧ (SHIFT) and the machine's other modifiers
lock; the Apple II's REPT doesn't, as it would repeat every key. A key that
locks by itself, like the C64's SHIFT LOCK, also shows a bar while it's down.
On Split the bar is the key's light, which is a dot while the key waits; on the
Full keyboard a locked key has an amber outline and a bar along its bottom.
A reset, a model switch, loading a save state or leaving the app lets every
locked key go.

<div class="screenshot"><img alt="Split on the C64 at BASIC's READY prompt, on the ABC layer: CTRL on the left strip lit, with a bar for its light, locked; SHF on the right strip lit, with a dot, waiting for the next key. Each letter's SHIFT graphic is bright, the one SHF types: ♠ on A, ● on Q" src="screenshots/c64-09-modifier-lock.jpg"/></div>

<p class="caption">Above: <strong>CTRL</strong> locked (its bar) and <strong>SHF</strong> waiting for the next key (its dot), on the C64.</p>

### Words {#words}

For text adventures, BASIC and anything else you type commands into. You build
the whole command first, a word at a time, with words suggested as you type;
nothing goes to the machine until you tap **RETURN**, which types the line in
one go. Words starts as soon as a game is running; before that, its keys are
dimmed and the bar says **START THE MACHINE TO TYPE**.

<div class="screenshot"><img alt="Words mode with the DOS 3.3 CATALOG listing on screen: A to M with . and , on the left strip, N to Z with ' and ? on the right; under the machine's screen the bar shows the book at its left, RU being typed, underlined, then the wheel button and the words RUN, RUB and RUNNING" src="screenshots/37-words.jpg"/></div>

<p class="caption">Above: Words at BASIC's prompt. CATALOG was typed and sent;
now <strong>RU</strong> is being typed, and the bar offers words that start
with it.</p>

#### The strips

Each letter has its own key: A to M on the left, N to Z on the right, with
<span class="kbd">. ,</span> and <span class="kbd">' ?</span>, or laid out
for QWERTY typists (hold the layer key; see [Letter layouts](#letter-layouts)).
Under them,
**←** and **SPACE** on the left, the layer key and **RETURN** on the right.
The layer key works as in [Split](#split): **123** for digits and symbols,
**KEYS** for the rarer symbols (and **CAPS** where the machine has it), **ABC** for the
letters again.

#### The bar

The bar sits on its own row under the machine's screen, so it hides none of the
game. At its far left is the **book**, which picks the [word
lists](#word-lists). Next to it is your command so far, in the case the machine
will get it, with the word you're typing underlined. On the right are up to
three words that start with what you've typed:

- **Tap a word** to finish the word you're typing with it
- **SPACE** keeps just the letters you typed, as a word
- **←** deletes a letter; hold it to keep deleting. With no letters left, it
    opens the last word again so you can change it
- **RETURN** types the whole line into the machine, then empties the bar

A long command keeps its end in view, where you're typing; its start fades out
at the left. A line stops growing at the most the machine's own
line input takes (your machine's page says how many). A long word in the bar is cut with its end fading out, so
your command always keeps its room; tapping it still gives the whole word.
While the machine is off, the bar shows only the book and **START THE MACHINE
TO TYPE**.

#### Word lists {#word-lists}

Words suggests from the word lists that are on. Tap the **book** at the left
of the bar to see them all and switch each one **ON** or **OFF**; the menu
stays open while you switch.

- **ENGLISH**: about 50,000 words, for text adventures. On until you switch
    it off
- **Your machine's lists**: the commands of its BASIC and disk system, which
    your machine's page lists. While one is on, its commands come before
    English words
- Any list can be off, English too, if you only want BASIC or DOS. With
    every list off, the book dims, and only the words on the screen and your
    own words are suggested
- The lists you pick are kept for each machine, and a save state keeps them:
    loading it puts them back

<div class="screenshot"><img alt="The book's menu open over the CATALOG listing: ENGLISH ON, APPLESOFT BASIC OFF, INTEGER BASIC OFF, DOS 3.3 ON and PRODOS OFF, with the book lit at the left of the bar" src="screenshots/39-word-lists.jpg"/></div>

<p class="caption">Above: the word lists, with a disk system's commands switched on beside
English.</p>

#### The word wheel {#word-wheel}

When more words fit than the bar has room for, a **wheel button** (a ring of
dots) shows at the left of the bar's words. Tap it and the **word wheel**
opens over the machine's screen: up to eight words in a ring, the best at the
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
come whole, less the punctuation around them (<span class="kbd">LAMP.</span>
gives LAMP).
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

- The commands of the machine's BASIC and disk system, while their list is
    on, come before English words
- At the start of a command, verbs and directions come first (GET, LOOK,
    NORTH); after the first word, nouns do
- Small words like THE and A come last
- The word you've typed in full comes first

### Full

A large keyboard fills the game area, with the machine's screen behind it at the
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
- Some keys have short names, such as **CTL** (CTRL) and **SHF** (SHIFT).
    Your machine's page lists its own
- CTRL, SHIFT and the other modifiers can be tapped for the next key, held,
    or locked, as on Split: see [CTRL, ⇧ and the other keys you
    hold](#modifiers)

<div class="screenshot"><img alt="Full keyboard over Taipan's title screen with the KEYBOARD OPACITY slider open at 45% under the ◑ 45% button, and the toolbar along the bottom" src="screenshots/05-full-keyboard.jpg"/></div>

<p class="caption">Above: Full mode over <strong>Taipan</strong>, with the opacity slider open at 45% so the game shows through the keys.</p>

### Touchscreen {#touchscreen}

Shows the controls from your custom profile: keys, a D-pad, a joystick, fire
buttons and the machine's other devices, placed wherever you like on the two strips. Build them in the
[Custom Input Editor](profiles.md#custom-input-editor). A connected game
controller works at the same time, so on a handheld you can use its buttons
and the screen together.

<table class="gesture-table">
<tr><th>Control</th><th>How it works</th></tr>
<tr><td>Key</td><td>Pressed while your finger is on it</td></tr>
<tr><td>D-pad</td><td>Eight directions and a centre. Slide your finger to change direction. Like a digital joystick, up, down, left and right have wider slices than the diagonals, so they're easier to hold, and a direction stays on until you clearly move off it. If the centre has a key, lifting your finger off a direction taps it once, e.g. the key a game uses to stop your character walking (see <a href="profiles.md#custom-input-editor">Keys on a D-pad</a>). You can change this per D-pad (see <a href="profiles.md#dpad-settings">D-pad settings</a>)</td></tr>
<tr><td>Joystick</td><td>Works like the machine's joystick and springs back to the centre when you let go. The ring shows the dead zone. A digital joystick (the C64's, the Atari's) has eight arrows round it like a compass; the one it's pushing lights up. Straight directions are easier to hold than diagonals, and a direction stays on until you clearly move off it</td></tr>
<tr><td>Fire buttons</td><td>The joystick's fire buttons, named as on the machine. One can press two at once</td></tr>
</table>

### Controller {#controller}

Play with a USB or Bluetooth game controller, or a handheld's built-in
buttons. Choose <span class="kbd">INPUT</span> → **CONTROLLER**. The
controller uses the buttons of the profile in use; the strips beside the game
stay empty. With no profile in use, the machine's built-in **Gamepad**
profile is used; your machine's page lists its buttons.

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

## Physical Keyboard &amp; Mouse {#physical-keyboard}

Connect a USB or Bluetooth keyboard and type straight into the machine.
There's nothing to turn on, and the on-screen controls keep working alongside
it. Each machine maps your keys its own way; your machine's page has the
table.

### Menus, dialogs and the mouse

The keyboard types into the game only while the game is showing. While a menu,
dialog or editor is open, keys go to the app instead. For example, you can
type a key's new name in the editor without the game seeing it.

Use the toolbar and every other screen with touch or a mouse: a click works
like a tap, and the scroll wheel scrolls lists such as the library. The
mouse pointer hides itself after a few seconds.

On a machine that has a mouse of its own, your mouse can be the machine's
mouse too, and the screen a touchpad for it: see your machine's page.

Keys your phone uses itself, such as Back, volume, media and brightness keys,
and shortcuts with the Windows or search key, keep working as usual.

<div class="tip">Holding a key repeats it the way the machine does.</div>

## Haptics {#haptics}

Haptics makes your phone vibrate briefly when you press an on-screen control,
so you can feel each press without looking. Turn it on in
<span class="kbd">INPUT</span> → **HAPTICS**. It's off until you turn it on.

<div class="screenshot"><img alt="The HAPTICS page of the INPUT menu: HAPTICS ON, a STRENGTH slider at 23%, a LENGTH slider at 21 ms, and the note BUZZES ON TOUCH CONTROLS ONLY" src="screenshots/15-haptics.jpg"/></div>

<p class="caption">Above: INPUT → HAPTICS with haptics on, and the STRENGTH and LENGTH sliders.</p>

<table class="gesture-table">
<tr><th>Setting</th><th>What it does</th></tr>
<tr><td>HAPTICS</td><td>Turns vibration on or off. Turning it on makes the phone vibrate once so you know it works</td></tr>
<tr><td>STRENGTH</td><td>How strong each vibration is. Some phones can only vibrate at one strength; there it's greyed out with <strong>THIS PHONE CAN ONLY CHANGE THE LENGTH</strong>, and LENGTH changes how strong it feels</td></tr>
<tr><td>LENGTH</td><td>How long each vibration lasts, from 5 to 50 ms. Short vibrations feel crisp; long ones blur together when you press quickly</td></tr>
</table>

Each time you let go of a slider, the phone vibrates once with the new
setting. Haptic settings are global.

### What makes the phone vibrate

<table class="gesture-table">
<tr><th>Control</th><th>When</th></tr>
<tr><td>Keys</td><td>When you press one, on the strips, the full keyboard and custom controls</td></tr>
<tr><td>A modifier locking</td><td>When you've held CTRL, ⇧ or another modifier long enough to lock it</td></tr>
<tr><td>D-pad</td><td>Each time your finger moves into a new direction, and when the centre key is pressed</td></tr>
<tr><td>Fire buttons</td><td>When you press one</td></tr>
<tr><td>Joystick</td><td>Once as the stick leaves the dead zone (the ring in the middle), the moment it starts moving your character. On a digital joystick, each time it pushes a new direction</td></tr>
</table>

A physical keyboard never makes the phone vibrate. If nothing vibrates, check
your phone's vibration settings: when vibration is turned off for the whole
phone, Pocket6502 can't make it vibrate either. On a device without vibration,
HAPTICS shows **N/A**.

## Pasting Text {#paste}

Paste types the text on your phone's clipboard into the machine, as if you
typed it yourself. It's handy when you write BASIC or assembly on a computer,
or with a coding assistant, and want to run it on the machine without typing
it all again.

1. Copy the text on your phone, or send it from your computer (with clipboard
    sync, a messaging app or email) and copy it there
2. Get the machine ready for it. For a BASIC program, type
    <span class="kbd">NEW</span> at BASIC's prompt; for
    an editor or assembler, open it where you want the text to go
3. Tap <span class="kbd">INPUT</span> → **PASTE**. A preview shows what will
    be typed
4. Tap **PASTE**. The machine types it in, line by line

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
<tr><td>CHANGED TO PLAIN TEXT</td><td>Curly quotes, long dashes, tabs and similar characters were changed to the plain ones the machine has, e.g. “ ” to <span class="kbd">"</span>. Copied code often contains these</td></tr>
<tr><td>LEFT OUT</td><td>Characters the machine hasn't got, such as accented letters and emoji. They aren't typed</td></tr>
<tr><td>OVER … CHARACTERS</td><td>Shown in amber, with the line's number. The machine's BASIC takes only so many characters per line (your machine's page says how many), so it cuts these lines short. You can still paste, but split long lines first if you can</td></tr>
<tr><td>UPPERCASE</td><td>Tap to switch. When ticked, letters are typed as capitals</td></tr>
</table>

**UPPERCASE** starts ticked on a machine with no lowercase letters. Elsewhere
it starts unticked, so text is typed as written. Tick it
if your program is in lowercase and BASIC answers <span class="kbd">?SYNTAX
ERROR</span>. UPPERCASE changes every letter, including text inside quotes.

If nothing in the clipboard can be typed, or it's over 64 KB, the **PASTE**
button is greyed out.

### While it's pasting

- The machine runs at its fastest speed setting, and a bar at the bottom of
    the display shows **PASTING 87 / 214 · TAP TO CANCEL**. When the paste
    ends, your own speed setting comes back
- Each character is typed only when the program is ready for it, and there's
    a short pause after each line, so nothing gets lost
- Your own typing is ignored until the paste ends, so it can't mix into the
    text

<div class="screenshot"><img alt="A BASIC program being typed in line by line, with the bar PASTING 1392 / 1675 · TAP TO CANCEL along the bottom of the machine's screen" src="screenshots/17-paste-progress.jpg"/></div>

<p class="caption">Above: A 65-line BASIC program being pasted. The bar at the bottom shows how far it has got; tap it to cancel.</p>

**To stop a paste**, tap the bar. Opening a menu or dialog, RESET and loading
a save state stop it too. What's already typed stays on the screen; a
half-typed line waits for you to finish it or delete it. Switching to another
app only pauses the paste; it carries on when you come back.

