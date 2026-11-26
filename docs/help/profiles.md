## Custom Profiles {#profiles}

A profile is one set of custom controls. Many people make one profile for
each game.

To open the profile manager, tap <span class="kbd">INPUT</span>, then
**PROFILES**.

<div class="screenshot"><img alt="The profile manager on the APPLE IIe tab. Callout 1 is above the row of tabs (APPLE II, APPLE IIe, APPLE IIgs, C64, ATARI and AMIGA). Callout 2 is next to the line COMPATIBLE WITH CURRENT MODEL. Callout 3 is on the list, which shows MY PROFILES: wasteland first, lit up bright green and marked ACTIVE at its right end, then Choplifter Copy, Joystick and New Profile. Callout 4 is above SHARE and IMPORT in the row of buttons at the bottom. Callout 5 is next to FIND, top right" src="screenshots/11-profiles-annotated.jpg"/></div>

<p class="caption">Above: The profile manager on the APPLE IIe tab.</p>

<ul class="callout-list">
<li><strong>The tabs</strong> - one tab for each keyboard</li>
<li><strong>The line under the tabs</strong> - says if this tab's profiles work with the model you're running</li>
<li><strong>The list</strong> - your own profiles under <strong>MY PROFILES</strong>, then the <a href="#builtin-profiles">built-in profiles</a> under <strong>BUILT-IN</strong></li>
<li><strong>The buttons</strong> - they act on the selected profile (see the table below)</li>
<li><strong>FIND</strong> - search the profiles by name</li>
</ul>

### The tabs

Profiles are kept separately for each keyboard. Each keyboard has its own tab
(1). A machine whose models have different keyboards has a tab for each of
them.

You can only use the profiles on the tab that matches the model you're
running. On any other tab, the line under the tabs (2) turns amber. It says
the model selected in <span class="kbd">SYS</span> → **MODEL** isn't
compatible, and that you need to select a compatible one to use them.

### The list

The list (3) shows **MY PROFILES** first, then **BUILT-IN**. When you scroll,
each heading stays at the top of the list until its profiles have gone by.

- Tap a profile to select it. The selected profile is lit up, and the
    buttons act on that profile.
- The profile in use has **ACTIVE** at its right end. It's always shown
    first in its part of the list.

### The buttons

The buttons are along the bottom (4), and **FIND** is at the top right (5).

<table class="gesture-table">
<tr><th>Button</th><th>What it does</th></tr>
<tr><td>USE</td><td>Plays with the selected profile</td></tr>
<tr><td>EDIT</td><td>Puts the selected profile in use and opens it in the <a href="#custom-input-editor">editor</a>. For a built-in profile, it offers to make a copy for you to edit</td></tr>
<tr><td>NEW</td><td>Makes a new profile and opens it in the editor</td></tr>
<tr><td>DUPLICATE</td><td>Copies the selected profile under a new name</td></tr>
<tr><td>RENAME</td><td>Changes the selected profile's name. Not for built-in profiles</td></tr>
<tr><td>DELETE</td><td>Deletes the selected profile, after asking you. If it's the ACTIVE one, the question says that custom controls stay off until you choose another profile. Not for built-in profiles</td></tr>
<tr><td>SHARE</td><td>Sends the profile as a <span class="kbd">.pocket6502profile</span> file, for example by WhatsApp or email</td></tr>
<tr><td>IMPORT</td><td>Adds a profile from a file</td></tr>
<tr><td>FIND</td><td><a href="library.md#find">Searches</a> the profiles by name. The list changes as you type</td></tr>
</table>

### Getting a profile from someone else

1. Open the <span class="kbd">.pocket6502profile</span> file they sent you,
    from WhatsApp or your Files app.
2. Choose Pocket6502.

The profile is imported straight away.

<div class="warn">A profile belongs to one keyboard. To import it with
IMPORT, open the tab for that keyboard first. It can't be imported on another
keyboard's tab.</div>

A profile can have a key that your machine hasn't got. This can happen with a
profile made on another model. The profile is still imported:

- The other keys work. The missing key does nothing.
- The **IMPORT PROFILE** message tells you how many keys are not valid.
- It also tells you how many key names were shortened to fit. A key's name
    can be up to 2 lines of 8 characters.
- In the editor, each key that isn't valid has a red outline. A D-pad gets
    a red outline if any of its keys isn't valid. Select the key to see why.
- To remove a key that isn't valid, drag it off the strip into the middle.
    For a key on a D-pad, tap it.

### Built-in game profiles {#builtin-profiles}

Pocket6502 comes with ready-made controls for some games. They're in the list
under **BUILT-IN**, and each one has a **BUILT-IN** tag.

- The first one is **Gamepad**. This is the profile you start with. It has
    the controller buttons listed in [Controller](input.md#controller), and
    nothing on the strips.
- After Gamepad come the games, then controls for the machine's devices.
    Your machine's help page lists them.

To use one, select it and tap **USE**.

You can't change, rename or delete a built-in profile. That way it always
stays as it came with the app, and app updates can improve it.

To change a built-in profile, make your own copy:

1. Select it and tap **DUPLICATE**. Or tap **EDIT** and choose **MAKE A
    COPY**.
2. Give your copy a name. It goes under **MY PROFILES** and opens in the
    [editor](#custom-input-editor).

<div class="tip">App updates never change your copy. The built-in profile
stays in the list too, so you can go back to it any time.</div>

Your own profile can't have the same name as a built-in one. So the app
suggests a name such as **Lode Runner Copy**.

## Custom Input Editor {#custom-input-editor}

In the editor you build your own controls for a game.

To open it:

1. Tap <span class="kbd">INPUT</span>, then **PROFILES**.
2. Select a profile.
3. Tap **EDIT**.

<div class="screenshot"><img alt="The Custom Input Editor. Callout 1 is on CANCEL, next to SAVE, at the top of the middle column. Callout 2 is on the switch below them, TOUCHSCREEN and CONTROLLER. Callout 3 is on the empty message line under the switch. Callout 4 is next to ADD, with the CONTROLS, PADDLES and KEYS tiles under it. Callout 5 is on the left strip, above its D-pad, under a block of number keys. Callout 6 is at the bottom of the right strip of letter keys" src="screenshots/06-custom-editor-annotated.jpg"/></div>

<p class="caption">Above: The Custom Input Editor. The middle column has the tiles you drag onto the two strips.</p>

<ul class="callout-list">
<li><strong>CANCEL / SAVE</strong> - CANCEL throws away your changes. SAVE keeps them</li>
<li><strong>TOUCHSCREEN | CONTROLLER</strong> - switches between the on-screen controls and a <a href="#controller-buttons">game controller's buttons</a></li>
<li><strong>The message line</strong> - a tip in green, or a problem in red. It's empty here</li>
<li><strong>ADD</strong> - the tiles you can drag onto a strip</li>
<li><strong>The left strip</strong> - your controls on the left of the screen</li>
<li><strong>The right strip</strong> - your controls on the right of the screen</li>
</ul>

### The middle column, top to bottom

1. **CANCEL** and **SAVE** (1).
2. The switch, **TOUCHSCREEN | CONTROLLER** (2).
3. The message line (3).
4. **ADD** (4), with these groups of tiles:
    - **CONTROLS** - D-PAD, JOYSTICK and the joystick's fire buttons.
    - The machine's other devices, such as a mouse or paddles, if it has
        them. Your machine's help page says which.
    - **KEYS** - letters, numbers and symbols, with the buttons **NORMAL**,
        **⇧ SHIFT** and **CTRL**.
    - **SPECIAL KEYS** - ESC, RET, SPC, the arrows, CTRL, SHIFT and so on.
5. **LAYOUT** - tools to tidy a strip. Scroll down to reach them. See
    [Layout Tools](#layout-tools).

### Adding controls and keys

1. Drag a tile sideways out of the middle column.
2. Drop it on the left or right strip.

Changed your mind? Drag the control back to the middle and let go.

- A small arrow on a tile shows that it's already on a strip. **←** means
    the left strip, **→** the right strip, and **↔** both.
- There's only one joystick, and one of each fire button. Once you've placed
    one, its tile is greyed out.
- A key can be on a strip more than once. For example,
    <span class="kbd">SPC</span> can be both FIRE and PAUSE. If you drop a key
    that's already there, the other copy flashes. The message line tells you
    how many there are now.

### ⇧ SHIFT and CTRL keys

The three buttons above the keys change which keys the tiles add:

<table class="gesture-table">
<tr><th>Button</th><th>Keys offered</th></tr>
<tr><td>NORMAL</td><td>The keyboard's own keys: A-Z, 0-9 and symbols</td></tr>
<tr><td>⇧ SHIFT</td><td>The shifted symbols on the machine's keyboard, such as <span class="kbd">! " #</span>, and the letters</td></tr>
<tr><td>CTRL</td><td><span class="kbd">^A</span> to <span class="kbd">^Z</span></td></tr>
</table>

A shifted key or a CTRL key types the whole combination in **one tap**. You
don't need to hold SHIFT or CTRL. For example, a
<span class="kbd">^S</span> key types Ctrl-S.

A shifted key is named after the key you would shift on the machine's
keyboard. So <span class="kbd">!</span> shows as
<span class="kbd">⇧1</span>, and <span class="kbd">?</span> shows as
<span class="kbd">⇧/</span>. You can rename them.

### Keys on a D-pad

A D-pad has nine parts: the eight directions and the centre.

- To put a key on one part, drag the key onto the D-pad. Let go over the
    part you want.
- To clear a part, tap it.

<div class="tip">If the centre has a key, the game gets that key once each
time you lift your finger off a direction. Lifting your finger off the centre
itself doesn't send it again.<br/>
Why this helps: in some games, you press a direction key and your character
starts walking. It keeps walking until you press another key. To stand still,
you press the game's "stop" key. The game's instructions say which key that
is. This happens because some machines' keyboards only tell a game when a key
is pressed, never when it's let go. Put the stop key in the centre of the
D-pad. Then your character stops as soon as you lift your finger.<br/>
If your game doesn't work like this, leave the centre empty, or turn off
<strong>PRESS ON LIFT</strong> (see below). Otherwise the game gets the centre
key every time you stop. For example, with <span class="kbd">SPC</span> in
the centre, the game gets a space each time you stop walking.</div>

### D-pad settings {#dpad-settings}

These settings choose when the D-pad's centre key is pressed. Each D-pad has
its own settings. So one strip can have a D-pad for walking, and the other a
D-pad for aiming.

1. Tap the **⚙** at the top right of the D-pad (1). The **D-PAD SETTINGS**
    panel opens.
2. Turn the settings on or off with their switches (3).
3. Tap **DONE** (4) to go back to editing.

<div class="screenshot"><img alt="The D-PAD SETTINGS panel, with the D-pad on the left strip. Callout 1 is next to the D-pad's gear. Callout 2 is next to the line CENTRE KEY: SPC. Callout 3 is next to the two switches for PRESS ON LIFT and PRESS WHEN SLIDING IN, both OFF. Callout 4 is next to DONE. Callout 5 is next to the dashed ring around the D-pad's centre, which shows SPC. Both strips are dimmed" src="screenshots/14-dpad-settings-annotated.jpg"/></div>

<p class="caption">Above: D-PAD SETTINGS for a D-pad with SPC in its centre. Both settings are off, so SPC is pressed only when you tap the middle.</p>

<ul class="callout-list">
<li><strong>The gear</strong> - opens this panel</li>
<li><strong>CENTRE KEY</strong> - the key in the D-pad's centre. Here it's SPC</li>
<li><strong>The switches</strong> - PRESS ON LIFT and PRESS WHEN SLIDING IN. Both are OFF here</li>
<li><strong>DONE</strong> - closes the panel</li>
<li><strong>The dashed ring</strong> - shows that at least one of the settings is off</li>
</ul>

While the panel is open, both strips are dimmed and locked. This stops
anything from moving by accident.

The two settings are:

<table>
<tr><th>Setting</th><th>On (the default)</th><th>Off</th></tr>
<tr><td>PRESS ON LIFT</td><td>When you lift your finger, the centre key is pressed once. This is good for games with a stop key. Your character stops as soon as you lift your finger off a direction</td><td>When you lift your finger, the centre key is not pressed. The direction is let go, and that's all</td></tr>
<tr><td>PRESS WHEN SLIDING IN</td><td>When you slide your finger into the middle, the centre key is pressed. It's let go when you slide out to a direction</td><td>When you slide your finger into the middle, the centre key is not pressed. No key is pressed while your finger stays in the middle. Slide out to a direction to press that direction's key</td></tr>
</table>

Tapping the middle always presses the centre key. If both settings are off,
tapping is the only way to press it. This is handy on an aiming D-pad with a
fire key in the middle. You never fire by accident while you aim.

Good to know:

- When either setting is off, the D-pad has a dashed ring around its centre
    (5).
- If the centre has no key, both settings show **LOCKED**. Drag a key onto
    the centre first.
- A profile with either setting off needs Pocket6502 0.4.2 or later. Older
    versions ask you to update instead of importing it. That way the D-pad
    never presses a key you don't expect. Profiles with both settings on
    still import in older versions.

### Renaming a key

You can give a key a clearer name, such as **LOOK** instead of **L**. It
still types the same key.

1. Tap the key on the strip to select it. A green pencil appears in its
    corner.
2. Tap the pencil.
3. Type the new name. It can be up to two lines of up to 8 characters each.
    The preview shows the key at its real size. Phone keyboards have no
    shift arrow, so tap **⇧** to add one.
4. Tap **OK**.

In the same window, **RESET** puts the original name back. **CANCEL** keeps
the name as it was.

<div class="tip">Short names look best. If a name is too long for its key, it
shows in smaller letters. If it still doesn't fit, it's cut off with ….
Make the key wider to fit more.</div>

### Changing controls on a strip

<table class="gesture-table">
<tr><th>Gesture</th><th>What it does</th></tr>
<tr><td>Tap</td><td>Selects the control. It gets a green outline. Tap it again to deselect it</td></tr>
<tr><td>Drag</td><td>Moves the control around the strip</td></tr>
<tr><td>Pinch</td><td>Makes the selected control bigger or smaller. Keys, touchpads and
  mouse buttons can change shape too. Pinch from side to side to make them wider,
  up and down to make them taller, or diagonally for both. Round controls stay round</td></tr>
<tr><td>Drag across the middle</td><td>Moves the control to the other strip</td></tr>
<tr><td>Drag off into the middle</td><td>Deletes the control</td></tr>
</table>

### Joystick settings {#joystick-settings}

1. Tap the gear (⚙) in the middle of a joystick. **JOYSTICK SETTINGS** opens.
2. Change the settings.
3. Tap **DONE** to go back.

<table class="gesture-table">
<tr><th>Setting</th><th>What it changes</th></tr>
<tr><td>DEAD ZONE</td><td>How far you must move your finger before the stick reacts</td></tr>
<tr><td>SENSITIVITY</td><td>How far the stick moves when you move your finger</td></tr>
<tr><td>FEEL</td><td>How the stick responds. <strong>SNAPPY</strong> reacts strongly to small movements. <strong>PRECISE</strong> gives finer control near the centre. <strong>LINEAR</strong> is in between</td></tr>
</table>

- Each joystick has its own settings.
- The gear turns green once you've changed them.
- On a digital joystick, only DEAD ZONE matters. A digital joystick only
    tells the game which direction you push, not how far.

### Touchpad settings

On a machine with a mouse, each touchpad has its own settings.

1. Tap the gear (⚙) in the touchpad's corner (1). **TOUCHPAD SETTINGS** opens.
2. Drag the sliders to change the settings.
3. Tap **DONE** (4) to go back.

<div class="screenshot"><img alt="TOUCHPAD SETTINGS in the editor of the Mouse profile. Callout 1 is under the gear in the top corner of the TOUCHPAD strip on the left. Callout 2 is next to SENSITIVITY, whose slider is at ×1.0. Callout 3 is next to ACCELERATION, whose slider is at ×3.0. Callout 4 is next to DONE. The right strip has a MOUSE BUTTON" src="screenshots/44-touchpad-settings-annotated.jpg"/></div>

<p class="caption">Above: TOUCHPAD SETTINGS for the Mouse profile's touchpad, still at the defaults.</p>

<ul class="callout-list">
<li><strong>The gear</strong> - opens this panel</li>
<li><strong>SENSITIVITY</strong> - how far the pointer moves when your finger moves slowly</li>
<li><strong>ACCELERATION</strong> - how much further the pointer goes when you swipe fast</li>
<li><strong>DONE</strong> - closes the panel</li>
</ul>

<table class="gesture-table">
<tr><th>Setting</th><th>What it changes</th></tr>
<tr><td>SENSITIVITY</td><td>How far the pointer moves when your finger moves slowly. From ×0.5 to ×3</td></tr>
<tr><td>ACCELERATION</td><td>How much further a fast swipe moves the pointer, up to ×5. With <strong>OFF</strong>, the pointer moves exactly as far as your finger, however fast you go</td></tr>
</table>

- The gear turns green once you've changed the settings.
- When you use the machine's screen as a touchpad, it always moves the same
    way. These settings don't change it.

### Fire button settings {#fire-settings}

Each fire button has its own settings.

1. Tap the gear (⚙) in the middle of a fire button (1). **FIRE SETTINGS**
    opens.
2. Turn **TURBO** on or off (2), and set its **RATE** (3).
3. Tap **DONE** (4) to go back.

<div class="screenshot"><img alt="FIRE SETTINGS in the editor of the C64's Joystick profile. Callout 1 is next to the FIRE button on the right strip, which has a gear in its middle. Callout 2 is next to the TURBO switch, set to ON. Callout 3 is next to RATE, whose slider is at 10/S. Callout 4 is next to DONE" src="screenshots/45-fire-settings-annotated.jpg"/></div>

<p class="caption">Above: TURBO is on for the Joystick profile's FIRE button, at 10 presses a second.</p>

<ul class="callout-list">
<li><strong>The gear</strong> - in the middle of the fire button. It opens this panel</li>
<li><strong>TURBO</strong> - rapid fire while you hold the button</li>
<li><strong>RATE</strong> - how many presses a second turbo makes</li>
<li><strong>DONE</strong> - closes the panel</li>
</ul>

<table class="gesture-table">
<tr><th>Setting</th><th>What it changes</th></tr>
<tr><td>TURBO</td><td><strong>OFF</strong> (the default): fire is held down for as long as you hold the button.<br/><strong>ON</strong>: the button fires again and again while you hold it, like a turbo joystick. This helps in shooting games that need a new press for every shot</td></tr>
<tr><td>RATE</td><td>Only with turbo on. How many presses a second, from 5 to 15. It starts at 10. Some games miss presses that come too fast. If the shots stop coming, turn the rate down</td></tr>
</table>

- The gear turns green once turbo is on.
- The rate stays the same at any [SPEED](system.md).
- You can place two fire buttons, one with turbo and one without. This helps
    in games where holding fire down also matters.
- A profile with a turbo button needs this version of the app or a newer
    one.

### Setting a controller's buttons {#controller-buttons}

You can also choose what each button on a game controller does.

Switch the editor to **CONTROLLER** (1). The strips now show the controller:

- **The left strip** - L2, L1, the D-pad, the left stick, SELECT and L3.
- **The right strip** - R2, R1, the A, B, X and Y buttons, the right stick,
    START and R3.

This works without a controller connected. The message line (2) says so. You
can set up a handheld's buttons on your phone and share the profile.

<div class="screenshot"><img alt="The editor switched to CONTROLLER. Callout 1 is on the CONTROLLER switch. Callout 2 is next to the line NO CONTROLLER CONNECTED - YOU CAN STILL SET ITS BUTTONS. Callout 3 is next to the D-pad on the left strip, set to KEYBOARD. Callout 4 is next to the left stick, set to JOYSTICK, below its gear. Callout 5 is next to L STICK: WHAT IT DOES, above the choices JOYSTICK (chosen), KEYBOARD and NOTHING. Callout 6 is next to DEAD ZONE, above the sliders for DEAD ZONE at 15%, SENSITIVITY at ×1.0 and FEEL at LINEAR. Callout 7 is next to the A button on the right strip, set to B0" src="screenshots/33-controller-editor-annotated.jpg"/></div>

<p class="caption">Above: The left stick's settings, opened with its gear. The left stick moves the machine's joystick, so the D-pad is set to KEYBOARD.</p>

<ul class="callout-list">
<li><strong>CONTROLLER</strong> - shows the controller's buttons on the strips</li>
<li><strong>The message line</strong> - here it says that no controller is connected</li>
<li><strong>The D-pad</strong> - set to KEYBOARD. The word next to its gear says what it does</li>
<li><strong>The left stick</strong> - set to JOYSTICK. Its gear opened the settings in the middle</li>
<li><strong>What it does</strong> - choose JOYSTICK, KEYBOARD or NOTHING</li>
<li><strong>The stick's settings</strong> - DEAD ZONE, SENSITIVITY and FEEL, as for a <a href="#joystick-settings">joystick</a></li>
<li><strong>A button</strong> - A is set to the joystick's fire button B0</li>
</ul>

**The buttons:**

- To set a button, drag a key or a fire button onto it. Or select the
    button and tap the tile.
- To clear a button, drag it back to the middle.
- Pressing a real button on the controller selects that button in the
    editor.

**The D-pad and the sticks:**

1. Tap the gear (⚙) next to the D-pad or a stick.
2. Choose **JOYSTICK**, **KEYBOARD** or **NOTHING**.
3. With KEYBOARD, drag keys onto its arrows. To clear an arrow, tap it.

- On the Apple II, only one of the D-pad and the sticks can be the joystick.
    That's because the Apple II's joystick is analogue. On the C64 and the
    Atari, any of them can be the joystick.
- Fire buttons can only go on buttons, not on the D-pad or a stick.

**Good to know:**

- A small arrow on a tile shows that it's already on the controller. **←**
    means the left side, **→** the right side, and **↔** both.
- If you drop something where it can't go, nothing changes. The message
    line says why, in red.
- **Two controllers:** only one of them can move the machine's joystick.
    With JOYSTICK chosen, pick that controller under **WHICH CONTROLLER**.
- **USE DEFAULT** puts back the buttons of the machine's built-in Gamepad
    profile.

## Layout Tools (Arrange &amp; Move) {#layout-tools}

The layout tools are at the bottom of the middle column, under **LAYOUT**.
Scroll down to reach them. They work on one strip at a time.

<div class="screenshot"><img alt="The bottom of the editor's middle column during MOVE on the right strip. Callout 1 is under LAYOUT, above the buttons LEFT and RIGHT, with RIGHT lit. Callout 2 is on ARRANGE, which is grey. Callout 3 is on DONE. Callout 4 is at the bottom of the right strip, whose controls are all picked" src="screenshots/07-move-mode-annotated.jpg"/></div>

<p class="caption">Above: MOVE on the right strip. Every control on the right strip is picked, and the strip shows MOVE at its top.</p>

<ul class="callout-list">
<li><strong>← LEFT / RIGHT →</strong> - chooses the strip the tools change. The lit one is chosen</li>
<li><strong>ARRANGE</strong> - tidies the chosen strip. It's grey while MOVE is on</li>
<li><strong>DONE</strong> - shown in place of MOVE while you move controls. Tap it when you've finished</li>
<li><strong>The picked controls</strong> - the controls that move together</li>
</ul>

### Choosing the strip

Tap **← LEFT** or **RIGHT →** (1). The lit button shows which strip the tools
change.

### ARRANGE

**ARRANGE** (2) tidies the chosen strip for you:

- Keys and fire buttons are made the same size and lined up in rows.
- The D-pad and the joystick each get a row of their own.

If everything doesn't fit, you'll see "Not enough space to auto-arrange".

### MOVE

**MOVE** moves several controls together.

1. Tap **MOVE**. Every control on the strip is picked, and they pulse. The
    strip shows **MOVE** at its top, and the MOVE button becomes **DONE**.
2. Tap a control to leave it out. It fades. Tap it again to put it back. You
    can also use **SELECT ALL** and **SELECT NONE**, under DONE. They're only
    there while MOVE is on.
3. Drag any picked control. All the picked controls move together.
4. Tap **DONE** (3) when you've finished.

Choosing the other strip also ends MOVE.
