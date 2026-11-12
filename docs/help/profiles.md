## Custom Profiles {#profiles}

A profile is one set of custom controls, such as one per game. Open the
profile manager with <span class="kbd">INPUT</span> → **PROFILES**.

Profiles are kept separately for the two keyboards. Use the **APPLE II** and
**APPLE IIe** tabs to switch. You can only use profiles from the tab that
matches the model you're running. On the other tab, the line under the tabs
tells you to switch model in <span class="kbd">SYS</span> → **MODEL** to use
them.

<div class="screenshot"><img alt="Profile manager with numbered callouts: keyboard tabs, compatibility line, the list with MY PROFILES and BUILT-IN sections, SHARE and IMPORT, FIND" src="screenshots/11-profiles-annotated.jpg"/></div>

<p class="caption">Above: The profile manager on the APPLE IIe tab: your own profiles at the top, built-in game profiles below.</p>

<ul class="callout-list">
<li><strong>APPLE II / APPLE IIe</strong> - the profiles for each keyboard</li>
<li><strong>Compatibility line</strong> - whether these profiles work with the current model</li>
<li><strong>The list</strong> - <strong>MY PROFILES</strong> first, then the
  <a href="#builtin-profiles">built-in game profiles</a>. Each heading stays at the
  top while you scroll its list. Tap a profile to select it.
  <strong>ACTIVE</strong> is the one in use, shown first; <strong>SELECTED</strong>
  is the one the buttons act on</li>
<li><strong>SHARE / IMPORT</strong> - send a profile to a friend, or add one from a file</li>
<li><strong>FIND</strong> - <a href="library.md#find">search</a> the profiles by name</li>
</ul>

<table class="gesture-table">
<tr><th>Button</th><th>What it does</th></tr>
<tr><td>USE</td><td>Play with the selected profile</td></tr>
<tr><td>EDIT</td><td>Put the selected profile in use and open it in the <a href="#custom-input-editor">editor</a>. For a built-in profile, it offers to make your own copy to edit</td></tr>
<tr><td>NEW</td><td>Create a profile and open the editor</td></tr>
<tr><td>DUPLICATE</td><td>Copy the selected profile under a new name</td></tr>
<tr><td>RENAME</td><td>Change the selected profile's name (not for built-in profiles)</td></tr>
<tr><td>DELETE</td><td>Delete the selected profile, after asking (not for built-in profiles)</td></tr>
<tr><td>SHARE</td><td>Send the profile as a <span class="kbd">.pocket6502profile</span> file, e.g. by WhatsApp or email</td></tr>
<tr><td>IMPORT</td><td>Add a profile from a file</td></tr>
<tr><td>FIND</td><td><a href="library.md#find">Search</a> the profiles by name, as you type</td></tr>
</table>

<div class="tip">Someone sent you a profile? Open the
<span class="kbd">.pocket6502profile</span> file from WhatsApp or your Files app
and choose Pocket6502. It's imported straight away.</div>

<div class="warn">Import a profile on the tab for its keyboard. An Apple IIe
profile can't be imported on the APPLE II tab, and the other way round.</div>

### Built-in game profiles {#builtin-profiles}

Pocket6502 comes with ready-made controls for some games. They're listed under
**BUILT-IN** in the profile manager, with a **BUILT-IN** tag on each one.
First comes **Gamepad**, the starting profile: the controller buttons in
[Controller](input.md#controller), and empty strips. Then the games:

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

Most are on both the APPLE II and the APPLE IIe tabs. Nox Archaist, Prince of
Persia and The Bard's Tale need an Apple IIe, so they're only on the APPLE IIe
tab. Select one and tap **USE**.

Built-in profiles can't be changed, renamed or deleted, so they're always as
they came with the app, and app updates can improve them. To change one:

1. Select it and tap **DUPLICATE**, or tap **EDIT** and choose **MAKE A
    COPY**
2. Name your copy. It goes under **MY PROFILES** and opens in the
    [editor](#custom-input-editor)

<div class="tip">Your copy is yours: app updates never change it. The built-in
one stays in the list too, so you can go back to it any time.</div>

A profile of your own can't have the same name as a built-in one, so the app
suggests names like **Lode Runner Copy**.

## Custom Input Editor {#custom-input-editor}

Build your own controls for a game. Open the editor with
<span class="kbd">INPUT</span> → **PROFILES**: select a profile and tap
**EDIT**. The two strips show your layout; the column in the middle holds
everything you can add. The switch under CANCEL and SAVE, **TOUCHSCREEN |
CONTROLLER**, changes between the on-screen controls and a game controller's
buttons.

<div class="screenshot"><img alt="Custom input editor with numbered callouts" src="screenshots/06-custom-editor-annotated.jpg"/></div>

<p class="caption">Above: The Custom Input Editor. The middle column has the controls and keys to drag onto the left and right strips.</p>

<ul class="callout-list">
<li><strong>CANCEL / SAVE</strong> - throw away or keep your changes</li>
<li><strong>Message line</strong> - tips about what you've selected, or what went wrong</li>
<li><strong>ADD</strong> - controls and keys to drag onto a strip</li>
<li><strong>Left strip</strong> - your controls on the left</li>
<li><strong>Right strip</strong> - your controls on the right</li>
</ul>

### The middle column, top to bottom

1. **CANCEL** and **SAVE**
2. The message line: a tip (green), or a problem (red)
3. **ADD**
    - **CONTROLS** - D-PAD, JOYSTICK, B0, B1, B0+B1
    - **KEYS** - letters, numbers and symbols, with the **NORMAL / ⇧ SHIFT /
        CTRL** buttons
    - **SPECIAL KEYS** - ESC, RET, SPC, arrows, CTRL, SHIFT and so on
4. **LAYOUT** - tools to tidy a strip (see [Layout Tools](#layout-tools)).
    Scroll down to reach them

### Adding controls and keys

Drag a tile sideways out of the middle column and drop it on the left or right
strip. Changed your mind? Drag it back to the middle and let go.

- A small arrow on a tile (← → ↔) shows that it's already on the left strip,
    the right strip, or both
- There's only one joystick, and one each of B0, B1 and B0+B1. Their tiles
    are greyed out once used
- A key can be on a strip more than once, e.g. <span class="kbd">SPC</span>
    as both FIRE and PAUSE. If you drop a key that's already there, the other
    one flashes and the message line tells you how many there are now

### ⇧ SHIFT and CTRL keys

The buttons above the keys switch what the key tiles add:

<table class="gesture-table">
<tr><th>Button</th><th>Keys offered</th></tr>
<tr><td>NORMAL</td><td>The keyboard's own keys: A-Z, 0-9 and symbols</td></tr>
<tr><td>⇧ SHIFT</td><td>The shifted symbols <span class="kbd">! @ # $ % ^ &amp; * ( ) _ + : " &lt; &gt; ? { } | ~</span>, plus the letters</td></tr>
<tr><td>CTRL</td><td><span class="kbd">^A</span> to <span class="kbd">^Z</span></td></tr>
</table>

A shifted or CTRL key does the whole combination in **one tap**, so you don't
need to hold SHIFT or CTRL. For example, a <span class="kbd">^S</span> key
sends Ctrl-S.

Shifted keys are named after the key you'd shift, so
<span class="kbd">!</span> shows as <span class="kbd">⇧1</span> and
<span class="kbd">?</span> as <span class="kbd">⇧/</span>. These follow the
Apple IIe keyboard; on the Apple II and II Plus a few symbols sit on other
keys, so rename them if you like.

### Keys on a D-pad

Drag a key onto a D-pad and let go over the segment you want: one of the eight
directions or the centre. To clear a segment, tap it.

<div class="tip">If the centre has a key, the game gets that key once each time
you lift your finger off a direction. Lifting off the centre itself doesn't send
it again.<br/>
Why: in some games, pressing a direction key starts your character walking, and
it keeps walking on its own until you press another key. To stand still, you
press the key the game uses for "stop" (the game's instructions say which key
that is). This is because the Apple II keyboard only tells a game when a key is
pressed, never when it's let go, so the game can't tell you've lifted your
finger. Put that stop key in the centre of the D-pad, and your character stops
as soon as you lift your finger, just as you'd expect.<br/>
If your game doesn't need this, leave the centre empty, or turn off
<strong>PRESS ON LIFT</strong> (below). With
<span class="kbd">SPC</span> in the centre, for example, every time you stop
walking the game also gets a space.</div>

### D-pad settings {#dpad-settings}

Tap the **⚙** in the D-pad's top-right corner to choose when its centre key is
pressed. Each D-pad has its own settings, so one strip can have a walking pad
and the other an aiming pad.

<div class="screenshot"><img alt="D-PAD SETTINGS panel: centre key SPC, PRESS ON LIFT off, PRESS WHEN SLIDING IN off, and the note that tapping the middle always presses the centre key. The D-pad on the left strip has a dashed ring around its centre and a green gear; both strips are dimmed while the panel is open" src="screenshots/14-dpad-settings.jpg"/></div>

<p class="caption">Above: D-PAD SETTINGS for the Nox Archaist D-pad, with SPC as its centre key and both settings off, so SPC is pressed only when you tap the middle.</p>

While the panel is open, both strips are dimmed and locked so nothing moves by
accident. Tap **DONE** to go back to editing.

<table>
<tr><th>Setting</th><th>On (the default)</th><th>Off</th></tr>
<tr><td>PRESS ON LIFT</td><td>Letting go presses the centre key once. Great for games with a stop key: your character stops as soon as you lift your finger off a direction</td><td>Letting go does not press the centre key. Lifting your finger just lets go of the direction</td></tr>
<tr><td>PRESS WHEN SLIDING IN</td><td>Sliding into the middle presses the centre key. It's let go when you slide out to a direction</td><td>Sliding into the middle does not press the centre key. While your finger stays in the middle, no key is pressed; slide out to a direction to press that direction's key</td></tr>
</table>

Tapping the middle always presses the centre key. If both of the above
settings are OFF, the centre key is only pressed when you tap it: handy for a
fire key in the middle of an aiming pad, so you never fire by accident while
aiming.

A D-pad with either setting off has a dashed ring around its centre. If the
middle has no key, both settings show **LOCKED**: drag a key onto the centre
first.

<div class="tip">A profile with either setting off needs Pocket6502 0.4.2 or
later. Older versions ask you to update instead of importing it, so the pad
never fires by surprise. Profiles that keep both settings on still import in
older versions.</div>

### Renaming a key

Give a key a clearer name, e.g. **LOOK** instead of **L**. It still sends the
same key.

1. Tap the key on the strip to select it. A green pencil appears in its
    corner
2. Tap the pencil
3. Type up to two lines of up to 8 characters each. The preview shows the key
    at its real size. Tap **⇧** to add the shift arrow, which phone keyboards
    don't have
4. Tap **OK**. **RESET** puts the original name back, and **CANCEL** keeps
    the name as it was

<div class="tip">Short names look best. If a name is too long for its key, it's
shown in smaller letters, and cut off with … if it still doesn't fit. Make the
key wider to fit more.</div>

### Changing controls on a strip

<table class="gesture-table">
<tr><th>Gesture</th><th>Action</th></tr>
<tr><td>Tap</td><td>Select the control (green outline). Tap again to deselect</td></tr>
<tr><td>Drag</td><td>Move it around the strip</td></tr>
<tr><td>Pinch</td><td>Make the selected control bigger or smaller. Keys, touchpads and
  mouse buttons change shape too: pinch across for wider, up and down for taller,
  diagonally for both. Round controls stay round</td></tr>
<tr><td>Drag across the middle</td><td>Move it to the other strip</td></tr>
<tr><td>Drag off into the middle</td><td>Delete it</td></tr>
</table>

### Joystick settings

Tap the gear (⚙) in the middle of a joystick to open **JOYSTICK SETTINGS**:

<table class="gesture-table">
<tr><th>Setting</th><th>What it changes</th></tr>
<tr><td>DEAD ZONE</td><td>How far you must move before the stick reacts</td></tr>
<tr><td>SENSITIVITY</td><td>How far the stick moves for a given finger movement</td></tr>
<tr><td>FEEL</td><td>SNAPPY reacts strongly to small movements; PRECISE gives finer control near the centre; LINEAR is in between</td></tr>
</table>

Tap **DONE** to go back.

### Touchpad settings

On the Apple IIgs, tap the gear (⚙) in a touchpad's corner to open **TOUCHPAD
SETTINGS**. Each touchpad keeps its own; the gear turns green once they're
changed. The Apple's screen, as a touchpad, always moves the same way.

<table class="gesture-table">
<tr><th>Setting</th><th>What it changes</th></tr>
<tr><td>SENSITIVITY</td><td>How far the pointer moves for a slow finger (×0.5 to ×3)</td></tr>
<tr><td>ACCELERATION</td><td>How much further a fast swipe throws the pointer, up to ×5. OFF moves it 1:1 with your finger however fast you go</td></tr>
</table>

<div class="screenshot"><img alt="TOUCHPAD SETTINGS in the editor of the Mouse profile: SENSITIVITY at ×1.0 and ACCELERATION at ×3.0, the note under them, and DONE. The TOUCHPAD strip on the left has its gear in the corner" src="screenshots/44-touchpad-settings.jpg"/></div>

<p class="caption">Above: <strong>TOUCHPAD SETTINGS</strong> for the Mouse profile's
touchpad, still at the defaults.</p>

### Setting a controller's buttons {#controller-buttons}

Switch the editor to **CONTROLLER**. The strips turn into the controller: L2,
L1, the D-pad, the left stick, SELECT and L3 on the left; R2, R1, the A / B /
X / Y buttons, the right stick, START and R3 on the right. It works without a
controller connected, so you can set up a handheld's buttons on your phone and
share the profile.

<div class="screenshot"><img alt="The editor switched to CONTROLLER, with NO CONTROLLER CONNECTED - YOU CAN STILL SET ITS BUTTONS. Left: L2, L1, the D-pad set to KEYBOARD, the left stick set to JOYSTICK with its gear, L3 and SELECT ESC. Right: R2, R1, Y, X, B as B1, A as B0, the right stick, START RET and R3. In the middle, L STICK: WHAT IT DOES with JOYSTICK chosen, KEYBOARD and NOTHING, then DEAD ZONE at 15%, SENSITIVITY ×1.0 and FEEL LINEAR" src="screenshots/33-controller-editor.jpg"/></div>

<p class="caption">Above: the left stick's settings, opened with its gear. It drives the Apple joystick, so the D-pad can't.</p>

- **A button:** drag a key, B0, B1 or B0+B1 onto it, or select the button
    and tap the tile. Drag it back to the middle to clear it. Pressing a real
    button on the controller selects it
- **The D-pad and sticks:** tap the gear (⚙) to choose **JOYSTICK**,
    **KEYBOARD** or **NOTHING**. Only one of them can be the joystick. With
    KEYBOARD, drag keys onto its arrows; tap an arrow to clear it. B0, B1 and
    B0+B1 go on buttons only
- A small arrow on a tile (← → ↔) shows that it's already on the
    controller's left side, right side, or both
- If something can't go where you dropped it, nothing changes and the
    message line says why in red
- **Two controllers:** only one drives the Apple joystick. With JOYSTICK
    chosen, pick it under **WHICH CONTROLLER**
- **USE DEFAULT** goes back to the built-in Gamepad profile's buttons

## Example: Nox Archaist {#example-nox}

*Nox Archaist* is a modern Apple II role-playing game that uses almost the
whole keyboard. A custom profile can put all its commands on the two strips,
named so you don't need the manual. This layout comes with the app as the
built-in **Nox Archaist** profile (see [Built-in game
profiles](#builtin-profiles)).

<div class="screenshot"><img alt="Nox Archaist with a custom profile: named command keys like LOOK, TALK and SRCH on the right strip, number keys and a D-pad on the left" src="screenshots/10-nox-archaist.jpg"/></div>

<p class="caption">Above: <strong>Nox Archaist</strong> with its custom profile: named command keys on the right strip, number keys and a D-pad on the left.</p>

### What's on each strip

<table class="gesture-table">
<tr><th>Where</th><th>Keys</th></tr>
<tr><td>Left, top</td><td><span class="kbd">ESC</span> <span class="kbd">ATK</span> <span class="kbd">CAST</span> <span class="kbd">RET</span>: attack and cast are one tap away</td></tr>
<tr><td>Left, middle</td><td><span class="kbd">0</span>-<span class="kbd">9</span>, <span class="kbd">Y</span> <span class="kbd">N</span> for menus and yes/no questions, then <span class="kbd">TAB</span> <span class="kbd">FIRE</span> <span class="kbd">+</span> <span class="kbd">-</span></td></tr>
<tr><td>Left, bottom</td><td>A D-pad: the arrows walk, and tapping the centre is <span class="kbd">SPC</span> to pass a turn. Both <a href="#dpad-settings">D-pad settings</a> are off, so letting go of a direction doesn't pass a turn by accident</td></tr>
<tr><td>Right, top</td><td><span class="kbd">⇧1</span>-<span class="kbd">⇧6</span> choose a party member, <span class="kbd">⇧0</span> and <span class="kbd">⇧8</span> for the game's other Shift commands</td></tr>
<tr><td>Right, middle</td><td>The commands, by name: <span class="kbd">BRD</span> <span class="kbd">DIG</span> <span class="kbd">GET</span> <span class="kbd">HIDE</span> <span class="kbd">JUMP</span> <span class="kbd">LOOK</span> <span class="kbd">OPEN</span> <span class="kbd">SRCH</span> <span class="kbd">TALK</span> <span class="kbd">WAIT</span> <span class="kbd">EXIT</span> <span class="kbd">SAVE</span> <span class="kbd">USE</span> …</td></tr>
<tr><td>Right, bottom</td><td><span class="kbd">QLOG</span> (quest log), <span class="kbd">HELP</span>, and spare <span class="kbd">ESC</span> <span class="kbd">SPC</span> <span class="kbd">RET</span></td></tr>
</table>

### How it's made

Everything here uses features from the sections above:

- **Renamed keys:** <span class="kbd">LOOK</span> is the
    <span class="kbd">L</span> key renamed, so it still sends L. Same for
    <span class="kbd">ATK</span> (A), <span class="kbd">SRCH</span> (S),
    <span class="kbd">QLOG</span> (/) and the rest. See [Renaming a
    key](#custom-input-editor)
- **⇧ SHIFT keys:** <span class="kbd">⇧1</span> is the
    <span class="kbd">!</span> key from ⇧ SHIFT, which comes named ⇧1. One tap
    sends Shift-1, with no need to hold SHIFT
- **Keys on a D-pad:** arrow keys on the four directions and SPC in the
    centre, with PRESS ON LIFT and PRESS WHEN SLIDING IN off
- **Both strips:** movement and fighting on the left, the rest on the right,
    so both thumbs share the work

<div class="tip">Play Nox Archaist on the <strong>IIe Enhanced</strong> model (the
default), and make the profile on the APPLE IIe tab. The game needs the
memory of a 128K Apple IIe.</div>

<div class="tip">Made a good layout? SHARE sends it as a
<span class="kbd">.pocket6502profile</span> file, so a friend gets the same keys
with one tap. See <a href="#profiles">Custom Profiles</a>.</div>

## Layout Tools (Arrange &amp; Move) {#layout-tools}

Scroll to the bottom of the middle column for **LAYOUT**. These tools work on
one strip at a time.

### Choosing the strip

Tap **← LEFT** or **RIGHT →**. The highlighted one is the strip the tools
change.

### ARRANGE

Tidies the chosen strip automatically: keys and fire buttons are made the same
size and lined up in rows, and the D-pad and joystick each get a row of their
own. If everything won't fit, you'll see "Not enough space to auto-arrange".

### MOVE

Moves several controls together.

<div class="screenshot"><img alt="Move mode - picked controls pulse, the others are faded" src="screenshots/07-move-mode.jpg"/></div>

<p class="caption">Above: MOVE on the right strip. The picked controls pulse; the others are faded.</p>

1. Tap **MOVE**. Every control on the strip is picked, and they pulse
2. Tap controls to leave them out (they fade) or put them back. Or use
    **SELECT ALL** and **SELECT NONE**
3. Drag any picked control. All the picked controls move together
4. Tap **DONE** when you've finished

Choosing the other strip also ends MOVE.
