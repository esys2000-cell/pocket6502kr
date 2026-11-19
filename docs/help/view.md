Tap <span class="kbd">VIEW</span> on the toolbar:

<table class="gesture-table">
<tr><th>Item</th><th>What it does</th></tr>
<tr><td>VIEWPORT</td><td>Shows <strong>LOCKED</strong> or <strong>EDIT</strong>. Tap to unlock the machine's screen so you can resize it. Greyed out while the Full keyboard's keys are showing, where it shows <strong>FULL</strong>: the machine's screen is as big as it can be under the keys. Hide the keys with the keyboard button to resize it</td></tr>
<tr><td>MAX VIEWPORT</td><td>Makes the machine's screen as big as possible. Greyed out while the Full keyboard's keys are showing</td></tr>
<tr><td>VIDEO &gt;</td><td>On a machine with a choice of colours: the kind of monitor it's plugged into, such as a colour TV or a green screen, or the colours it shows. Each machine keeps its own choice. Your machine's page lists them</td></tr>
<tr><td>BORDER</td><td>On a machine with a border round its screen: <strong>SHOW</strong> (the default) or
  <strong>HIDE</strong>. HIDE leaves it out, so what the program shows fills the
  machine's screen. Tap to switch; the change shows at once</td></tr>
<tr><td>SHADER &gt;</td><td>A screen effect drawn on top of the video mode, like a
  curved CRT or scanlines. Shows the effect that's on, e.g. <strong>OFF</strong> or
  <strong>CRT</strong> - see <a href="#shaders">Shaders</a></td></tr>
</table>

### Resizing the machine's screen

1. Tap <span class="kbd">VIEW</span> → **VIEWPORT**. An amber border appears
    around the machine's screen and the game pauses
2. Pinch the machine's screen to make it bigger or smaller
3. **FIT** (top right of the machine's screen) makes it full size again
4. Tap the open padlock next to FIT, or **VIEWPORT** again, to lock it. The
    game carries on

## Shaders {#shaders}

A shader is a screen effect that changes how the machine's screen looks on your
phone - for example, bending it like the glass of an old TV, or adding the
thin dark lines you'd see between the rows of a real monitor. Your phone's
graphics chip draws it, so it doesn't slow the emulator down.

<div class="screenshot"><img alt="Ultima V's title screen with the CURVED CRT shader: the machine's screen bulges outward like the glass of an old TV, with rounded corners and black around the curved edges" src="screenshots/12-shader-curved-ultima.jpg"/></div>

<p class="caption">Above: Ultima V with <strong>CURVED CRT</strong>. The centre stays the same size;
the edges curve away, leaving black around the rounded corners.</p>

### Shaders and video modes

**VIDEO** and **SHADER** do different jobs, and you can use any shader with
any video mode:

- **VIDEO** chooses the colours: the kind of monitor the machine is plugged
    into (colour TV, green screen, amber, and so on), on a machine that has
    the choice.
- **SHADER** changes the shape and texture of the screen, using whatever
    colours VIDEO produced.

For example, **GREEN** with **FULL CRT** looks like an old curved green-screen
monitor, and **TV** with **SCANLINES** looks like a flat colour TV.

<div class="tip">Only one shader is on at a time. The splash picture before a game
starts is always shown flat.</div>

### The shaders

<table class="gesture-table">
<tr><th>Shader</th><th>What it looks like</th><th>Settings</th></tr>
<tr><td>OFF</td><td>The machine's screen as it comes from the machine, slightly smoothed
  when it's scaled to your screen. This is the default</td><td>None</td></tr>
<tr><td>SHARP</td><td>Crisp, square pixels at any display size, with no blur.
  Good for reading text, e.g. in text adventures or 80-column
  programs</td><td>None</td></tr>
<tr><td>SCANLINES</td><td>Thin dark lines between the machine's rows, on a
  flat screen, like a real monitor up close</td><td>DARKNESS</td></tr>
<tr><td>LCD</td><td>A faint grid around each of the machine's pixels, like the screen of a
  handheld game console</td><td>GRID</td></tr>
<tr><td>CURVED CRT</td><td>The machine's screen bulges outward like the glass of an old
  TV, with rounded corners</td><td>CURVE</td></tr>
<tr><td>FULL CRT</td><td>CURVED CRT plus scanlines, with the edges of the screen
  slightly darker: the complete old-monitor look</td><td>CURVE, SCANLINES</td></tr>
</table>

Next to SHADER, the VIEW menu shows a short name for the shader that's on:
**OFF**, **SHARP**, **SCAN**, **LCD**, **CURVED** or **CRT**.

### Choosing a shader

1. Tap <span class="kbd">VIEW</span> → **SHADER**. The shader that's on is
    marked **ACTIVE**
2. Tap a shader to turn it on. You see the change straight away, behind the
    menu
3. **OFF** and **SHARP** have no settings, so they just turn on. The others
    have a **>** and open their settings page, where you can adjust them
4. Tap **&lt; SHADER** or **&lt; VIEW** to go back, or tap outside the menu
    to close it. The game carries on

### Adjusting a shader

Drag a slider to change the effect. The machine's screen behind the menu changes
as you drag, so you can see what you're getting. **RESET TO DEFAULTS** puts
that shader's sliders back where they started.

<table class="gesture-table">
<tr><th>Slider</th><th>What it changes</th><th>Starts at</th></tr>
<tr><td>CURVE</td><td>How much the screen bulges. At 0% the screen is flat; at 100%
  it's strongly curved. The rounded corners grow with the curve</td><td>40%</td></tr>
<tr><td>DARKNESS / SCANLINES</td><td>How dark the lines between rows are. At 0%
  there are no lines</td><td>50%</td></tr>
<tr><td>GRID</td><td>How dark the grid between pixels is. At 0% there's no
  grid</td><td>50%</td></tr>
</table>

<div class="tip">The sliders are limited to values that still look good, so even
100% won't turn the machine's screen into a fishbowl or make the screen go black between
lines.</div>

<div class="screenshot"><img alt="Boulder Dash's title screen with the CURVED CRT shader at the default CURVE of 40%: the logo, its frame and the credits under it bend with the curved screen" src="screenshots/13-shader-curved-boulder-dash.jpg"/></div>

<p class="caption">Above: Boulder Dash's title screen with <strong>CURVED CRT</strong> at the starting CURVE of 40%.
The logo and the lines of text under it bend with the screen, but everything stays readable.</p>

### What's remembered

- **The shader you chose and its slider settings** are kept when you close
    and reopen the app.
- Each shader keeps its own settings. FULL CRT's CURVE is separate from
    CURVED CRT's, so you can set them differently.
- **Save states remember which shader was on**, like the video mode. Loading
    the save switches back to that shader. They don't store the slider
    settings: those always stay as you last set them.
- Save states made before shaders existed don't change your shader when you
    load them.
- Custom profiles don't change the shader.

### If a shader has no effect

Shaders need the phone's graphics chip (OpenGL ES 2.0, which almost every
Android phone has). If the app can't use it, the game is still shown normally,
just without effects. If one shader can't run on your phone, choosing it shows
the machine's screen as if the shader were **OFF**; the other shaders still
work.

### Which shader for which game?

- **Text adventures and 80-column programs:** SHARP. Letters stay crisp at
    any size. Curved shaders bend the text near the edges, and scanlines make
    small text harder to read.
- **Arcade and action games:** FULL CRT or SCANLINES give the look of
    playing on a real monitor.
- **Green or amber screen:** on a machine with those monitors, pick GREEN
    or AMBER in VIDEO, then FULL CRT, for a classic monochrome monitor.
- **Small screen:** when the machine's screen is small, scanlines and
    the LCD grid get very fine. Turn DARKNESS or GRID down, or make the
    machine's screen bigger.
- **RPGs like *Ultima*:** CURVED CRT with a low CURVE
    (20-30%) keeps the status lines at the edges easy to read.
