package com.rainbowdev.pocket.design.hints

import com.rainbowdev.pocket.core.DeviceControlNames
import com.rainbowdev.pocket.core.LetterLayout
import com.rainbowdev.pocket.core.MachineTerms
import com.rainbowdev.pocket.core.PortInput

/**
 * The shared hints, in priority order: when several are due, the first
 * shows first. Adding a hint is one entry here (and, for a new target, one
 * [hintTarget] tag on screen). Each screen's hints are in their own list.
 * Each machine's catalogue is [with] its family's and the app's features'
 * hints, and the shared hints are in its words ([HintCatalogs]).
 */
object HintCatalog {
    /** INPUT → WORDS, in the order they come up: each needs WORDS typing (the machine running). */
    private fun words(wording: HintWording) = listOf(
        HintSpec(
            id = HintId.WORDS_KEYS,
            target = HintTarget.LEFT_STRIP,
            alsoTarget = HintTarget.RIGHT_STRIP,
            title = "TYPE A FEW LETTERS",
            text = "The letters are on both strips. Type the start of a word: " +
                "the words it starts show in the bar under ${wording.terms.screen}.",
            due = { it.wordsTyping && it.wordsLineEmpty }
        ),
        HintSpec(
            id = HintId.WORDS_BAR_WORDS,
            target = HintTarget.WORDS_SUGGESTION,
            title = "TAP A WORD TO USE IT",
            text = "These words start with your letters. Tap one to finish the word; " +
                "SPACE keeps just the letters you typed.",
            gesture = HintGesture.TAP,
            due = { it.wordsTyping && !it.wordsLineEmpty }
        ),
        HintSpec(
            id = HintId.WORDS_TAP_SCREEN,
            target = HintTarget.VIEWPORT,
            title = "TAP A WORD ON THE SCREEN",
            text = "Tap any word on ${wording.terms.screen} to add it to what you're typing. " +
                "Handy for names and words no dictionary knows.",
            gesture = HintGesture.TAP,
            due = { it.wordsTyping && it.wordsOnScreen }
        ),
        // Retired with the big keys (ABC DEF …): WORDS_SPELL (NEXT) and WORDS_HOLD_KEY. With
        // a key per letter nothing is spelled by guessing and nothing is held.
        HintSpec(
            id = HintId.WORDS_WHEEL,
            target = HintTarget.WORDS_WHEEL_BUTTON,
            title = "MORE WORDS",
            text = "The wheel shows more words that fit what you've typed. Tap one, or the button again to close it.",
            gesture = HintGesture.TAP,
            due = { it.wordsTyping && !it.wordsLineEmpty }
        ),
        HintSpec(
            id = HintId.WORDS_YOUR_WORD,
            target = HintTarget.WORDS_SAVED_WORD,
            title = "YOUR OWN WORD",
            text = "A dashed word is one of yours: you typed it and it isn't in any word list that's on, " +
                "so it's kept for next time. To forget it, flick it away in the bar or on the wheel.",
            gesture = HintGesture.FLICK,
            due = { it.wordsTyping }
        ),
        HintSpec(
            id = HintId.WORDS_LAYER_KEY,
            target = HintTarget.LAYER_KEY,
            title = "DIGITS AND SYMBOLS",
            text = wording.written(HintId.WORDS_LAYER_KEY),
            seenKey = wording.seenKey(HintId.WORDS_LAYER_KEY),
            gesture = HintGesture.TAP,
            due = { it.wordsTyping }
        ),
        HintSpec(
            id = HintId.WORDS_LISTS,
            target = HintTarget.WORDS_LISTS_BUTTON,
            title = "WORD LISTS",
            text = wording.written(HintId.WORDS_LISTS),
            seenKey = wording.seenKey(HintId.WORDS_LISTS),
            gesture = HintGesture.TAP,
            due = { it.wordsTyping }
        )
    )

    private fun game(wording: HintWording) = listOfNotNull(
        HintSpec(
            id = HintId.NO_CONTROLLER,
            target = HintTarget.LEFT_STRIP,
            alsoTarget = HintTarget.RIGHT_STRIP,
            title = "NO CONTROLLER FOUND",
            text = "CONTROLLER mode plays with a game controller. The strips stay empty in this mode. " +
                "No controller is currently connected: connect one, or pick INPUT → SPLIT or TOUCHSCREEN to play on the screen.",
            warning = true,
            due = { it.controllerMode && !it.controllerConnected }
        ),
        HintSpec(
            id = HintId.CONTROLLER_MODE,
            target = HintTarget.LEFT_STRIP,
            alsoTarget = HintTarget.RIGHT_STRIP,
            title = "CONTROLLER MODE",
            text = "The strips are empty because your controller plays the game. " +
                "To type, tap the keyboard button on the toolbar.",
            due = { it.controllerMode && it.controllerConnected }
        ),
        HintSpec(
            id = HintId.PROFILE_CHOICE,
            target = HintTarget.LEFT_STRIP,
            alsoTarget = HintTarget.RIGHT_STRIP,
            title = "PICK A PROFILE",
            text = "TOUCHSCREEN and CONTROLLER use the profile chosen in INPUT → PROFILES. " +
                "Pick one that suits the game, such as Joystick, or create your own.",
            due = { it.touchscreenMode || it.controllerMode }
        ),
        HintSpec(
            id = HintId.TOUCH_AND_CONTROLLER,
            target = HintTarget.LEFT_STRIP,
            alsoTarget = HintTarget.RIGHT_STRIP,
            title = "CONTROLLER WORKS TOO",
            text = "In TOUCHSCREEN your controller works at the same time as the strips: play with either, " +
                "or both. INPUT → CONTROLLER hides the strips.",
            due = { it.touchscreenMode && it.controllerConnected }
        ),
        HintSpec(
            id = HintId.SPLIT_KEYS,
            target = HintTarget.LEFT_STRIP,
            alsoTarget = HintTarget.RIGHT_STRIP,
            title = "EVERY KEY, ON 3 LAYERS",
            text = "Keys go straight to the ${wording.terms.machine} and can be held. Tap CTRL, then a key, for one " +
                "Ctrl press, or hold CTRL as on a real keyboard.",
            due = { it.splitMode }
        ),
        HintSpec(
            id = HintId.HOLD_TO_LOCK,
            target = HintTarget.WAITING_MODIFIER,
            title = "HOLD TO LOCK",
            text = "A tap keeps this key down for the next key only. To keep it down for every key, hold it " +
                "until a bar shows on it, then let go: it's locked. Tap it again to unlock it.",
            gesture = HintGesture.HOLD,
            due = { it.modifierWaiting }
        ),
        HintSpec(
            id = HintId.SPLIT_LAYER_KEY,
            target = HintTarget.LAYER_KEY,
            title = "DIGITS, ARROWS AND MORE",
            text = "This key changes what the strips show: 123 for digits and symbols, KEYS for the " +
                "arrows and the rest, ABC for the letters again.",
            gesture = HintGesture.TAP,
            due = { it.splitMode }
        ),
        HintSpec(
            id = HintId.LETTER_LAYOUTS,
            target = HintTarget.LAYER_KEY,
            title = "LETTERS YOUR WAY",
            text = "Hold this key to switch the letters between ${LetterLayout.ALPHABET.label} and " +
                "${LetterLayout.TUNED.label}. ${LetterLayout.TUNED.label} puts each letter on the same side as on " +
                "QWERTY, with the most common ones nearest your thumbs.",
            gesture = HintGesture.HOLD,
            due = { it.splitMode || it.wordsTyping }
        ),
        HintSpec(
            id = HintId.VIEWPORT_RESIZE,
            target = HintTarget.VIEWPORT,
            title = "PINCH TO RESIZE",
            text = "Pinch ${wording.terms.screen} to make it smaller or bigger. FIT makes it as big as it can go, " +
                "and the padlock locks it again.",
            gesture = HintGesture.PINCH,
            due = { it.viewportUnlocked }
        ),
        HintSpec(
            id = HintId.KEYBOARD_BUTTON,
            target = HintTarget.KEYBOARD_BUTTON,
            title = "THE KEYBOARD BUTTON",
            text = "Tap to bring up the full keyboard, and again to put it away.",
            gesture = HintGesture.TAP,
            due = { !it.keysShowing && !it.viewportUnlocked }
        ),
        HintSpec(
            id = HintId.FULL_OPACITY,
            target = HintTarget.FULL_OPACITY,
            title = "SEE-THROUGH KEYS",
            text = "Tap ◑ and slide to make the keys more see-through, so the game shows behind them.",
            gesture = HintGesture.TAP,
            due = { it.keysShowing }
        ),
        HintSpec(
            id = HintId.FULL_KEYS_HIDDEN,
            target = HintTarget.VIEW_BUTTON,
            title = "RESIZE ${wording.terms.screen.uppercase()}",
            text = "With the keyboard hidden, VIEW → VIEWPORT lets you pinch ${wording.terms.screen} to any size.",
            due = { it.fullKeysHidden && !it.viewportUnlocked }
        ),
        HintSpec(
            id = HintId.CONTINUE_PANEL,
            target = HintTarget.CONTINUE_PANEL,
            title = "PICK UP WHERE YOU LEFT OFF",
            text = "CONTINUE picks up the game you were playing. ✕ hides it, but it stays in " +
                "SAVES → ▶ LOAD as AUTOSAVE SESSION."
        ),
        HintSpec(
            id = HintId.WRITE_PROTECT,
            target = HintTarget.DRIVE_LIGHTS,
            title = "WRITE PROTECTED",
            text = "A silver button on the toolbar means the game can't write to what's in it. " +
                "Tap the button to turn WRITE PROTECT off.",
            due = { it.writeProtected }
        ),
        HintSpec(
            id = HintId.QUICK_SWAP,
            target = HintTarget.DRIVE_LIGHTS,
            title = "SWAP QUICKLY",
            text = "Game asking for another disk or tape? Tap its button on the toolbar to pick another " +
                "from the same folder. WRITE PROTECT is there too.",
            gesture = HintGesture.TAP,
            due = { it.playingDisk }
        ),

        HintSpec(
            id = HintId.SPEED_BADGE,
            target = HintTarget.SPEED_BADGE,
            title = "NOT NORMAL SPEED",
            text = "The badge shows the game isn't running at normal speed. SYS → SPEED sets it back."
        ),
        wording.ifTheyHave(PortInput.Mouse) {
            HintSpec(
                id = HintId.STRIP_TOUCHPAD,
                target = HintTarget.STRIP_TOUCHPAD,
                title = "A TOUCHPAD ON THE STRIP",
                text = wording.written(HintId.STRIP_TOUCHPAD),
                seenKey = wording.seenKey(HintId.STRIP_TOUCHPAD),
                gesture = HintGesture.TAP,
                // How to use it waits until it works: a family can say it isn't plugged in.
                due = { PortInput.Mouse !in it.unplugged }
            )
        },
        HintSpec(
            id = HintId.STRIP_DIAL,
            target = HintTarget.STRIP_DIAL,
            title = "TURN THE DIAL",
            text = "Put a finger on it and circle: it turns as far as your finger goes round, and stops at " +
                "each end, like a paddle's knob. ${DeviceControlNames.inText(DeviceControlNames.DIAL_FIRE)} is its fire button.",
            due = { PortInput.Dial !in it.unplugged }
        ),
        wording.ifTheyHave(PortInput.Mouse) {
            HintSpec(
                id = HintId.MOUSE_ON_PICTURE,
                target = HintTarget.VIEWPORT,
                title = "USE THE MOUSE",
                text = wording.written(HintId.MOUSE_ON_PICTURE),
                seenKey = wording.seenKey(HintId.MOUSE_ON_PICTURE),
                gesture = HintGesture.TAP,
                due = { it.mouseOnPicture }
            )
        },
        HintSpec(
            id = HintId.TOOLBAR_DRAG,
            target = HintTarget.TOOLBAR_COMMANDS,
            title = "MORE BUTTONS",
            text = "Some buttons are off the edge: drag the toolbar sideways to reach them.",
            gesture = HintGesture.DRAG_LEFT
        ),
        HintSpec(
            id = HintId.SAVE_REMINDER,
            target = HintTarget.SAVES_BUTTON,
            title = "SAVE ANY TIME",
            text = "SAVES → ★ SAVE keeps this exact moment. ▶ LOAD takes you back to it, even after the game's own saves.",
            // After five minutes of play on the game screen.
            waitMs = 5 * 60_000L,
            due = { it.running }
        )
    )

    /**
     * The shared hints whose words are about one machine alone: the shared
     * catalogue says when and where each shows, the family what it says
     * ([FamilyHints.written]), for those its machines can show ([writtenBy]).
     */
    val FAMILY_WRITTEN: Set<HintId> = setOf(
        HintId.WORDS_LAYER_KEY,
        HintId.WORDS_LISTS,
        HintId.STRIP_TOUCHPAD,
        HintId.MOUSE_ON_PICTURE,
        HintId.DIALOG_PASTE_LONG_LINE
    )

    /** Of [FAMILY_WRITTEN], those about one input, which only machines that take it show. */
    private val ABOUT_AN_INPUT: Map<HintId, PortInput> = mapOf(
        HintId.STRIP_TOUCHPAD to PortInput.Mouse,
        HintId.MOUSE_ON_PICTURE to PortInput.Mouse
    )

    /** The hints of [FAMILY_WRITTEN] a family whose machines take [inputs] writes: a mouse's only with a mouse. */
    fun writtenBy(inputs: Set<PortInput>): Set<HintId> =
        FAMILY_WRITTEN.filterTo(LinkedHashSet()) { id -> ABOUT_AN_INPUT[id]?.let { it in inputs } ?: true }

    /**
     * Every shared hint the machines of a family whose devices take [inputs]
     * can show, naming the machine in [terms], with [family]'s text for each
     * of [writtenBy].
     */
    fun shared(terms: MachineTerms, family: FamilyHints, inputs: Set<PortInput>): List<HintSpec> {
        val toWrite = writtenBy(inputs)
        val missing = toWrite - family.written.keys
        require(missing.isEmpty()) { "The family gives no text for $missing" }
        val notLeftToIt = family.written.keys - toWrite
        require(notLeftToIt.isEmpty()) { "The family writes hints the shared catalogue writes itself, or its machines can't show: $notLeftToIt" }
        val wording = HintWording(terms, family, inputs)
        return words(wording) + game(wording) + HintCatalogScreens.library + HintCatalogScreens.editor +
            HintCatalogScreens.romSetup + HintCatalogScreens.others(wording)
    }

    /**
     * [shared], with [family]'s placed hints and then [features]' each just
     * before the shared hint it names, in the order given.
     */
    fun with(terms: MachineTerms, family: FamilyHints, inputs: Set<PortInput>, features: List<PlacedHint>): List<HintSpec> {
        val shared = shared(terms, family, inputs)
        val added = family.placed + features
        val unknown = added.map { it.before }.filter { anchor -> shared.none { it.id == anchor } }
        require(unknown.isEmpty()) { "Hints placed before hints the shared catalogue doesn't have: $unknown" }
        val before = added.groupBy({ it.before }, { it.spec })
        return shared.flatMap { before[it.id].orEmpty() + it }
    }
}

/**
 * A family's or a feature's own hint, shown just [before] that shared hint
 * when both are due ([HintCatalog.with]).
 */
class PlacedHint(val before: HintId, val spec: HintSpec)

/** What the shared hints say about a machine: its [terms], and its [family]'s texts, for machines that take [inputs]. */
internal class HintWording(val terms: MachineTerms, private val family: FamilyHints, private val inputs: Set<PortInput>) {
    fun written(id: HintId): String = family.written.getValue(id)

    /** [spec] when the machines take [input]; null, and no hint, when they don't. */
    fun ifTheyHave(input: PortInput, spec: () -> HintSpec): HintSpec? = if (input in inputs) spec() else null

    /** A family-written hint is seen apart from other families' wording of it. */
    fun seenKey(id: HintId): String = family.seenTag?.let { "${id.key}.$it" } ?: id.key
}
