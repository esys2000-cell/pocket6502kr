package com.pocket6502.roms

import java.io.File
import java.security.MessageDigest

data class RomSpec(
    val canonicalName: String,
    val size: Long,
    val sha256: String,
    val models: Set<Int> = emptySet(),
    val requiredForFloppy: Boolean = false,
    val requiredForHardDisk: Boolean = false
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
    val specs = listOf(
        RomSpec(
            canonicalName = "Apple2.rom",
            size = 12_288,
            sha256 = "f34e573b9de203203ac4a8c6cab7ab0f974facf13c40bf6e362fbb92197199f9",
            models = setOf(0)
        ),
        RomSpec(
            canonicalName = "Apple2_Plus.rom",
            size = 12_288,
            sha256 = "fc3e9d41e9428534a883df5aa10eb55b73ea53d2fcbb3ee4f39bed1b07a82905",
            models = setOf(1)
        ),
        RomSpec(
            canonicalName = "Apple2e.rom",
            size = 16_384,
            sha256 = "1fb812584c6633fa16b77b20915986ed1178d1e6fc07a647f7ee8d4e6ab9d40b",
            models = setOf(2)
        ),
        RomSpec(
            canonicalName = "Apple2e_Enhanced.rom",
            size = 16_384,
            sha256 = "aab38a03ca8deabbb2f868733148c2efd6f655a59cd9c5d058ef3e0b7aa86a1a",
            models = setOf(3)
        ),
        RomSpec(
            canonicalName = "Apple2_Video.rom",
            size = 2_048,
            sha256 = "08f5d22230481019844492dde0a29a018cb193712a9e4a43770a3870608f28de",
            models = setOf(0, 1)
        ),
        RomSpec(
            canonicalName = "Apple2e_Enhanced_Video.rom",
            size = 4_096,
            sha256 = "52c3b87900ac939f6525402cab1ccfd8f8259290fc6df54da48fb4c98ae3ed0f",
            models = setOf(2, 3)
        ),
        RomSpec(
            canonicalName = "DISK2.rom",
            size = 256,
            sha256 = "de1e3e035878bab43d0af8fe38f5839c527e9548647036598ee6fe7ec74d2a7d",
            requiredForFloppy = true
        ),
        RomSpec(
            canonicalName = "DISK2-13sector.rom",
            size = 256,
            sha256 = "2d2599521fc5763d4e8c308c2ee7c5c4d5c93785b8fb9a4f7d0381dfd5eb60b6",
            requiredForFloppy = true
        ),
        RomSpec(
            canonicalName = "HDC-SmartPort.bin",
            size = 256,
            sha256 = "f7d8f6da8f2a7a09c51b7f3d55e624a6b0272055d8b74b0eab552b174579b9c7",
            requiredForHardDisk = true
        )
    )

    private val byLowercaseName = specs.associateBy { it.canonicalName.lowercase() }

    fun find(name: String?): RomSpec? = name
        ?.lowercase()
        ?.let(byLowercaseName::get)

    fun requiredFor(modelId: Int, hardDisk: Boolean): List<RomSpec> =
        specs.filter { spec ->
            modelId in spec.models ||
                spec.requiredForFloppy ||
                hardDisk && spec.requiredForHardDisk
        }

    fun statuses(cacheDir: File): List<RomStatus> =
        specs.map { spec ->
            RomStatus(spec, validate(File(cacheDir, spec.canonicalName), spec))
        }

    fun missingFor(cacheDir: File, modelId: Int, hardDisk: Boolean): List<RomStatus> =
        requiredFor(modelId, hardDisk).mapNotNull { spec ->
            val state = validate(File(cacheDir, spec.canonicalName), spec)
            RomStatus(spec, state).takeUnless { state == RomValidationState.VALID }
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
