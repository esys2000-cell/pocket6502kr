# Custom Input Editor — Key Labels, Shifted Keys and CTRL Keys Design

Status: **Built and tested on a phone: Step 1 (key labels) and Step 2 (the
NORMAL / ⇧ SHIFT / CTRL selector).** Step 2 decisions made while building: SHIFT
shows the letters plus a fixed list of all 21 shifted characters (so `~` is
there even though the split keyboard has no `` ` `` key); CTRL shows only
`^A`–`^Z`.

## Overview

Three additions to the custom input editor:

1. **Key labels**: rename a placed key (`L` → `LOOK`), without changing what it sends.
2. **Shifted keys**: add keys like `!`, `?` or `+` from the palette, so one tap sends SHIFT+key.
3. **CTRL keys**: add keys like `^S`, so one tap sends CTRL+key.

### How this came up

The Nox Archaist profile was written by hand from the game manual. It uses
labels such as `LOOK`, `SRCH` and `⇧1`, and keys that send `!`, `?`, `+` and `*`.
It imported and works on a phone, which shows the app already supports both
things. Only the editor can't create them.

On the phone, labels of **4 characters** (`CAST`, `LOOK`, `SRCH`, `HIDE`) fit
on a 3-wide key, but only just; 3 characters look comfortable. `⇧1` style
labels are clear.

---

## What exists today

### The profile format already supports both

Every key has two separate fields:

```json
{ "type": "key", "action": "L", "text": "LOOK", ... }
```

| Field | Meaning |
|---|---|
| `action` | What the key sends. Any registered key (`ESC`, `RET`, `↑`, …) or **any single printable ASCII character** |
| `text` | What is printed on the key. If blank, the action is shown |

A key whose action is `!` sends `!` to the machine, which is exactly what SHIFT+1 sends.

### What the editor can't do

| Capability | Format | Editor |
|---|---|---|
| Any label on a key | ✅ | ❌ label is copied from the palette when the key is dropped, and can't be changed |
| Two-line labels (`"A\nATK"`) | ✅ | ❌ |
| Shifted characters (`! ? + * …`) | ✅ | ❌ palette only has what's printed on the split keyboard (unshifted) |

Hand-made shifted keys already work in the editor (move, resize, remove,
duplicate check), but once removed they can't be added back.

Workaround today: place SHIFT and `1` and press both at once. It works but is clumsy.

---

## Part 1: Key labels

### How you reach it

Tapping a placed key already selects it (its size shows at the top of the
strip). When a **plain key** is selected, a ✎ appears in its corner, and the
grey hint line under CANCEL/SAVE explains it:

```text
 strip                                palette header
┌──────────┐                         ┌──────────────────────────┐
│ ┏━━━━━━┓ │                         │ [ CANCEL ]  [ SAVE ]     │
│ ┃  L  ✎┃ │  ← selected key         │ Tap ✎ to rename the key  │  ← grey hint
│ ┗━━━━━━┛ │                         └──────────────────────────┘
└──────────┘
```

- The ✎ shows **only on the selected key**, so strips stay clean and small keys stay readable.
- It works like the joystick gear and the D-pad's "Tap a D-pad key to remove it" hint.
- Only plain keys. The D-pad, joystick and B0/B1 faces are drawn by the app.

Long-press was considered and rejected: it isn't discoverable, and may clash
with dragging keys around.

### The dialog

```text
┌──────────────────────────────────────┐
│ KEY LABEL                            │
│                                      │
│ This key sends:  L                   │
│                                      │
│ Line 1  [ LOOK____ ]                 │
│ Line 2  [ ________ ]  (optional)     │
│                                      │
│ Preview:  ┌──────┐                   │
│           │ LOOK │                   │
│           └──────┘                   │
│                                      │
│ [ RESET ]          [ CANCEL ]  [ OK ]│
└──────────────────────────────────────┘
```

| Part | Behaviour |
|---|---|
| **Sends** | Shown, not editable. To change what a key sends, drop a different key on the strip |
| **Two lines** | Line 2 is optional, e.g. `A` / `ATK` |
| **Preview** | The key at its real size and font, so you see whether it fits before saving |
| **RESET** | Puts back the palette label (e.g. `L`) |
| **Both lines blank** | OK behaves like RESET |

### Rules

| Rule | Why |
|---|---|
| Up to **8 characters per line, 2 lines** | A hard cap; mainly stops junk labels from imported files |
| Spaces trimmed; a blank line 2 is dropped | No empty-looking keys |
| Any printable characters, including `⇧ ↑ ★` | Symbols are useful labels |
| No line breaks inside a line | That's what line 2 is for |

### When a label is too long for its key

**Decision: two text sizes only, normal and small.** Shrinking each key as
much as it needs would leave every key at a different size, so labels use just
two sizes and a strip always looks orderly.

| Situation | On the strip |
|---|---|
| Fits at the normal size | Normal size (as today) |
| Fits only at the small size | The **small size**. Every small label is the same size |
| Doesn't fit even at the small size | Small size, cut off with `…` |

- In the dialog, the preview shows the result at real size. If the label is
  small or cut off, a warning appears under it:

```text
│ Preview:  ┌──────┐                         │
│           │SEARCH│  ← small size           │
│           └──────┘                         │
│ ⚠ Shown smaller to fit. Shorten the label  │
│   or widen the key to make it bigger.      │
```

  When it's cut off, the warning says "Too long for this key" instead.
- The warning is a **hint only**: OK still works.
- **Imported profiles** get no warning; their labels follow the same rules on the strip.
- A key made **narrower later** follows the same rules: its label may switch to
  small, or get `…`. Nothing is blocked.
- The exact small size (somewhere below today's 11 sp) is chosen by trying
  Step 1 on a phone.

What fits at the normal size depends on the key width (measured on a phone):

| Key width | Fits at normal size |
|---|---|
| 2 | ~2–3 characters |
| 3 | **4** (tight), 3 comfortable |
| 4 | ~5 |
| 6+ | 7 or more |

Rejected alternatives:

| Alternative | Why not |
|---|---|
| Shrink each key as much as it needs | Every key ends up a different size; the strip looks messy |
| One size for the whole strip | One long label makes every key on the strip smaller |
| Never shrink; limit characters to what fits | Long words always need shortening, and narrowing a key would need special handling |
| Cut off with `…` as the main rule | Hides the end of the label (`LOO…` could be LOOK or LOOT). Kept only as the last resort |
| Crop at the edge | Same, and looks like a bug |
| Red key | Red already means "error" in the editor, and it doesn't help on the strip in-game |
| Overflow past the key | Overlaps neighbouring keys; unreadable |
| Refuse labels that don't fit | The limit changes with key size, so resizing a key could make its label "invalid" |
| Grow the key to fit | Moves or overlaps other keys without being asked |
| Scroll the label (like the menus) | Hard to read at a glance mid-game, and a strip full of moving labels is distracting |

### Import

The same limits apply to imported profiles. An overlong label is **shortened,
not rejected**, so one bad label never fails a whole profile.

### What's saved

Only the existing `text` field; two lines are stored as `"A\nATK"`. The file
format doesn't change, so older app versions still read new files (they may
show both lines on one line, which is harmless).

---

## Part 2: Shifted keys

### What's missing

The palette is built from the split-keyboard layout, so it only offers what is
printed on those keys:

```text
A–Z   0–9   ' , - . / ; = [ \ ]   ESC TAB RET SPC DEL CAPS CTRL SHIFT ← → ↑ ↓ …
```

Missing: `! @ # $ % ^ & * ( ) _ + : " < > ? { } | ~`

### Decision: one selector for SHIFT and CTRL

A three-way selector at the top of REGULAR KEYS switches the tiles. It's shared
with CTRL keys (Part 3):

```text
REGULAR KEYS     [ NORMAL | ⇧ SHIFT | CTRL ]
[ ! ][ @ ][ # ][ $ ] …            ← tiles change with the selector
```

| Rule | Why |
|---|---|
| Only one mode at a time | Ctrl-! means nothing on the Apple II |
| ⇧ SHIFT changes number and symbol tiles (`1` → `!`, `/` → `?`) | SHIFT+letter is just a capital, which CAPS already handles, so letters stay |
| The selected mode is highlighted, and tiles show `!` / `^A` | It's always clear which mode is on |
| Back to NORMAL each time the editor opens | No surprise leftover mode |

Rejected:
- **Separate SHIFTED KEYS and CTRL KEYS sections:** about 7 more rows on a palette that already scrolls.
- **A shifted section plus a CTRL toggle:** inconsistent.

### Which characters each machine supports

**Decision: the same shifted characters on every model.** A shifted key sends
its character directly, so where the symbol sat on that model's keyboard
doesn't matter.

| Machine | Shifted characters offered |
|---|---|
| Apple IIe | All of the above |
| Apple II / II+ | The same |

Background: the real II+ keyboard had fewer symbols, in different places
(`"` on SHIFT+2, no `[ \ ]`, …). The app's own II+ split keyboard already uses
IIe-style keys, and the app accepts any printable character on either model.

Note: `` ` { | } ~ `` are codes a real II+ keyboard could never produce. A II+
game is unlikely to expect them, and may show them oddly. It's harmless, but
there's little reason to use them on a II+.

### Labels for shifted keys

A dropped shifted key gets its character as the label (`!`). With Part 1, it
can then be renamed, e.g. `⇧1` or `PC1`.

---

## Part 3: CTRL keys

### What exists today

- CTRL is in the palette as a hold-down key. Place CTRL and `S`, press both
  with two fingers, and the machine gets Ctrl-S. It works but is clumsy.
- On the Apple II, Ctrl-S is a single character (code 19). The app accepts any
  single character 0–127 as a key's action, and the native side sends it, so a
  key with that character as its action sends Ctrl-S in one tap. (Same code
  path as `!`; not yet tried on a device.)

### Decision: store the raw character

```json
{ "type": "key", "action": "\u0013", "text": "^S", ... }
```

- Works with the current app version: no new action names, so older versions read these profiles.
- The character isn't printable, so **a label is always required**. The editor sets `^S` when the key is dropped; it can be renamed with Part 1.
- **Import:** a CTRL key with a blank label gets `^` + its letter, so it never shows as an empty key.

Rejected: a named action such as `CTRL+S`. More readable in the file, but older
app versions would reject the whole profile.

### Same code as existing keys (a note, not a rule)

On the Apple II these CTRL combos send the same code as a key that already
exists. The machine only receives the code, so the two are identical: the app
sends the same thing either way, and no game can tell them apart.

| CTRL combo | Code | Same as |
|---|---|---|
| Ctrl-H | 8 | ← |
| Ctrl-U | 21 | → |
| Ctrl-J | 10 | ↓ |
| Ctrl-K | 11 | ↑ |
| Ctrl-I | 9 | TAB |
| Ctrl-M | 13 | RET |
| Ctrl-[ | 27 | ESC |

- **No special handling.** A strip may have both ← and `^H`; that's just two
  buttons doing the same thing, like ESC on both strips.
- **All of `^A`–`^Z` are offered**, including these, so a key can match how a
  game's manual names it ("press Ctrl-H").

### In the palette

The **CTRL** option of the shared selector (see Part 2) turns the letter tiles
into `^A`…`^Z`:

```text
REGULAR KEYS     [ NORMAL | ⇧ SHIFT | CTRL ]
[ ^A ][ ^B ][ ^C ][ ^D ][ ^E ][ ^F ][ ^G ][ ^H ] …
```

The few non-letter CTRL codes (`^@ ^\ ^] ^^ ^_`) are rarely used and could be
left out at first.

### Not covered

- **Ctrl-Reset** (and Ctrl-Open Apple-Reset) isn't a character; it's the
  machine's reset line. The app already has RESET in the SYS menu.
- **Emulator commands** like microM8's Ctrl-Shift combos (in the Nox
  Archaist manual) belong to that emulator, not the game, so they don't apply.

---

## Open questions

1. ~~Shifted keys: separate section or toggle?~~ **Decided:** one shared selector, NORMAL | ⇧ SHIFT | CTRL (Part 2).
2. ~~Build order?~~ **Decided:** two steps. Step 1: key labels (Part 1). Step 2: the shared selector with SHIFT and CTRL keys (Parts 2 and 3). Labels come first because shifted and CTRL keys rely on them, and trying them on a phone settles question 3.
3. ~~Minimum text size for shrink-to-fit?~~ **Decided:** two sizes only, normal and small, with a warning and `…` if a label still doesn't fit (Part 1). The exact small size is chosen by trying Step 1 on a phone.
4. ~~Apple II / II+: which shifted characters?~~ **Decided:** the same as the IIe on every model (Part 2).
5. ~~CTRL keys on the Apple II / II+?~~ **Checked in the code:** codes 0–127 reach the machine unchanged on both families; only auto-repeat differs (II/II+ needs REPT, as for every key). Ctrl-A–Z are codes 1–26 on both. **Still to do:** try a CTRL key in a II+ game and a IIe game during Step 2.

## Related (separate from this design)

- **D-pad arrows are small** next to key labels (visible in the Nox screenshot). Could be improved separately.
- **CAPS:** letter keys are sent lowercase unless CAPS is on. Profiles for games that need capitals should include a CAPS key.
