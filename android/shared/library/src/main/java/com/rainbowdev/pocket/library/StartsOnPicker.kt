package com.rainbowdev.pocket.library

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import com.rainbowdev.pocket.design.components.FixedDrum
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
 * What a game starts on, as its page shows it: MACHINE, MODEL and ROM, always
 * all three, each a choice or fixed. MACHINE is a choice when its files could
 * be more than one machine's; [models] is empty for a group of one model, or
 * while the machine is unknown; [roms] is empty for a game with no ROM choices.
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
    /** Whether its drum turns; one that can't shows its one value, dimmed. */
    val canChooseMachine: Boolean get() = card.canChoose
    val canChooseModel: Boolean get() = models.size > 1 && startsOn != null
    val canChooseRom: Boolean get() = roms.isNotEmpty()
    val canChooseAny: Boolean get() = canChooseMachine || canChooseModel || canChooseRom

    /** The machine its files are for, shown when MACHINE can't be chosen; null while it's unknown. */
    val machineNow: ModelGroup? get() = (card as? CardMachine.Decided)?.group

    /** MODEL when it can't be chosen: the machine's one model, unknown with the machine. */
    val fixedModel: String get() = startsOn?.label ?: UNKNOWN

    /** ROM when it can't be chosen: the model's own, unknown with the machine. */
    val fixedRom: String get() = if (startsOn == null) UNKNOWN else FIXED

    /** MACHINE's stops after AUTO: the machines its files could be for. */
    val machines: List<ModelGroup> get() = card.candidates

    /** The machine chosen on the page, else AUTO. */
    val machine: GameChoice<ModelGroup>
        get() = if (card is CardMachine.Chosen) GameChoice.Own(card.group) else GameChoice.Default

    /** What AUTO starts it on and why; a chosen or fixed machine needs no words. */
    val machineCaption: String?
        get() = if (!canChooseMachine) null else when (card) {
            is CardMachine.Chosen -> null
            is CardMachine.Named -> "AUTO starts it on the ${card.group.title}, which its catalog names"
            is CardMachine.Recognized -> "AUTO starts it on the ${card.group.title}, as its files say"
            is CardMachine.Assumed -> "AUTO starts it on the ${card.group.title}"
            is CardMachine.Unknown -> "Its files fit more than one machine, so BOOT asks which"
        }

    /** The MODEL drum's default stop: AUTO when the catalog names the game's model (Pocket6502 picks it), else SYS. */
    val modelDefault: String get() = if (catalogModel != null) AUTO else SYS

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

    /** Which model the default starts it on, and why; a chosen or fixed model needs no words. */
    val modelCaption: String?
        get() = if (!canChooseModel) null else when (model) {
            GameChoice.Default -> startsOn?.let { on ->
                if (catalogModel != null) "AUTO starts it on the ${on.label}, which every version of this game runs on"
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

/** The drums' default stops: SYS follows SYS → MODEL; AUTO is Pocket6502's pick, the model the game's catalog names or the ROM it chooses. */
private const val SYS = "SYS"
private const val AUTO = "AUTO"

/** A card's machine when nothing told it apart (MR-c), on its tag and its page. */
internal const val UNKNOWN = "UNKNOWN"

/** A ROM that comes with its model, with nothing to choose. */
private const val FIXED = "FIXED"

/**
 * The box on a game's page that says what BOOT starts it on, always the
 * same three lines, their values lined up, a fixed one dimmed:
 *
 *     MACHINE  ATARI 8-BIT            ›
 *     MODEL    SYS · 130XE
 *     ROM      AUTO · Atari's own OS
 *
 * A value too long for the screen is cut short with "…" (the drums' popup
 * shows it whole). Tapping it anywhere opens the drums ([StartsOnDialog]),
 * when any can turn; the › is the whole box's, centred at its right.
 */
@Composable
internal fun StartsOnBox(starts: StartsOn, onOpen: () -> Unit) {
    val rows = choiceRows(starts)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(top = 4.dp)
            .hintTarget(HintTarget.PAGE_STARTS_ON)
            .clip(RoundedCornerShape(5.dp))
            .border(1.dp, PocketTheme.colors.PhosphorMuted, RoundedCornerShape(5.dp))
            .then(if (starts.canChooseAny) Modifier.phosphorClickable(onClick = onOpen) else Modifier)
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        // Two columns, each line the same height, so a title stays beside its value.
        Column(verticalArrangement = Arrangement.spacedBy(ROW_GAP)) {
            rows.forEach { row ->
                Text(row.title, color = PocketTheme.colors.PhosphorMuted, fontFamily = PocketTheme.fontFamily, fontSize = 10.sp,
                    maxLines = 1, style = ROW_STYLE)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(ROW_GAP), modifier = Modifier.weight(1f, fill = false).padding(start = 6.dp)) {
            rows.forEach { row ->
                Text(row.value, color = if (row.fixed) PocketTheme.colors.PhosphorMuted else PocketTheme.colors.Phosphor, fontFamily = PocketTheme.fontFamily, fontSize = 11.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, style = ROW_STYLE)
            }
        }
        if (starts.canChooseAny) {
            Text("›", color = PocketTheme.colors.Phosphor, fontFamily = PocketTheme.fontFamily, fontSize = 13.sp,
                modifier = Modifier.padding(start = 10.dp))
        }
    }
}

/** A line of the box: [value] dimmed when [fixed], nothing to choose. */
private class BoxRow(val title: String, val value: String, val fixed: Boolean)

/** The box's three lines, each as its drum in the popup shows it. */
private fun choiceRows(starts: StartsOn): List<BoxRow> = listOf(
    if (!starts.canChooseMachine) BoxRow("MACHINE", starts.machineNow?.title ?: UNKNOWN, fixed = true)
    else BoxRow("MACHINE", when (val card = starts.card) {
        is CardMachine.Chosen -> "${card.group.title} · YOUR PICK"
        is CardMachine.Unknown -> "$AUTO · $UNKNOWN"
        is CardMachine.Decided -> "$AUTO · ${card.group.title}"
    }, fixed = false),
    starts.startsOn?.takeIf { starts.canChooseModel }?.let { on ->
        BoxRow("MODEL", when (starts.model) {
            GameChoice.Default -> "${starts.modelDefault} · ${on.label}"
            is GameChoice.Own -> on.label
        }, fixed = false)
    } ?: BoxRow("MODEL", starts.fixedModel, fixed = true),
    if (!starts.canChooseRom) BoxRow("ROM", starts.fixedRom, fixed = true)
    else BoxRow("ROM", starts.romNote.let { note ->
        when {
            note == null -> AUTO
            note.auto -> "$AUTO · ${note.rom.title}"
            else -> note.rom.title
        }
    }, fixed = false)
)

/** One height for a line in both columns, its text centred in it, whatever its size. */
private val ROW_STYLE = TextStyle(
    lineHeight = 14.sp,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
)
private val ROW_GAP = 2.dp

/**
 * The drums for what a game starts on, always MACHINE, MODEL and ROM, a
 * fixed one dimmed ([FixedDrum]): MACHINE (AUTO, then the machines its files
 * could be for, by their tags), MODEL (SYS, or AUTO for a model its catalog
 * names, then the group's models) and ROM (AUTO, then its ROMs), each with
 * what it comes to under it. A choice is kept as soon as its drum comes to
 * rest; DONE (or outside the popup) closes it. [onStep] is each stop's click.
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
        // Each drum as wide as its names, the three centred in the popup's full width.
        Row(horizontalArrangement = Arrangement.spacedBy(DRUM_GAP, Alignment.CenterHorizontally),
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            if (starts.canChooseMachine) {
                PocketDrum(
                    title = "MACHINE",
                    stops = listOf(GameChoice.Default) + starts.machines.map { GameChoice.Own(it) },
                    selected = starts.machine,
                    label = { it.label(AUTO, ModelGroup::tag) },
                    onStep = onStep,
                    onSettle = onMachine
                )
            } else {
                FixedDrum("MACHINE", starts.machineNow?.tag ?: UNKNOWN)
            }
            if (starts.canChooseModel) {
                PocketDrum(
                    title = "MODEL",
                    stops = listOf(GameChoice.Default) + starts.models.map { GameChoice.Own(it) },
                    selected = starts.model,
                    label = { it.label(starts.modelDefault, MachineModel::label) },
                    onStep = onStep,
                    onSettle = onModel
                )
            } else {
                FixedDrum("MODEL", starts.fixedModel)
            }
            if (starts.canChooseRom) {
                PocketDrum(
                    title = "ROM",
                    stops = listOf(GameChoice.Default) + starts.roms.map { GameChoice.Own(it) },
                    selected = starts.rom,
                    label = { it.label(AUTO, RomChoice::label) },
                    onStep = onStep,
                    onSettle = onRom
                )
            } else {
                FixedDrum("ROM", starts.fixedRom)
            }
        }
        // Each drum's caption keeps its room, said or not, so the popup is
        // one size for every game and as the drums turn.
        Caption(starts.machineCaption.orEmpty(), lines = MACHINE_CAPTION_LINES, color = PocketTheme.colors.PhosphorMuted)
        Caption(starts.modelCaption.orEmpty(), lines = MODEL_CAPTION_LINES, color = PocketTheme.colors.PhosphorMuted)
        val problem = starts.romProblem
        Caption(problem ?: starts.romCaption.orEmpty(), lines = ROM_CAPTION_LINES,
            color = if (problem != null) PocketTheme.colors.Amber else PocketTheme.colors.PhosphorMuted)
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

/** Between drums: three of the widest ("APPLE II", "400/800 NTSC", "ALTIRRAOS") fit a 360 dp phone. */
private val DRUM_GAP = 8.dp
