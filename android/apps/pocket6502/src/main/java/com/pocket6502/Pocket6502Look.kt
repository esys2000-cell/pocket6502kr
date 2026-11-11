package com.pocket6502

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.rainbowdev.pocket.design.theme.PocketColors

/** Pocket6502's colours: a green phosphor screen. */
val Pocket6502Palette = PocketColors(
    Background = Color(0xFF030704),
    Panel = Color(0xF2070E08),
    PanelRaised = Color(0xFF0B160D),
    Phosphor = Color(0xFF4DFF5B),
    PhosphorBright = Color(0xFFE3FFE5),
    PhosphorDim = Color(0xFF197A2A),
    PhosphorMuted = Color(0xFF4E8A56),
    ActiveFill = Color(0x4D33FF4A),
    Amber = Color(0xFFFFC857),
    Silver = Color(0xFFC9D3DD),
    Error = Color(0xFFFF6262),
    Divider = Color(0xFF12391A),
    DarkPanel = Color(0xFF0A2A0A),
    DarkPanelDeep = Color(0xFF0A1A0A),
    DarkSurface = Color(0xFF0A0A0A),
    Border = Color(0xFF2A4A2A),
    BorderMuted = Color(0xFF2A2A2A),
    Overlay = Color(0xCC000000),
    Warning = Color(0xFFFFCC55),
    ErrorDark = Color(0xFFAA4444),
    ErrorPanel = Color(0xFF774444),
    ErrorPanelBg = Color(0xFF2A1A1A),
    Success = Color(0xFF66FF88),
    SuccessDim = Color(0xFF33BB66),
    InvalidText = Color(0xFFFF7777),
    InvalidBg = Color(0xFF301515),
    DiskWoz = Color(0xFFAA55CC),
    DiskHdv = Color(0xFF33AAAA),
    Disk2mg = Color(0xFF55AA55),
    DiskNib = Color(0xFFAA7733),
    DiskZip = Color(0xFF6688BB),
    DiskOther = Color(0xFFAA8833),
    EditorBg = Color(0xFF040C06),
    EditorSurface = Color(0xFF161616),
    EditorBorder = Color(0xFF1A3A1A),
    ButtonHover = Color(0xFF3F5549),
    ButtonActive = Color(0xFF496358),
    ButtonLabel = Color(0xFF191812),
    ButtonLabelDim = Color(0xFF4D483B),
    RomWarning = Color(0xFFDCB450),
    RomError = Color(0xFFCC5555),
    RomErrorDark = Color(0xFFAA5555),
    RomErrorDeep = Color(0xFF883333),
    CardBadgeStrip = Color(0xFF050A06),
    FolderCardBg = Color(0xFF151B10),
    MachineTab = Color(0xFFC78BFF),
    AsimovCountText = Color(0xFF88AA88),
    AsimovProgress = Color(0xFF2E7D4F),
    AsimovRowFailed = Color(0xFF2A1616),
    AsimovRowQueued = Color(0xFF161E2A),
    AsimovIconFailed = Color(0xFFAA3333),
    AsimovIconDoneBg = Color(0xFF0A1A0A),
    AsimovIconFailedBg = Color(0xFF1A0A0A),
    AsimovIconQueuedBg = Color(0xFF0A1020),
    AsimovIconIdleBg = Color(0xFF0A1A2A),
    CoverPalette = listOf(
        Color(0xFF13233F) to Color(0xFF9CC4FF), // blue
        Color(0xFF3A1C12) to Color(0xFFFFB38A), // rust
        Color(0xFF2A1236) to Color(0xFFE2A8FF), // purple
        Color(0xFF12301C) to Color(0xFF8CFFA8), // green
        Color(0xFF33300F) to Color(0xFFFFE58A), // gold
        Color(0xFF0F2E33) to Color(0xFF8AF2FF), // teal
        Color(0xFF361221) to Color(0xFFFF9CC0), // pink
        Color(0xFF26261E) to Color(0xFFE8E2C8)  // stone
    )
)

/** Pocket6502's font: Phosphor II, the Apple II's characters. */
val Pocket6502Font: FontFamily = FontFamily(Font(R.font.phosphor_ii))
