package com.pocket6502.core

import com.pocket6502.roms.RomCatalog
import com.pocket6502.roms.RomKind
import com.pocket6502.roms.RomSpec

/**
 * The ROMs Pocket6502's models start from: AppleWin's for the II and IIe
 * (built into bundled builds), and the IIgs's two for KEGS, which reads
 * them from the ROM folder.
 */
object AppleRoms {
    private fun ids(vararg models: AppleModel): Set<Int> = models.mapTo(HashSet()) { it.storedId }
    private val appleII: Set<Int> = AppleModel.entries.filter { it.isAppleII }.mapTo(HashSet()) { it.storedId }

    val catalog = RomCatalog(listOf(
        RomSpec(
            canonicalName = "Apple2.rom",
            size = 12_288,
            sha256 = "f34e573b9de203203ac4a8c6cab7ab0f974facf13c40bf6e362fbb92197199f9",
            models = ids(AppleModel.II),
            usage = "APPLE II",
            kind = RomKind.MACHINE,
            bundled = true
        ),
        RomSpec(
            canonicalName = "Apple2_Plus.rom",
            size = 12_288,
            sha256 = "fc3e9d41e9428534a883df5aa10eb55b73ea53d2fcbb3ee4f39bed1b07a82905",
            models = ids(AppleModel.II_PLUS),
            usage = "APPLE II PLUS",
            kind = RomKind.MACHINE,
            bundled = true
        ),
        RomSpec(
            canonicalName = "Apple2e.rom",
            size = 16_384,
            sha256 = "1fb812584c6633fa16b77b20915986ed1178d1e6fc07a647f7ee8d4e6ab9d40b",
            models = ids(AppleModel.IIE_ORIGINAL),
            usage = "IIe ORIGINAL",
            kind = RomKind.MACHINE,
            bundled = true
        ),
        RomSpec(
            canonicalName = "Apple2e_Enhanced.rom",
            size = 16_384,
            sha256 = "aab38a03ca8deabbb2f868733148c2efd6f655a59cd9c5d058ef3e0b7aa86a1a",
            models = ids(AppleModel.IIE_ENHANCED),
            usage = "IIe ENHANCED",
            kind = RomKind.MACHINE,
            bundled = true
        ),
        RomSpec(
            canonicalName = "Apple2_Video.rom",
            size = 2_048,
            sha256 = "08f5d22230481019844492dde0a29a018cb193712a9e4a43770a3870608f28de",
            models = ids(AppleModel.II, AppleModel.II_PLUS),
            usage = "APPLE II / II PLUS",
            kind = RomKind.CHARACTER,
            bundled = true
        ),
        RomSpec(
            canonicalName = "Apple2e_Enhanced_Video.rom",
            size = 4_096,
            sha256 = "52c3b87900ac939f6525402cab1ccfd8f8259290fc6df54da48fb4c98ae3ed0f",
            models = ids(AppleModel.IIE_ORIGINAL, AppleModel.IIE_ENHANCED),
            usage = "IIe ORIGINAL / IIe ENHANCED",
            kind = RomKind.CHARACTER,
            bundled = true
        ),
        RomSpec(
            canonicalName = "DISK2.rom",
            size = 256,
            sha256 = "de1e3e035878bab43d0af8fe38f5839c527e9548647036598ee6fe7ec74d2a7d",
            models = appleII,
            usage = "II AND IIe · FLOPPY",
            kind = RomKind.FIRMWARE,
            bundled = true
        ),
        RomSpec(
            canonicalName = "DISK2-13sector.rom",
            size = 256,
            sha256 = "2d2599521fc5763d4e8c308c2ee7c5c4d5c93785b8fb9a4f7d0381dfd5eb60b6",
            models = appleII,
            usage = "II AND IIe · FLOPPY",
            kind = RomKind.FIRMWARE,
            bundled = true
        ),
        RomSpec(
            canonicalName = "HDC-SmartPort.bin",
            size = 256,
            sha256 = "f7d8f6da8f2a7a09c51b7f3d55e624a6b0272055d8b74b0eab552b174579b9c7",
            models = appleII,
            usage = "II AND IIe · HARD DISK",
            kind = RomKind.FIRMWARE,
            forSlot = AppleSlots.HD.id.number,
            bundled = true
        ),
        // Apple IIgs ROMs, as KEGS loads them (the 128 KB ROM 01 and the 256 KB ROM 03).
        RomSpec(
            canonicalName = IigsRom.ROM_03.fileName,
            size = 262_144,
            sha256 = "01398a51b3aa16c40bb3d5df43494316cc12eebb87871712cecc396e1beb2df8",
            models = ids(AppleModel.IIGS),
            usage = "APPLE IIgs · ROM 03",
            kind = RomKind.MACHINE,
            choice = IigsRom.ROM_03
        ),
        RomSpec(
            canonicalName = IigsRom.ROM_01.fileName,
            size = 131_072,
            sha256 = "34cd454c6201bfd26839d6ace2ff6b1231e09d6279e49b4890311756dc3825fb",
            models = ids(AppleModel.IIGS),
            usage = "APPLE IIgs · ROM 01",
            kind = RomKind.MACHINE,
            choice = IigsRom.ROM_01
        )
    ))
}
