package com.pocket6502.roms

import java.io.File
import java.security.MessageDigest

data class RomSpec(
    val canonicalName: String,
    val size: Long,
    val sha256: String,
    val models: Set<Int> = emptySet(),
    val requiredForFloppy: Boolean = false,
    val requiredForHardDisk: Boolean = false,
    /**
     * ROMs with the same group are alternatives: a model needs only one of
     * them (the IIgs runs with ROM 01 or ROM 03).
     */
    val anyOfGroup: String? = null,
    /**
     * Built into bundled builds (AppleWin's own copy). The IIgs ROMs never
     * are: KEGS reads them from the ROM folder.
     */
    val bundled: Boolean = false
)

data class RomStatus(
    val spec: RomSpec,
    val state: RomValidationState
)

enum class RomValidationState {
    MISSING,
    INVALID_SIZE,
    INVALID_HASH,
    VALID
}

object RomCatalog {
    /**
     * [com.pocket6502.core.AppleModel.IIGS]'s id; it runs on KEGS, which needs none of AppleWin's ROMs.
     * A copy, as `roms` can't depend on `core` (`core` depends on `roms`); a test keeps them equal.
     */
    private const val IIGS_MODEL_ID = 4
    private const val IIGS_GROUP = "iigs"

    val specs = listOf(
        RomSpec(
            canonicalName = "Apple2.rom",
            size = 12_288,
            sha256 = "f34e573b9de203203ac4a8c6cab7ab0f974facf13c40bf6e362fbb92197199f9",
            models = setOf(0),
            bundled = true
        ),
        RomSpec(
            canonicalName = "Apple2_Plus.rom",
            size = 12_288,
            sha256 = "fc3e9d41e9428534a883df5aa10eb55b73ea53d2fcbb3ee4f39bed1b07a82905",
            models = setOf(1),
            bundled = true
        ),
        RomSpec(
            canonicalName = "Apple2e.rom",
            size = 16_384,
            sha256 = "1fb812584c6633fa16b77b20915986ed1178d1e6fc07a647f7ee8d4e6ab9d40b",
            models = setOf(2),
            bundled = true
        ),
        RomSpec(
            canonicalName = "Apple2e_Enhanced.rom",
            size = 16_384,
            sha256 = "aab38a03ca8deabbb2f868733148c2efd6f655a59cd9c5d058ef3e0b7aa86a1a",
            models = setOf(3),
            bundled = true
        ),
        RomSpec(
            canonicalName = "Apple2_Video.rom",
            size = 2_048,
            sha256 = "08f5d22230481019844492dde0a29a018cb193712a9e4a43770a3870608f28de",
            models = setOf(0, 1),
            bundled = true
        ),
        RomSpec(
            canonicalName = "Apple2e_Enhanced_Video.rom",
            size = 4_096,
            sha256 = "52c3b87900ac939f6525402cab1ccfd8f8259290fc6df54da48fb4c98ae3ed0f",
            models = setOf(2, 3),
            bundled = true
        ),
        RomSpec(
            canonicalName = "DISK2.rom",
            size = 256,
            sha256 = "de1e3e035878bab43d0af8fe38f5839c527e9548647036598ee6fe7ec74d2a7d",
            requiredForFloppy = true,
            bundled = true
        ),
        RomSpec(
            canonicalName = "DISK2-13sector.rom",
            size = 256,
            sha256 = "2d2599521fc5763d4e8c308c2ee7c5c4d5c93785b8fb9a4f7d0381dfd5eb60b6",
            requiredForFloppy = true,
            bundled = true
        ),
        RomSpec(
            canonicalName = "HDC-SmartPort.bin",
            size = 256,
            sha256 = "f7d8f6da8f2a7a09c51b7f3d55e624a6b0272055d8b74b0eab552b174579b9c7",
            requiredForHardDisk = true,
            bundled = true
        ),
        // Apple IIgs ROMs, as KEGS loads them (the 128 KB ROM 01 and the 256 KB ROM 03).
        RomSpec(
            canonicalName = IigsRom.ROM_03.fileName,
            size = 262_144,
            sha256 = "01398a51b3aa16c40bb3d5df43494316cc12eebb87871712cecc396e1beb2df8",
            models = setOf(IIGS_MODEL_ID),
            anyOfGroup = IIGS_GROUP
        ),
        RomSpec(
            canonicalName = IigsRom.ROM_01.fileName,
            size = 131_072,
            sha256 = "34cd454c6201bfd26839d6ace2ff6b1231e09d6279e49b4890311756dc3825fb",
            models = setOf(IIGS_MODEL_ID),
            anyOfGroup = IIGS_GROUP
        )
    )

    private val byLowercaseName = specs.associateBy { it.canonicalName.lowercase() }

    fun find(name: String?): RomSpec? = name
        ?.lowercase()
        ?.let(byLowercaseName::get)

    /**
     * The ROMs [modelId] needs to start. On the IIgs either ROM will do,
     * unless [iigsRom] says which (a game card's choice): then only that one.
     */
    fun requiredFor(modelId: Int, hardDisk: Boolean, iigsRom: IigsRom? = null): List<RomSpec> =
        specs.filter { spec ->
            when {
                modelId == IIGS_MODEL_ID ->
                    isIigs(spec) && (iigsRom == null || spec.canonicalName == iigsRom.fileName)
                else -> modelId in spec.models || spec.requiredForFloppy || hardDisk && spec.requiredForHardDisk
            }
        }

    /** The model ids a ROM is for include the IIgs. */
    fun isIigs(spec: RomSpec): Boolean = IIGS_MODEL_ID in spec.models

    fun statuses(cacheDir: File): List<RomStatus> =
        specs.map { spec ->
            RomStatus(spec, validate(File(cacheDir, spec.canonicalName), spec))
        }

    /** The required ROMs that aren't valid; a group counts as there when one of it is valid. */
    fun missingFor(cacheDir: File, modelId: Int, hardDisk: Boolean, iigsRom: IigsRom? = null): List<RomStatus> =
        missingAmong(requiredFor(modelId, hardDisk, iigsRom).map { spec ->
            RomStatus(spec, validate(File(cacheDir, spec.canonicalName), spec))
        })

    /**
     * Whether [modelId] can start from floppies with the ROMs in [statuses]
     * (the ROM screen's list; a ROM not in it counts as missing) and, in a
     * [bundledBuild], the ones built in.
     */
    fun readyFor(modelId: Int, statuses: List<RomStatus>, bundledBuild: Boolean): Boolean {
        val byName = statuses.associateBy { it.spec.canonicalName }
        return missingAmong(requiredFor(modelId, hardDisk = false).map { spec ->
            if (bundledBuild && spec.bundled) RomStatus(spec, RomValidationState.VALID)
            else byName[spec.canonicalName] ?: RomStatus(spec, RomValidationState.MISSING)
        }).isEmpty()
    }

    /** Whether a [bundledBuild] has every ROM [modelId] needs built in, so it needs no ROM folder. */
    fun allBuiltIn(modelId: Int, hardDisk: Boolean, bundledBuild: Boolean): Boolean =
        bundledBuild && requiredFor(modelId, hardDisk).all { it.bundled }

    /** Of the required ROMs [checked], the ones still missing (see [RomSpec.anyOfGroup]). */
    internal fun missingAmong(checked: List<RomStatus>): List<RomStatus> {
        val groupsPresent = checked
            .filter { it.state == RomValidationState.VALID }
            .mapNotNull { it.spec.anyOfGroup }
            .toSet()
        return checked.filter {
            it.state != RomValidationState.VALID && it.spec.anyOfGroup !in groupsPresent
        }
    }

    fun validate(file: File, spec: RomSpec): RomValidationState {
        if (!file.isFile) return RomValidationState.MISSING
        if (file.length() != spec.size) return RomValidationState.INVALID_SIZE
        return if (sha256(file) == spec.sha256) {
            RomValidationState.VALID
        } else {
            RomValidationState.INVALID_HASH
        }
    }

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
