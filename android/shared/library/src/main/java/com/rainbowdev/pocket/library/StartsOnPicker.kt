package com.rainbowdev.pocket.library

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.core.GameChoice
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.design.components.PocketDrum
import com.rainbowdev.pocket.design.components.PopupButton
import com.rainbowdev.pocket.design.components.PopupButtons
import com.rainbowdev.pocket.design.components.PopupFrame
import com.rainbowdev.pocket.design.components.PopupTitle
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.hintTarget
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.design.theme.phosphorClickable

/**
 * What a game starts on, as its page shows it: the MACHINE, MODEL and ROM
 * choices with what each comes to. MACHINE is there when its files could be
 * more than one machine's; [models] is empty for a group of one model, or
 * while the machine is unknown (no MODEL drum); [roms] is empty for a game
 * with no ROM choices.
 */
internal class StartsOn(
    /** The card's machine, and why ([CardMachine]): MACHINE's stops are its candidates. */
    val card: CardMachine,
    /** The group's models, in SYS → MODEL's order. */
    val models: List<MachineModel>,
    /** The one chosen on the page, else the default: the catalog's ([catalogModel]), else SYS → MODEL's. */
    val model: GameChoice<MachineModel>,
    /** The model its catalog says it needs (of SYS's TV standard); null when it names none. */
    val catalogModel: MachineModel? = null,
    /** The model BOOT starts it on now; null while its machine is unknown. */
    val startsOn: MachineModel?,
    /** The ROMs it can start on, in AUTO's order. */
    val roms: List<RomChoice>,
    /** The one chosen on the page, else AUTO. */
    val rom: GameChoice<RomChoice>,
    /** What the ROM choice comes to; null with nothing to say. */
    val romNote: RomNote?,
    /** The files in the ROM folder that give a ROM on [startsOn], any one enough. */
    private val romFiles: (RomChoice) -> List<String>
) {
    val hasMachines: Boolean get() = card.canChoose
    val hasModels: Boolean get() = models.size > 1 && startsOn != null
    val hasRoms: Boolean get() = roms.isNotEmpty()

    /** MACHINE's stops after AUTO: the machines its files could be for. */
    val machines: List<ModelGroup> get() = card.candidates

    /** The machine chosen on the page, else AUTO. */
    val machine: GameChoice<ModelGroup>
        get() = if (card is CardMachine.Chosen) GameChoice.Own(card.group) else GameChoice.Default

    /** What AUTO starts it on and why; a chosen machine needs no words. */
    val machineCaption: String?
        get() = when (card) {
            is CardMachine.Chosen -> null
            is CardMachine.Named -> "AUTO starts it on the ${card.group.title}, which its catalog names"
            is CardMachine.Recognized -> "AUTO starts it on the ${card.group.title}, as its files say"
            is CardMachine.Assumed -> "AUTO starts it on the ${card.group.title}"
            is CardMachine.Unknown -> "Its files fit more than one machine, so BOOT asks which"
        }

    /** The MODEL drum's default stop: GAME when the catalog names the game's model, else SYS. */
    val modelDefault: String get() = if (catalogModel != null) GAME else SYS

    /** Why BOOT can't start it: the ROM it starts on isn't in the ROM folder. Null when it can. */
    val romProblem: String?
        get() {
            val note = romNote?.takeIf { it.missing } ?: return null
            val files = either(romFiles(note.rom))
            return when (note) {
                is RomNote.Chosen -> "${note.rom.title} isn't in your ROM folder ($files). Add it in SYS → ROMS, or choose AUTO."
                else -> "This game only runs on ${note.rom.title}, which isn't in your ROM folder ($files). Add it in SYS → ROMS."
            }
        }

    /** Which model the default starts it on, and why; a chosen model needs no words. */
    val modelCaption: String?
        get() = when (model) {
            GameChoice.Default -> startsOn?.let { on ->
                if (catalogModel != null) "Starts on the ${on.label}, which this game needs"
                else "Starts on the ${on.label}, the model chosen in SYS → MODEL"
            }
            is GameChoice.Own -> null
        }

    /** What AUTO picks and why, when it can start; a chosen ROM needs no words. */
    val romCaption: String?
        get() = when (val note = romNote) {
            is RomNote.Needed -> if (note.missing) null else "AUTO starts it on ${note.rom.title}, the only ROM it runs on"
            is RomNote.First -> "AUTO starts it on ${note.rom.title}"
            is RomNote.Chosen, null -> null
        }
}

/** [files] as a notice names them: "A.ROM", "A.ROM or B.ROM", "A.ROM, B.ROM or C.ROM". */
private fun either(files: List<String>): String =
    if (files.size < 2) files.joinToString() else files.dropLast(1).joinToString() + " or " + files.last()

/** The MODEL drum's default stops: following SYS → MODEL, or the model the game's catalog names; and the ROM drum's that lets the app pick. */
private const val SYS = "SYS"
private const val GAME = "GAME"
private const val AUTO = "AUTO"

/** A card's machine when nothing told it apart (MR-c), on its tag and its page. */
internal const val UNKNOWN = "UNKNOWN"

/**
 * The box on a game's page that says what BOOT starts it on, a line for
 * each of its choices, their values lined up:
 *
 *     MODEL  SYS · 130XE              ›
 *     ROM    AUTO · Atari's own OS
 *
 * A value too long for the screen is cut short with "…" (the drums' popup
 * shows it whole). Tapping it anywhere opens the drums ([StartsOnDialog]);
 * the › is the whole box's, centred at its right.
 */
@Composable
internal fun StartsOnBox(starts: StartsOn, onOpen: () -> Unit) {
    val rows = choiceRows(starts)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(top = 4.dp)
            .hintTarget(HintTarget.PAGE_STARTS_ON)
            .hintTarget(HintTarget.PAGE_MACHINE_CHOICE, enabled = starts.card.couldDiffer)
            .hintTarget(HintTarget.PAGE_ROM_CHOICE, enabled = starts.hasRoms)
            .clip(RoundedCornerShape(5.dp))
            .border(1.dp, PocketTheme.colors.PhosphorMuted, RoundedCornerShape(5.dp))
            .phosphorClickable(onClick = onOpen)
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        // Two columns, each line the same height, so a title stays beside its value.
        Column(verticalArrangement = Arrangement.spacedBy(ROW_GAP)) {
            rows.forEach { (title, _) ->
                Text(title, color = PocketTheme.colors.PhosphorMuted, fontFamily = PocketTheme.fontFamily, fontSize = 10.sp,
                    maxLines = 1, style = ROW_STYLE)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(ROW_GAP), modifier = Modifier.weight(1f, fill = false).padding(start = 6.dp)) {
            rows.forEach { (_, value) ->
                Text(value, color = PocketTheme.colors.Phosphor, fontFamily = PocketTheme.fontFamily, fontSize = 11.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, style = ROW_STYLE)
            }
        }
        Text("›", color = PocketTheme.colors.Phosphor, fontFamily = PocketTheme.fontFamily, fontSize = 13.sp,
            modifier = Modifier.padding(start = 10.dp))
    }
}

/**
 * The box's lines, title and value: MACHINE for files more than one machine
 * takes, MODEL for a group of models, ROM for a game with ROM choices.
 */
private fun choiceRows(starts: StartsOn): List<Pair<String, String>> = listOfNotNull(
    ("MACHINE" to when (val card = starts.card) {
        is CardMachine.Chosen -> "${card.group.title} · YOUR PICK"
        is CardMachine.Unknown -> "$AUTO · $UNKNOWN"
        is CardMachine.Decided -> "$AUTO · ${card.group.title}"
    }).takeIf { starts.hasMachines },
    starts.startsOn?.let { on ->
        "MODEL" to when (starts.model) {
            GameChoice.Default -> "${starts.modelDefault} · ${on.label}"
            is GameChoice.Own -> on.label
        }
    }?.takeIf { starts.hasModels },
    starts.romNote.let { note ->
        "ROM" to when {
            note == null -> AUTO
            note.auto -> "$AUTO · ${note.rom.title}"
            else -> note.rom.title
        }
    }.takeIf { starts.hasRoms }
)

/** One height for a line in both columns, its text centred in it, whatever its size. */
private val ROW_STYLE = TextStyle(
    lineHeight = 14.sp,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
)
private val ROW_GAP = 2.dp

/**
 * The drums for what a game starts on: MACHINE (AUTO, then the machines its
 * files could be for), MODEL (SYS, or GAME for a model its catalog names, then the group's models)
 * and ROM (AUTO, then its ROMs), each with what it comes to under it. A
 * choice is kept as soon as its drum comes to rest; DONE (or outside the
 * popup) closes it. [onStep] is each stop's click.
 */
@Composable
internal fun StartsOnDialog(
    starts: StartsOn,
    onMachine: (GameChoice<ModelGroup>) -> Unit,
    onModel: (GameChoice<MachineModel>) -> Unit,
    onRom: (GameChoice<RomChoice>) -> Unit,
    onStep: () -> Unit,
    onDismiss: () -> Unit
) {
    PopupFrame(onDismiss = onDismiss) {
        PopupTitle("BOOT STARTS IT ON")
        // Centred as a pair in the popup's full width.
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            if (starts.hasMachines) {
                PocketDrum(
                    title = "MACHINE",
                    stops = listOf(GameChoice.Default) + starts.machines.map { GameChoice.Own(it) },
                    selected = starts.machine,
                    label = { it.label(AUTO, ModelGroup::title) },
                    onStep = onStep,
                    onSettle = onMachine,
                    modifier = Modifier.weight(1f, fill = false).widthIn(max = DRUM_WIDTH)
                )
            }
            if (starts.hasModels) {
                PocketDrum(
                    title = "MODEL",
                    stops = listOf(GameChoice.Default) + starts.models.map { GameChoice.Own(it) },
                    selected = starts.model,
                    label = { it.label(starts.modelDefault, MachineModel::label) },
                    onStep = onStep,
                    onSettle = onModel,
                    modifier = Modifier.weight(1f, fill = false).widthIn(max = DRUM_WIDTH)
                )
            }
            if (starts.hasRoms) {
                PocketDrum(
                    title = "ROM",
                    stops = listOf(GameChoice.Default) + starts.roms.map { GameChoice.Own(it) },
                    selected = starts.rom,
                    label = { it.label(AUTO, RomChoice::label) },
                    onStep = onStep,
                    onSettle = onRom,
                    modifier = Modifier.weight(1f, fill = false).widthIn(max = DRUM_WIDTH)
                )
            }
        }
        // Each drum's caption keeps its room, said or not, so the popup
        // stays one size as the drums turn.
        if (starts.hasMachines) {
            Caption(starts.machineCaption.orEmpty(), lines = MACHINE_CAPTION_LINES, color = PocketTheme.colors.PhosphorMuted)
        }
        if (starts.hasModels) {
            Caption(starts.modelCaption.orEmpty(), lines = MODEL_CAPTION_LINES, color = PocketTheme.colors.PhosphorMuted)
        }
        if (starts.hasRoms) {
            val problem = starts.romProblem
            Caption(problem ?: starts.romCaption.orEmpty(), lines = ROM_CAPTION_LINES,
                color = if (problem != null) PocketTheme.colors.Amber else PocketTheme.colors.PhosphorMuted)
        }
        PopupButtons {
            PopupButton("DONE", onClick = onDismiss)
        }
    }
}

/** A drum stop's name: [default]'s (SYS, AUTO), or the choice's own. */
private fun <T> GameChoice<T>.label(default: String, name: (T) -> String): String = when (this) {
    GameChoice.Default -> default
    is GameChoice.Own -> name(value)
}

/** A drum's caption, at least [lines] tall and the popup's full width, so the popup never resizes for it. */
@Composable
private fun Caption(text: String, lines: Int, color: Color) {
    Text(text, color = color, fontFamily = PocketTheme.fontFamily, fontSize = 10.sp,
        lineHeight = 12.sp, minLines = lines, modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp))
}

/** Room under MACHINE for its caption, wrapped on a narrow screen. */
private const val MACHINE_CAPTION_LINES = 2
/** Room under MODEL for its caption, wrapped on a narrow screen. */
private const val MODEL_CAPTION_LINES = 2
/** Room under ROM for its longest words, a missing ROM's notice with its files. */
private const val ROM_CAPTION_LINES = 3

/** Room for the longest stop ("400/800 NTSC"); narrower when two don't fit side by side. */
private val DRUM_WIDTH = 150.dp
