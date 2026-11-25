package com.rainbowdev.pocket.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.core.GameChoice
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.design.components.DialogChoice
import com.rainbowdev.pocket.design.components.DialogFrame
import com.rainbowdev.pocket.design.components.widestOf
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
    /** The card's machine, and why ([CardMachine]): MACHINE's choices are its candidates. */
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
    /** Whether its line opens a list; one that can't shows its one value, dimmed. */
    val canChooseMachine: Boolean get() = card.canChoose
    val canChooseModel: Boolean get() = models.size > 1 && startsOn != null
    val canChooseRom: Boolean get() = roms.isNotEmpty()

    /** The machine its files are for, shown when MACHINE can't be chosen; null while it's unknown. */
    val machineNow: ModelGroup? get() = (card as? CardMachine.Decided)?.group

    /** MODEL when it can't be chosen: the machine's one model, unknown with the machine. */
    val fixedModel: String get() = startsOn?.label ?: UNKNOWN

    /** ROM when it can't be chosen: the model's own, unknown with the machine. */
    val fixedRom: String get() = if (startsOn == null) UNKNOWN else FIXED

    /** MACHINE's choices after AUTO: the machines its files could be for. */
    val machines: List<ModelGroup> get() = card.candidates

    /** The machine chosen on the page, else AUTO. */
    val machine: GameChoice<ModelGroup>
        get() = if (card is CardMachine.Chosen) GameChoice.Own(card.group) else GameChoice.Default

    /** MODEL's default: AUTO when the catalog names the game's model (Pocket6502 picks it), else SYS. */
    val modelDefault: String get() = if (catalogModel != null) AUTO else SYS

    /** What MACHINE's AUTO comes to, under it in the list while it's in use; null once a machine is chosen. */
    val machineAutoIs: String?
        get() = when (card) {
            is CardMachine.Chosen -> null
            is CardMachine.Unknown -> "BOOT asks which"
            is CardMachine.Decided -> card.group.title
        }

    /** What MODEL's default ([modelDefault]) comes to while it's in use; null once a model is chosen. */
    val modelDefaultIs: String? get() = startsOn?.label?.takeIf { model is GameChoice.Default }

    /** What ROM's AUTO comes to while it's in use; null once a ROM is chosen. */
    val romAutoIs: String?
        get() = if (rom is GameChoice.Own) null else romNote?.rom?.title ?: "None in your ROM folder"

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

    /** Whether [part]'s line opens its list. */
    fun canChoose(part: StartsOnPart): Boolean = when (part) {
        StartsOnPart.MACHINE -> canChooseMachine
        StartsOnPart.MODEL -> canChooseModel
        StartsOnPart.ROM -> canChooseRom
    }
}

/** The three things a game starts on, each a line on its page and a list of its own. */
internal enum class StartsOnPart(val title: String) { MACHINE("MACHINE"), MODEL("MODEL"), ROM("ROM") }

/** [files] as a notice names them: "A.ROM", "A.ROM or B.ROM", "A.ROM, B.ROM or C.ROM". */
private fun either(files: List<String>): String =
    if (files.size < 2) files.joinToString() else files.dropLast(1).joinToString() + " or " + files.last()

/** The default choices: SYS follows SYS → MODEL; AUTO is Pocket6502's pick, the model the game's catalog names or the ROM it chooses. */
private const val SYS = "SYS"
private const val AUTO = "AUTO"

/** A card's machine when nothing told it apart (MR-c), on its tag and its page. */
internal const val UNKNOWN = "UNKNOWN"

/** A ROM that comes with its model, with nothing to choose. */
private const val FIXED = "FIXED"

/**
 * What BOOT starts a game on, among its page's details: always the same
 * three lines, their values lined up, a fixed one dimmed:
 *
 *     MACHINE  ATARI 8-BIT
 *     MODEL    SYS · 130XE             ›
 *     ROM      AUTO · Atari's own OS   ›
 *
 * A line that can be chosen ends in › and opens its list ([StartsOnChoice]).
 * A value too long for the screen is cut short with "…".
 */
@Composable
internal fun StartsOnLines(starts: StartsOn, onOpen: (StartsOnPart) -> Unit) {
    val titleWidth = widestOf(StartsOnPart.entries.map { it.title }, titleStyle()) + TITLE_GAP
    Column(Modifier.hintTarget(HintTarget.PAGE_STARTS_ON)) {
        choiceRows(starts).forEach { row ->
            val opens = starts.canChoose(row.part)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .then(if (opens) Modifier.phosphorClickable { onOpen(row.part) } else Modifier)
                    .padding(vertical = 2.dp)
            ) {
                Text(row.part.title, style = titleStyle(), color = PocketTheme.colors.PhosphorMuted, maxLines = 1,
                    modifier = Modifier.width(titleWidth))
                Text(row.value, color = if (opens) PocketTheme.colors.Phosphor else PocketTheme.colors.PhosphorMuted,
                    fontFamily = PocketTheme.fontFamily, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false))
                if (opens) {
                    Text("›", color = PocketTheme.colors.Phosphor, fontFamily = PocketTheme.fontFamily, fontSize = 13.sp,
                        modifier = Modifier.padding(start = 10.dp))
                }
            }
        }
    }
}

/** One of the three lines: [value] as it reads now. */
private class LineValue(val part: StartsOnPart, val value: String)

/** The three lines' values: a choice with what it comes to, or the one fixed value. */
private fun choiceRows(starts: StartsOn): List<LineValue> = listOf(
    LineValue(StartsOnPart.MACHINE, if (!starts.canChooseMachine) starts.machineNow?.title ?: UNKNOWN else when (val card = starts.card) {
        is CardMachine.Chosen -> "${card.group.title} · YOUR PICK"
        is CardMachine.Unknown -> "$AUTO · $UNKNOWN"
        is CardMachine.Decided -> "$AUTO · ${card.group.title}"
    }),
    LineValue(StartsOnPart.MODEL, starts.startsOn?.takeIf { starts.canChooseModel }?.let { on ->
        when (starts.model) {
            GameChoice.Default -> "${starts.modelDefault} · ${on.label}"
            is GameChoice.Own -> on.label
        }
    } ?: starts.fixedModel),
    LineValue(StartsOnPart.ROM, if (!starts.canChooseRom) starts.fixedRom else starts.romNote.let { note ->
        when {
            note == null -> AUTO
            note.auto -> "$AUTO · ${note.rom.title}"
            else -> note.rom.title
        }
    })
)

/**
 * [part]'s list: its default (AUTO, or SYS for a model), with what it comes
 * to under it while it's in use, then its choices, the one in use marked.
 * A tap keeps the choice and closes the list; the page's lines then show
 * what it changed (a machine brings its own models and ROMs).
 */
@Composable
internal fun StartsOnChoice(
    starts: StartsOn,
    part: StartsOnPart,
    onMachine: (GameChoice<ModelGroup>) -> Unit,
    onModel: (GameChoice<MachineModel>) -> Unit,
    onRom: (GameChoice<RomChoice>) -> Unit,
    onDismiss: () -> Unit
) {
    DialogFrame(part.title, onDismiss = onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            when (part) {
                StartsOnPart.MACHINE -> Choices(starts.machine, starts.machines, AUTO, starts.machineAutoIs, ModelGroup::title, onMachine, onDismiss)
                StartsOnPart.MODEL -> Choices(starts.model, starts.models, starts.modelDefault, starts.modelDefaultIs, MachineModel::label, onModel, onDismiss)
                StartsOnPart.ROM -> Choices(starts.rom, starts.roms, AUTO, starts.romAutoIs, RomChoice::label, onRom, onDismiss)
            }
        }
    }
}

/** The default ([default], [defaultIs] under it) and each of [choices]; [chosen] marked. */
@Composable
private fun <T> Choices(
    chosen: GameChoice<T>,
    choices: List<T>,
    default: String,
    defaultIs: String?,
    name: (T) -> String,
    onPick: (GameChoice<T>) -> Unit,
    onDone: () -> Unit
) {
    DialogChoice(default, sub = defaultIs, chosen = chosen is GameChoice.Default) { onPick(GameChoice.Default); onDone() }
    choices.forEach { choice ->
        DialogChoice(name(choice), chosen = chosen == GameChoice.Own(choice)) { onPick(GameChoice.Own(choice)); onDone() }
    }
}

@Composable
private fun titleStyle() = TextStyle(fontFamily = PocketTheme.fontFamily, fontSize = 10.sp)

/** Between a line's title and its value. */
private val TITLE_GAP = 6.dp
