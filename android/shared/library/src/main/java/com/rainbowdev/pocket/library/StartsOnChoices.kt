package com.rainbowdev.pocket.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.core.GameChoice
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.ModelFamily
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.design.components.ChoicePill
import com.rainbowdev.pocket.design.components.PopupButton
import com.rainbowdev.pocket.design.components.PopupButtons
import com.rainbowdev.pocket.design.components.PopupFrame
import com.rainbowdev.pocket.design.components.PopupTitle
import com.rainbowdev.pocket.design.components.widestOf
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.hintTarget
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.design.theme.phosphorClickable

/**
 * What ▶ BOOT starts a game on (BOOT_STARTS_ON_DESIGN.md): its FAMILY, MODEL
 * and ROM, each AUTO or the card's pick, or fixed when there's nothing to
 * choose. The card only matters to BOOT: a disk put in by hand starts on
 * whatever is running.
 */
internal class StartsOn(
    /** The card's machine, and why ([CardMachine]): FAMILY's choices are its families. */
    val card: CardMachine,
    /** The models BOOT can start it on ([LibraryGame.bootGroups]'), in SYS → MODEL's order: MODEL's choices. */
    val models: List<MachineModel>,
    /** The model chosen on the card, else AUTO. */
    val model: GameChoice<MachineModel>,
    /** The model BOOT starts it on now; null while its machine is unknown. */
    val startsOn: MachineModel?,
    /** AUTO's model, whatever is chosen ([LibraryGame.autoModel]); null while its machine is unknown. */
    val autoModel: MachineModel?,
    /** [startsOn]'s ROMs, in AUTO's order: ROM's choices; empty when it has none. */
    val roms: List<RomChoice>,
    /** The ROM chosen on the card, else AUTO. */
    val rom: GameChoice<RomChoice>,
    /** What the ROM choice comes to; null with nothing to say. */
    val romNote: RomNote?,
    /** AUTO's ROM on [startsOn], whatever is chosen; null when none of [roms] is there. */
    val autoRom: RomChoice?,
    /** The files in the ROM folder that give a ROM on [startsOn], any one enough. */
    private val romFiles: (RomChoice) -> List<String>
) {
    /** FAMILY's choices: the families its files could be for. */
    val families: List<ModelFamily> get() = card.families

    /** Whether each row has pills; a row that hasn't shows its one value, dimmed. */
    val canChooseFamily: Boolean get() = families.size > 1
    val canChooseModel: Boolean get() = models.size > 1 && startsOn != null
    val canChooseRom: Boolean get() = roms.isNotEmpty()
    val canChooseAny: Boolean get() = canChooseFamily || canChooseModel || canChooseRom

    /** The family BOOT starts it on; null while its machine is unknown. */
    val familyNow: ModelFamily? get() = card.group?.family

    /** FAMILY's pick: the family chosen for files of several families, else AUTO. */
    val family: GameChoice<ModelFamily>
        get() = if (card is CardMachine.Chosen && canChooseFamily) GameChoice.Own(card.group.family) else GameChoice.Default

    /** AUTO's family, whatever is chosen: what its files and catalog say; null while they can't tell. */
    private val autoFamily: ModelFamily?
        get() = ((card as? CardMachine.Chosen)?.auto ?: card).group?.family

    /** [rom] when it's one of [startsOn]'s: a ROM chosen for the IIgs says nothing on a II Plus. */
    private val romPicked: RomChoice? get() = (rom as? GameChoice.Own)?.value?.takeIf { it in roms }

    /** The page's line: the model BOOT starts it on, and a ROM chosen for it; or that BOOT asks. */
    val summary: String
        get() {
            val on = startsOn ?: return "asks which machine"
            return romPicked?.let { "${on.fullName} · ROM ${it.label}" } ?: on.fullName
        }

    /** AUTO's pills: what each comes to, lit or not, so a pill's words never change as another is tapped. */
    val familyAuto: String get() = "$AUTO · ${autoFamily?.title ?: UNKNOWN}"
    val modelAuto: String get() = "$AUTO · ${autoModel?.label ?: UNKNOWN}"
    val romAuto: String get() = "$AUTO · ${autoRom?.label ?: "NONE THERE"}"

    /** The rows' fixed values, when they have no pills. */
    val fixedFamily: String get() = familyNow?.title ?: UNKNOWN
    val fixedModel: String get() = startsOn?.label ?: UNKNOWN
    val fixedRom: String get() = if (startsOn == null) UNKNOWN else FIXED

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
}

/** [files] as a notice names them: "A.ROM", "A.ROM or B.ROM", "A.ROM, B.ROM or C.ROM". */
private fun either(files: List<String>): String =
    if (files.size < 2) files.joinToString() else files.dropLast(1).joinToString() + " or " + files.last()

/** Each row's first choice: what the game's files, its catalog and SYS → MODEL come to. */
private const val AUTO = "AUTO"

/** A card's machine when nothing told it apart (MR-c), on its tag and its page. */
internal const val UNKNOWN = "UNKNOWN"

/** A ROM that comes with its model, with nothing to choose. */
private const val FIXED = "FIXED"

/**
 * The page's line under ▶ BOOT, saying what it starts the game on:
 *
 *     ▶ BOOT uses Apple IIe Enhanced ›
 *
 * One control, a finger tall; it opens [StartsOnDialog] when anything can
 * be chosen.
 */
@Composable
internal fun StartsOnLine(starts: StartsOn, onOpen: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .heightIn(min = LINE_HEIGHT)
            .hintTarget(HintTarget.PAGE_STARTS_ON)
            .clip(RoundedCornerShape(5.dp))
            .then(if (starts.canChooseAny) Modifier.phosphorClickable(onClick = onOpen) else Modifier)
            .padding(end = 4.dp)
    ) {
        Text("▶ BOOT uses ", color = PocketTheme.colors.PhosphorMuted, fontFamily = PocketTheme.fontFamily,
            fontSize = 11.sp, maxLines = 1)
        Text(starts.summary, color = PocketTheme.colors.Phosphor, fontFamily = PocketTheme.fontFamily, fontSize = 12.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        if (starts.canChooseAny) {
            Text("›", color = PocketTheme.colors.Phosphor, fontFamily = PocketTheme.fontFamily, fontSize = 14.sp,
                modifier = Modifier.padding(start = 10.dp))
        }
    }
}

/**
 * ▶ BOOT STARTS IT ON: a row each for FAMILY, MODEL and ROM, their choices
 * as pills, the one in use lit, AUTO's always saying what it comes to. A tap keeps
 * the choice at once; a new model brings its own ROM row. A row with
 * nothing to choose shows its value, dimmed. DONE (or outside) closes it.
 */
@Composable
internal fun StartsOnDialog(
    starts: StartsOn,
    onFamily: (GameChoice<ModelFamily>) -> Unit,
    onModel: (GameChoice<MachineModel>) -> Unit,
    onRom: (GameChoice<RomChoice>) -> Unit,
    onDismiss: () -> Unit
) {
    PopupFrame(onDismiss = onDismiss) {
        PopupTitle("▶ BOOT STARTS IT ON")
        val titleWidth = widestOf(ROW_TITLES, titleStyle()) + TITLE_GAP
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 12.dp)) {
            SettingRow(FAMILY, titleWidth) {
                if (starts.canChooseFamily) Pills(starts.family, starts.families, starts.familyAuto, ModelFamily::title, onFamily)
                else Fixed(starts.fixedFamily)
            }
            SettingRow(MODEL, titleWidth) {
                if (starts.canChooseModel) Pills(starts.model, starts.models, starts.modelAuto, MachineModel::label, onModel)
                else Fixed(starts.fixedModel)
            }
            SettingRow(ROM, titleWidth) {
                if (starts.canChooseRom) Pills(starts.rom, starts.roms, starts.romAuto, RomChoice::label, onRom)
                else Fixed(starts.fixedRom)
            }
        }
        starts.romProblem?.let { problem ->
            Text(problem, color = PocketTheme.colors.Amber, fontFamily = PocketTheme.fontFamily, fontSize = 10.sp,
                lineHeight = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
        }
        PopupButtons {
            PopupButton("DONE", onClick = onDismiss)
        }
    }
}

/** A row: its [title] in a column [titleWidth] wide, its choices wrapping beside it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingRow(title: String, titleWidth: Dp, content: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
        Text(title, style = titleStyle(), color = PocketTheme.colors.PhosphorMuted, maxLines = 1,
            modifier = Modifier.width(titleWidth).padding(top = 10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f)) {
            content()
        }
    }
}

/** AUTO ([auto], what it comes to) and each of [choices], [chosen] lit; a tap is [onPick]. */
@Composable
private fun <T> Pills(chosen: GameChoice<T>, choices: List<T>, auto: String, name: (T) -> String, onPick: (GameChoice<T>) -> Unit) {
    ChoicePill(auto, chosen = chosen is GameChoice.Default) { onPick(GameChoice.Default) }
    choices.forEach { choice ->
        ChoicePill(name(choice), chosen = chosen == GameChoice.Own(choice)) { onPick(GameChoice.Own(choice)) }
    }
}

/** A row's one value, dimmed: there's nothing to choose. */
@Composable
private fun Fixed(value: String) {
    Text(value, color = PocketTheme.colors.PhosphorMuted, fontFamily = PocketTheme.fontFamily, fontSize = 12.sp,
        modifier = Modifier.padding(top = 10.dp))
}

@Composable
private fun titleStyle() = TextStyle(fontFamily = PocketTheme.fontFamily, fontSize = 11.sp)

/** The rows' names, in the dialog's order. */
private const val FAMILY = "FAMILY"
private const val MODEL = "MODEL"
private const val ROM = "ROM"
private val ROW_TITLES = listOf(FAMILY, MODEL, ROM)

/** Between a row's name and its pills. */
private val TITLE_GAP = 8.dp

/** The page's line: a finger tall. */
private val LINE_HEIGHT = 40.dp
