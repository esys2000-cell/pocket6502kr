package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.atari.AtariSlots.CARTRIDGE
import com.rainbowdev.pocket.atari.AtariSlots.D1
import com.rainbowdev.pocket.atari.AtariSlots.PROGRAM
import com.rainbowdev.pocket.atari.AtariSlots.TAPE
import com.rainbowdev.pocket.core.ControlPorts
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.PortOccupant
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.StartProblem
import com.rainbowdev.pocket.core.engineStart
import com.rainbowdev.pocket.libretro.GamePlan
import com.rainbowdev.pocket.libretro.LibretroGame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** A start as libretro-atari800's game: the file it loads, the disk that swaps, and the options ([AtariMachine]). */
class AtariMachineTest {
    @get:Rule val folders = TemporaryFolder()

    private val machine = AtariMachine()

    // Each start's own empty folder, as the engine gives it.
    private fun plan(media: Map<SlotId, String>, model: MachineModel = AtariModel.XE_130, romDirectory: String? = null, os: AtariOs? = null): GamePlan =
        machine.game(engineStart(model = model, media = media, romDirectory = romDirectory, romChoice = os), folders.newFolder())

    private fun ready(media: Map<SlotId, String>, model: MachineModel = AtariModel.XE_130): LibretroGame =
        (plan(media, model) as GamePlan.Ready).game

    private fun refusal(media: Map<SlotId, String>): String =
        ((plan(media) as GamePlan.CantStart).problem as StartProblem.Failed).reason

    @Test
    fun withNothingInTheAtariStartsBareAtBasic() {
        val game = ready(emptyMap())
        assertEquals("an empty list: the core starts bare (patch 0003)", "", File(game.content).readText())
        assertEquals("enabled", game.options["atari800_internalbasic"])
        assertEquals("D1 takes a disk during play", D1.id, game.swap?.slot)
    }

    @Test
    fun aDiskIsTheCoresListAndBootsWithBasicOut() {
        val game = ready(mapOf(D1.id to DISK))
        assertEquals("$DISK\n", File(game.content).readText())
        assertEquals("as if OPTION were held (A-c)", "disabled", game.options["atari800_internalbasic"])
        assertEquals("enabled", game.options["atari800_sioaccel"])
        assertNull("it's the list itself", game.swap?.inAfterLoad)
    }

    @Test
    fun aCartridgeOrProgramIsTheCoresGameAndD1sDiskGoesInAfter() {
        for (slot in listOf(CARTRIDGE, PROGRAM)) {
            val file = if (slot == CARTRIDGE) CART else XEX
            val game = ready(mapOf(slot.id to file, D1.id to DISK))
            assertEquals(file, game.content)
            assertEquals("${slot.label}: the disk goes in once the core has loaded", DISK, game.swap?.inAfterLoad)
        }
    }

    @Test
    fun startAProgramRunsItsFileOffD1sDiskWithTheDiskLeftInD1() {
        val program = AtariPrograms.xex("SECOND")
        val disk = folders.newFile("pack.atr").apply {
            writeBytes(AtariPrograms.dosDisk(listOf("FIRST.COM" to AtariPrograms.xex("FIRST"), "SECOND.COM" to program)))
        }.path
        val plan = machine.game(engineStart(model = AtariModel.XE_130, media = mapOf(D1.id to disk),
            familyStart = AtariStart("SECOND.COM", "Second")), folders.newFolder())
        val game = (plan as GamePlan.Ready).game
        assertTrue("the core loads the program taken off the disk", File(game.content).readBytes().contentEquals(program))
        assertEquals("the disk goes in once the program has loaded", disk, game.swap?.inAfterLoad)
    }

    private fun dosDiskWith(vararg files: Pair<String, ByteArray>): String =
        folders.newFile("pack.atr").apply {
            writeBytes(AtariPrograms.dosDisk(listOf("DOS.SYS" to AtariPrograms.dosSys()) + files))
        }.path

    private fun started(disk: String, file: String): GamePlan.Ready =
        machine.game(engineStart(model = AtariModel.XE_130, media = mapOf(D1.id to disk), familyStart = AtariStart(file, "Its title")),
            folders.newFolder()) as GamePlan.Ready

    @Test
    fun startAProgramOnADiskWithItsDosBootsTheDiskWithDosLoadingIt() {
        val disk = dosDiskWith("AUTORUN.SYS" to AtariPrograms.xex("MENU"), "SECOND.COM" to AtariPrograms.xex("SECOND"))
        val plan = started(disk, "SECOND.COM")
        assertEquals("the core boots D1's disk", listOf(disk), File(plan.game.content).readLines())
        assertTrue("D1 reads DOS.SYS naming the program", plan.game.sectorReads.isNotEmpty())
        assertEquals("disabled", plan.game.options["atari800_internalbasic"])
        assertNull("nothing to type: DOS loads it", plan.typed)
    }

    @Test
    fun startAProgramOfBasicsBootsWithBasicInAndTypesRunAtReady() {
        val disk = dosDiskWith("AUTORUN.SYS" to AtariPrograms.xex("MENU"), "HELLO.BAS" to AtariPrograms.basic("HELLO"))
        val plan = started(disk, "HELLO.BAS")
        assertEquals(listOf(disk), File(plan.game.content).readLines())
        assertTrue("D1 reads DOS.SYS loading nothing", plan.game.sectorReads.isNotEmpty())
        assertEquals("enabled", plan.game.options["atari800_internalbasic"])
        val typed = checkNotNull(plan.typed) { "RUN is typed" }
        assertEquals("READY", typed.waitFor)
        assertEquals("RUN \"D:HELLO.BAS\"\u009B", String(typed.keys, Charsets.ISO_8859_1))
    }

    @Test
    fun startAProgramNotOnTheDiskIsRefused() {
        val disk = folders.newFile("pack.atr").apply { writeBytes(AtariPrograms.dosDisk(listOf("FIRST.COM" to AtariPrograms.xex("FIRST")))) }.path
        val plan = machine.game(engineStart(model = AtariModel.XE_130, media = mapOf(D1.id to disk),
            familyStart = AtariStart("GONE.COM", "Gone")), folders.newFolder())
        assertEquals("Gone (GONE.COM) can't be started from the disk in D1.", ((plan as GamePlan.CantStart).problem as StartProblem.Failed).reason)
    }

    @Test
    fun aTapeLoadsAtItsOwnSpeedWithStartHeldAndNothingToSwap() {
        val game = ready(mapOf(TAPE.id to CAS))
        assertEquals(CAS, game.content)
        assertEquals("enabled", game.options["atari800_cassboot"])
        assertEquals("the core's fast tape misses AltirraOS's boot", "disabled", game.options["atari800_sioaccel"])
        assertNull("a disk would take the tape out of the core's one list", game.swap)
    }

    @Test
    fun everyTapeGoesIntoTheRecorderDuringPlay() {
        val deck = checkNotNull(machine.tapeDeck) { "the Atari has a tape recorder" }
        assertEquals(TAPE.id, deck.slot)
        assertTrue("a tape is a cassette in the recorder", deck.takes("/games/frogger.cas"))
        assertFalse("a disk goes in D1, not the recorder", deck.takes("/games/frogger.atr"))
    }

    @Test
    fun aCopyProtectedDiskIsReadAtTheDrivesOwnTiming() {
        assertEquals("disabled", ready(mapOf(D1.id to "/games/Protected.atx")).options["atari800_sioaccel"])
    }

    @Test
    fun theModelIsTheCoresMachineAndTv() {
        val pal = ready(emptyMap(), AtariModel.XL_800).options
        assertEquals("800XL (64K)", pal["atari800_system"])
        assertEquals("PAL", pal["atari800_ntscpal"])
        val ntsc = ready(emptyMap(), AtariModel.ORIGINAL_800_NTSC).options
        assertEquals("400/800 (OS B)", ntsc["atari800_system"])
        assertEquals("NTSC", ntsc["atari800_ntscpal"])
    }

    @Test
    fun theCoreChoosesTheOsAndBasicAndNothingIsDrawnOverThePicture() {
        val options = ready(emptyMap()).options
        assertEquals("the player's own, else Altirra's", "auto", options["atari800_os_xl"])
        assertEquals("auto", options["atari800_os_800"])
        assertEquals("auto", options["atari800_basic_version"])
        assertEquals("disabled", options["atari800_show_diskled"])
        assertEquals("the Atari's whole screen", "336x240", options["atari800_resolution"])
    }

    @Test
    fun thePlayersOwnRomsGoInTheCoresSystemFolderAndNothingElse() {
        val roms = folders.newFolder("roms")
        listOf(AtariRoms.XL_OS, AtariRoms.BASIC).forEach { File(roms, it.canonicalName).writeText(it.usage) }
        File(roms, "Apple2.rom").writeText("not the Atari's")
        val game = (plan(emptyMap(), romDirectory = roms.path) as GamePlan.Ready).game
        assertEquals(setOf("ATARIXL.ROM", "ATARIBAS.ROM"), File(game.systemFolder).list().orEmpty().toSet())
        val none = (plan(emptyMap()) as GamePlan.Ready).game
        assertEquals("no ROM folder: the core's own", emptySet<String>(), File(none.systemFolder).list().orEmpty().toSet())
    }

    @Test
    fun aGameOnTheAltirraOsGetsNoneOfAtarisOsButKeepsAtariBasic() {
        val roms = folders.newFolder("roms")
        listOf(AtariRoms.XL_OS, AtariRoms.XE_OS, AtariRoms.BASIC).forEach { File(roms, it.canonicalName).writeText(it.usage) }
        fun system(os: AtariOs) = File((plan(emptyMap(), romDirectory = roms.path, os = os) as GamePlan.Ready).game.systemFolder).list().orEmpty().toSet()
        assertEquals("the core falls back to the AltirraOS", setOf("ATARIBAS.ROM"), system(AtariOs.ALTIRRA))
        assertEquals(setOf("ATARIXL.ROM", "ATARIXE.ROM", "ATARIBAS.ROM"), system(AtariOs.ATARI))
    }

    @Test
    fun whatCantGoInTogetherIsRefusedSayingWhy() {
        assertTrue(refusal(mapOf(CARTRIDGE.id to CART, PROGRAM.id to XEX)).startsWith("A program doesn't start with a cartridge in"))
        assertTrue(refusal(mapOf(TAPE.id to CAS, D1.id to DISK)).startsWith("A tape loads with D1 empty"))
        assertTrue(refusal(mapOf(TAPE.id to CAS, CARTRIDGE.id to CART)).startsWith("A tape doesn't load with a cartridge in"))
        assertTrue(refusal(mapOf(TAPE.id to CAS, PROGRAM.id to XEX)).startsWith("A tape doesn't load with a program in"))
    }

    @Test
    fun theStickDrivesTheCorePortItsInAndTheCoreAlwaysHasFour() {
        assertEquals(listOf(0, null, null, null), machine.ports(null).joystickPads)
        val inPort2 = ControlPorts(AtariPorts.XL, listOf(PortOccupant.Empty, PortOccupant.Joystick(0)))
        assertEquals(listOf(null, 1, null, null), machine.ports(inPort2).joystickPads)
        val inPort4 = ControlPorts(AtariPorts.ORIGINAL, listOf(PortOccupant.Empty, PortOccupant.Empty, PortOccupant.Empty, PortOccupant.Joystick(0)))
        assertEquals(listOf(null, null, null, 3), machine.ports(inPort4).joystickPads)
    }

    @Test
    fun paddlesTellTheCoreTheirPortAndTakeTheDialThere() {
        val paddles = PortOccupant.Device(AtariPortDevice.PADDLES)
        assertEquals("nothing takes the dial as the Atari starts", null, machine.ports(null).dialPad)
        assertEquals(List(4) { "joystick" }, devices(machine.ports(null).options))

        val inPort2 = ControlPorts(AtariPorts.XL, listOf(PortOccupant.Joystick(0), paddles))
        val wired = machine.ports(inPort2)
        assertEquals(listOf("joystick", "paddles", "joystick", "joystick"), devices(wired.options))
        assertEquals("the dial turns port 2's RetroPad", 1, wired.dialPad)
        assertEquals("the stick stays in port 1", listOf(0, null, null, null), wired.joystickPads)

        val inPort4 = ControlPorts(AtariPorts.ORIGINAL, listOf(PortOccupant.Empty, PortOccupant.Empty, PortOccupant.Empty, paddles))
        assertEquals(3, machine.ports(inPort4).dialPad)
    }

    /** Each core port's `atari800_portN_device`, port 1 first. */
    private fun devices(options: Map<String, String>) = (1..4).map { options.getValue("atari800_port${it}_device") }

    @Test
    fun itsTapeLightIsItsLoadingLight() {
        assertTrue(AtariModel.entries.all { it.loadsFast })
        assertEquals(listOf(TAPE.id), machine.loadingLights.flatMap { machine.lights.getValue(it) })
    }

    private companion object {
        const val DISK = "/games/Winter Games.atr"
        const val CART = "/games/Bruce X.car"
        const val XEX = "/games/Connector 26.xex"
        const val CAS = "/games/Tape.cas"
    }
}
