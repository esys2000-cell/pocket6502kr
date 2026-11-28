package com.rainbowdev.pocket.libretro

import com.rainbowdev.pocket.core.ControlPorts
import com.rainbowdev.pocket.core.DriveStatus
import com.rainbowdev.pocket.core.EngineStart
import com.rainbowdev.pocket.core.EngineStartResult
import com.rainbowdev.pocket.core.SettingResult
import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.JoystickState
import com.rainbowdev.pocket.core.KeyboardNow
import com.rainbowdev.pocket.core.KitModel
import com.rainbowdev.pocket.core.KitPortDevice
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.MouseButtons
import com.rainbowdev.pocket.core.OrbSlots
import com.rainbowdev.pocket.core.OrbKeyboard
import com.rainbowdev.pocket.core.OrbStart
import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.core.OrbVideoMode
import com.rainbowdev.pocket.core.PortInput
import com.rainbowdev.pocket.core.PortOccupant
import com.rainbowdev.pocket.core.ProgramStartOutcome
import com.rainbowdev.pocket.core.SaveStateResult
import com.rainbowdev.pocket.core.ScreenArea
import com.rainbowdev.pocket.core.SlotActivity
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.StartProblem
import com.rainbowdev.pocket.core.TapeDeckNow
import com.rainbowdev.pocket.core.TapeKey
import com.rainbowdev.pocket.core.TapeKeyResult
import com.rainbowdev.pocket.core.TapeMotion
import com.rainbowdev.pocket.core.TextGrid
import com.rainbowdev.pocket.core.WriteProtectResult
import com.rainbowdev.pocket.core.engineStart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import kotlin.concurrent.thread

/** The libretro engine's rules, against pretend processes and an Orb family. */
class LibretroEngineTest {
    @get:Rule val folders = TemporaryFolder()

    /**
     * The Orb as a libretro family would describe it: drive 1 swaps disks
     * during play, its first joystick port is RetroPad 1 (as a C64's port 1
     * is), one light is both drives', and a mouse plugs into either port
     * (the Kit's ports and devices), the stick in the other then being
     * RetroPad 0. Dials are the RetroPad their port's stick would be.
     */
    private class OrbLibretroMachine : LibretroMachine {
        var cantStart: StartProblem? = null
        var given: EngineStart? = null
        /** As a core that would start drive 1's disk in place of the game's own start. */
        var driveOneAfterLoad = false
        /** The sectors its drive reads as given from the start. */
        var sectorReads = emptyList<SectorRead>()
        override var textScreen: CoreTextScreen? = null
        override var videoModes: CoreVideoModes? = null
        override var tapeDeck: CoreTapeDeck? = null
        override val coreLibrary = "liborb_libretro.so"
        /** Each start's keyboard: its typing, and the one it shows while the core's "KBD" byte is set (the core showing it). */
        val keyboard = OrbCoreKeyboard()
        var gameOptions = mapOf("orb_chime" to "on")
        override var wiresControlPorts = true
        override fun ports(ports: ControlPorts?): CorePorts {
            val mouse = ports?.portOf(PortInput.Mouse)
            val dial = ports?.portOf(PortInput.Dial)
            val pads = if (mouse == null) listOf(1, 0) else List(2) { if (it == mouse) null else 0 }
            return CorePorts(
                mapOf(ORB_PORT to if (mouse == null) "sticks" else "mouse $mouse"),
                pads.mapIndexed { port, pad -> pad.takeUnless { port == dial } },
                mouseButtons = if (mouse == null) 0 else 2,
                dialPad = dial?.let(pads::get)
            )
        }
        override var border: CoreBorder? = ScreenBorder { ORB_SCREEN }
        override var lights = mapOf(DRIVE_LIGHT to listOf(OrbSlots.D1.id, OrbSlots.D2.id))
        override var heads = emptyMap<Int, SlotId>()
        override var fastLoading: CoreFastLoading? = CoreFastLoading.FlatOutWhileLit(setOf(DRIVE_LIGHT))
        override var resetStartsMedia = true
        override fun speedLimits(model: MachineModel) = 50..300
        override fun frameSize(model: MachineModel) = FrameSize(384, 272)
        override fun pixelAspect(model: MachineModel) = ORB_PIXEL
        override fun game(start: EngineStart, folders: CoreFolders): GamePlan {
            given = start
            cantStart?.let { return GamePlan.CantStart(it) }
            val afterLoad = start.media[OrbSlots.D1.id]?.takeIf { driveOneAfterLoad }
            val listed = if (afterLoad != null) start.media - OrbSlots.D1.id else start.media
            val list = File(folders.game, "orb.m3u").apply { writeText(listed.values.joinToString("\n")) }
            val swap = MediaSwap(OrbSlots.D1.id, setOf("dsk"), afterLoad)
            return GamePlan.Ready(LibretroGame(list.path, gameOptions, "/roms", swap, sectorReads), keyboard)
        }

        /** Its core can't open a zip: it's given the disk inside, made in the engine's folder. */
        override var writeProtectable = setOf(OrbSlots.D1.id)

        override fun coreFile(slot: SlotId, path: String, folder: File): CoreFile {
            if (!path.endsWith(".zip")) return CoreFile(path)
            if (path.endsWith("broken.zip")) throw IOException("broken.zip holds no disk")
            return CoreFile(File(folder, File(path).name + ".dsk").path, staysProtected = ZIPPED)
        }
    }

    /** The Orb's keyboard as a core shows it: [shown] while the core's "KBD" space reads 1, nothing it can read else. */
    private class OrbCoreKeyboard : CoreKeyboard {
        override val typing = TypingTable.of(mapOf('a'.code to KeyStroke(97)))
        val shown = OrbKeyboard.FULL.now
        override fun now(memory: CoreMemory): KeyboardNow? = memory.read("KBD", 0, 1)?.takeIf { it[0] == 1.toByte() }?.let { shown }
    }

    private val machine = OrbLibretroMachine()
    private val launcher = FakeProcessLauncher()
    private val processes = EngineProcesses(launcher, closingTimeoutMs = 2_000)
    private val gameFolder by lazy { File(folders.root, "game") }
    private val saveFolder by lazy { File(folders.root, "saves") }
    private val engine by lazy { newEngine() }

    private fun newEngine() = LibretroEngine(machine, processes, gameFolder, saveFolder)

    private fun started(
        media: Map<SlotId, String> = mapOf(OrbSlots.D1.id to "/disks/one.dsk"),
        model: MachineModel = OrbModel.MARK_I
    ): FakeEngineProcess {
        assertEquals(EngineStartResult.Started, engine.start(engineStart(model = model, media = media)))
        return launcher.launched.last()
    }

    private fun startedKit() = started(model = KitModel.ONE)

    /** The Kit's ports with its mouse in [port]. */
    private fun kitMouseIn(port: Int) = KitModel.PORTS.default.with(port, PortOccupant.Device(KitPortDevice.MOUSE))

    /** The Kit's ports with its dials in [port]. */
    private fun kitDialsIn(port: Int) = KitModel.PORTS.default.with(port, PortOccupant.Device(KitPortDevice.DIALS))

    private fun FakeEngineProcess.mediaCalls() = calls.filter { it.startsWith("insert") || it == "eject" }

    @Test
    fun aStartLoadsTheFamilysGameInAFreshProcess() {
        val process = started()
        val load = process.lastLoad!!
        assertEquals("liborb_libretro.so", load.coreLibrary)
        assertEquals("/disks/one.dsk", File(load.game.content).readText())
        assertEquals(mapOf("orb_chime" to "on", ORB_PORT to "sticks"), load.game.options)
        assertEquals(saveFolder.path, load.saveFolder)
        assertEquals(machine.keyboard.typing, load.typing)
    }

    @Test
    fun aGameThatCantStartLaunchesNoProcess() {
        machine.cantStart = StartProblem.MissingRom(listOf("orb.rom"))
        assertEquals(
            EngineStartResult.NotStarted(StartProblem.MissingRom(listOf("orb.rom"))),
            engine.start(engineStart())
        )
        assertTrue(launcher.launched.isEmpty())
    }

    @Test
    fun aGameTheProcessWontLoadSaysWhyAndClosesIt() {
        launcher.loadResult = LoadResult.NotLoaded(LoadProblem.NO_CORE, "no liborb_libretro.so")
        val reason = "The machine's core isn't in the app: no liborb_libretro.so"
        assertEquals(EngineStartResult.NotStarted(StartProblem.Failed(reason)), engine.start(engineStart()))
        assertEquals(reason, engine.lastError())
        assertEquals(listOf("load", "close"), launcher.launched.single().calls)
    }

    @Test
    fun theNextGameGetsANewProcessOnceTheLastIsClosed() {
        val first = started()
        engine.stop()
        val second = started()
        assertTrue(first !== second)
        assertEquals("close", first.calls.last())
        assertTrue(first.gone)
    }

    @Test
    fun twoEnginesInOneAppTakeTurnsWithTheProcess() {
        launcher.diesWhenClosed = true
        started()
        val other = newEngine()
        var otherStarted: EngineStartResult? = null
        val starter = thread { otherStarted = other.start(engineStart()) }
        Thread.sleep(200)
        assertTrue("the second engine started while the first's process lived", starter.isAlive)

        engine.stop()
        starter.join(2_000)
        assertEquals(EngineStartResult.Started, otherStarted)
        assertEquals(2, launcher.launched.size)
    }

    @Test
    fun afterACrashCallsFailSayingTheMachineStopped() {
        val process = started()
        process.crash()
        assertTrue(engine.insert(OrbSlots.D1.id, "/disks/two.dsk") < 0)
        assertEquals(LibretroEngine.STOPPED, engine.lastError())
        assertEquals(SaveStateResult.NotRunning, engine.saveState("/states/a"))
        assertTrue(engine.setSpeedPercent(100) < 0)
    }

    @Test
    fun aProcessThatDiedSaysTheMachineStoppedByItselfUntilItIsStopped() {
        val process = started()
        assertFalse("a running game hasn't stopped", engine.stoppedByItself)
        process.crash()
        assertTrue("the death notice is the machine stopping by itself", engine.stoppedByItself)
        engine.stop()
        assertFalse("once stopped, nothing is left to have stopped", engine.stoppedByItself)
    }

    @Test
    fun aNewGameAfterACrashGetsAFreshProcess() {
        started().crash()
        val next = started()
        assertFalse(next.gone)
        assertEquals(2, launcher.launched.size)
    }

    @Test
    fun onlyTheSwapSlotTakesMediaDuringPlay() {
        val process = started()
        assertEquals(0, engine.insert(OrbSlots.D1.id, "/disks/two.dsk"))
        assertTrue(engine.insert(OrbSlots.D2.id, "/disks/three.dsk") < 0)
        assertEquals(LibretroEngine.SLOT_ONLY_AT_START, engine.lastError())
        process.mediaResult = MediaResult.Refused("not a disk")
        assertTrue(engine.eject(OrbSlots.D1.id) < 0)
        assertEquals("not a disk", engine.lastError())
        assertEquals(listOf("insert /disks/two.dsk", "eject"), process.mediaCalls())
    }

    @Test
    fun aSlotThatTakesMediaOnlyAtStartTakesItForTheNextStart() {
        val process = started(mapOf(OrbSlots.D1.id to "/disks/one.dsk", OrbSlots.HD.id to "/disks/big.hdv"))
        assertEquals(0, engine.insert(OrbSlots.HD.id, "/disks/other.hdv"))
        assertEquals(0, engine.eject(OrbSlots.HD.id))
        assertEquals(emptyList<String>(), process.mediaCalls())
    }

    @Test
    fun aSlotThatTakesMediaOnlyAtStartTakesItWhileTheLastMachineCloses() {
        started(mapOf(OrbSlots.D1.id to "/disks/one.dsk")).crash()
        assertEquals("it goes in at the next start, which needs no machine now", 0, engine.insert(OrbSlots.HD.id, "/disks/other.hdv"))
        assertEquals("a disk the running machine would take can't go in", LibretroEngine.NOT_RUNNING, engine.insert(OrbSlots.D1.id, "/disks/two.dsk"))
    }

    @Test
    fun whenResetStartsANewMachineWhatTheCoreCantSwapWaitsForIt() {
        machine.resetStartsMedia = false
        val process = started(mapOf(OrbSlots.D1.id to "/disks/one.dsk", OrbSlots.D2.id to "/disks/two.dsk"))
        assertFalse(engine.capabilities.resetStartsMedia)
        assertEquals(0, engine.insert(OrbSlots.D2.id, "/disks/three.dsk"))
        assertEquals(0, engine.eject(OrbSlots.D2.id))
        assertEquals(0, engine.eject(OrbSlots.D1.id))
        assertEquals(0, engine.insert(OrbSlots.D1.id, "/disks/game.woz"))  // a format the core can't swap in
        assertEquals(listOf("eject"), process.mediaCalls())
    }

    @Test
    fun startAProgramGoesToTheMachinesGameAndTheCoreStartsIt() {
        assertEquals(EngineStartResult.Started, engine.start(engineStart(familyStart = OrbStart("Oil Baron"))))
        assertEquals(OrbStart("Oil Baron"), machine.given?.familyStart)
        assertEquals(
            ProgramStartOutcome.Ended(LibretroEngine.PROGRAM_STARTED_BY_CORE),
            engine.capabilities.programStart?.outcome()
        )
    }

    /** A .gz of a disk the core swaps is swapped in as it is: the core unpacks it. */
    @Test
    fun aGzOfADiskTheCoreSwapsIsSwappedIn() {
        val process = started()
        assertEquals(0, engine.insert(OrbSlots.D1.id, "/disks/two.dsk.gz"))
        assertTrue(engine.insert(OrbSlots.D1.id, "/disks/game.woz.gz") < 0)
        assertEquals(listOf("insert /disks/two.dsk.gz"), process.mediaCalls())
    }

    /** What the core gets, at the start and at a swap, is the file the machine makes of the working copy. */
    @Test
    fun theCoreIsGivenTheMachinesFileForAWorkingCopy() {
        val process = started(mapOf(OrbSlots.D1.id to "/disks/one.zip"))
        assertEquals(File(gameFolder, "one.zip.dsk").path, File(process.lastLoad!!.game.content).readText())
        assertEquals(0, engine.insert(OrbSlots.D1.id, "/disks/two.zip"))
        assertEquals(listOf("insert ${File(gameFolder, "two.zip.dsk").path}"), process.mediaCalls())
    }

    @Test
    fun aFileTheMachineCantMakeIsSaid() {
        val reason = "broken.zip holds no disk"
        assertEquals(
            EngineStartResult.NotStarted(StartProblem.Failed(reason)),
            engine.start(engineStart(media = mapOf(OrbSlots.D1.id to "/disks/broken.zip")))
        )
        assertTrue(launcher.launched.isEmpty())
        val process = started()
        assertTrue(engine.insert(OrbSlots.D1.id, "/disks/broken.zip") < 0)
        assertEquals(reason, engine.lastError())
        assertEquals(emptyList<String>(), process.mediaCalls())
    }

    @Test
    fun aFileTheCoreCantSwapInIsRefusedWhenResetKeepsTheMachine() {
        val process = started()
        assertTrue(engine.insert(OrbSlots.D1.id, "/disks/game.woz") < 0)
        assertEquals(LibretroEngine.SLOT_ONLY_AT_START, engine.lastError())
        assertEquals(emptyList<String>(), process.mediaCalls())
    }

    @Test
    fun anEjectTakesOutOnlyWhatTheCoreHolds() {
        machine.resetStartsMedia = false
        val process = started(mapOf(OrbSlots.D1.id to "/disks/game.woz"))  // started with, but not the core's to swap
        assertEquals(0, engine.eject(OrbSlots.D1.id))
        assertEquals(0, engine.insert(OrbSlots.D1.id, "/disks/two.dsk"))
        assertEquals(0, engine.eject(OrbSlots.D1.id))
        assertEquals(listOf("insert /disks/two.dsk", "eject"), process.mediaCalls())
    }

    @Test
    fun speedStaysWithinTheMachinesLimits() {
        val process = started()
        assertEquals(300, engine.setSpeedPercent(900))
        assertEquals(50, engine.setSpeedPercent(10))
        assertEquals(listOf("speed=300", "speed=50"), process.calls.filter { it.startsWith("speed") })
    }

    @Test
    fun fastLoadingGoesToTheProcess() {
        val process = started()
        engine.capabilities.fastLoading!!.set(true)
        assertEquals(listOf("fastLoading=true"), process.calls.filter { it.startsWith("fastLoading") })
        assertEquals("the host runs flat out while the drive light is on", setOf(DRIVE_LIGHT), process.lastLoad?.loadingLights)
    }

    @Test
    fun aCoreThatLoadsFastItselfIsToldByItsOptionsAndTheHostKeepsTime() {
        machine.fastLoading = CoreFastLoading.ByOptions(on = mapOf(ORB_DISK to "quick"), off = mapOf(ORB_DISK to "real"))
        val fast = engine.start(engineStart(media = mapOf(OrbSlots.D1.id to "/disks/one.dsk"), fastLoading = true))
        assertEquals(EngineStartResult.Started, fast)
        val process = launcher.launched.last()
        assertEquals("from the first frame, as FAST LOADING is", "quick", process.lastLoad?.game?.options?.get(ORB_DISK))
        assertEquals("no light runs it flat out", emptySet<Int>(), process.lastLoad?.loadingLights)

        process.coreOptions = setOf(ORB_DISK)
        assertEquals(SettingResult.Set, engine.capabilities.fastLoading!!.set(false))
        assertEquals(listOf("options {$ORB_DISK=real}"), process.calls.filter { it.startsWith("options") })
        assertEquals("not the host's flat out", emptyList<String>(), process.calls.filter { it.startsWith("fastLoading") })

        process.coreOptions = emptySet()
        assertTrue("a core without the option refuses, and says so", engine.capabilities.fastLoading!!.set(true) is SettingResult.Failed)
    }

    @Test
    fun aCoreWithNoWayToLoadFastHasNoFastLoading() {
        machine.fastLoading = null
        assertNull(engine.capabilities.fastLoading)
    }

    @Test
    fun aKeyGoesUpByItsPressToken() {
        val process = started()
        val keyboard = engine.capabilities.keyboard!!
        keyboard.keyDown(pressToken = 7, code = 97)
        keyboard.keyUp(pressToken = 7)
        keyboard.keyUp(pressToken = 7)  // already up
        assertEquals(listOf("key 97 down", "key 97 up"), process.calls.filter { it.startsWith("key") })
    }

    @Test
    fun releasingAllInputLetsGoOfKeysAndSticks() {
        val process = started()
        engine.capabilities.keyboard!!.keyDown(pressToken = 1, code = 97)
        engine.capabilities.digitalJoysticks!!.set(1, JoystickState.FIRE)
        engine.releaseAllInput()
        assertEquals(
            listOf("key 97 down", "joypad 0=1", "key 97 up", "joypad 1=0", "joypad 0=0"),
            process.calls.filter { it.startsWith("key") || it.startsWith("joypad") }
        )
    }

    @Test
    fun aJoystickBecomesRetroPadButtonsOnItsPortsPadOnly() {
        val process = started()
        val sticks = engine.capabilities.digitalJoysticks!!
        assertEquals(2, sticks.ports)
        sticks.set(0, JoystickState.UP + JoystickState.RIGHT + JoystickState.FIRE)
        sticks.set(2, JoystickState.DOWN)  // no such port
        assertEquals(listOf("joypad 1=${(1 shl 4) or (1 shl 7) or 1}"), process.calls.filter { it.startsWith("joypad") })
    }

    @Test
    fun theBorderStartsAsTheSettingsHaveItAndIsHiddenByCroppingTheFrames() {
        val start = engineStart(showBorder = false)
        assertEquals(EngineStartResult.Started, engine.start(start))
        val process = launcher.launched.last()
        engine.snapshotFrame()
        assertEquals(ORB_SCREEN, process.lastCrop)
        assertEquals(FrameSize(320, 200), engine.frameSize(start.model, showBorder = false))

        engine.capabilities.border!!.show(true)
        engine.snapshotFrame()
        assertEquals(FrameCrop.NONE, process.lastCrop)
        assertEquals(FrameSize(384, 272), engine.frameSize(start.model, showBorder = true))
    }

    /** A core that reports its screen frame by frame: the host cuts each frame to it, and BORDER asks nothing of the core. */
    @Test
    fun aCoreThatReportsItsScreenIsCutToItByTheHostAndTheCoreIsAskedNothing() {
        machine.border = CoreReportsScreen { FrameSize(320, 200) }
        val start = engineStart(showBorder = false)
        assertEquals(EngineStartResult.Started, engine.start(start))
        val process = launcher.launched.last()
        engine.snapshotFrame()
        assertEquals("hidden: each frame cut to the screen its core reported", FrameCut.ToScreen, process.lastCrop)
        assertEquals("the picture area: its hidden screen's shape, whatever its frames", FrameSize(320, 200), engine.frameSize(start.model, showBorder = false))

        val before = process.calls.size
        assertEquals(SettingResult.Set, engine.capabilities.border!!.show(true))
        assertEquals("the core is asked nothing: the host's cut changes", emptyList<String>(), process.calls.drop(before))
        engine.snapshotFrame()
        assertEquals("shown: the whole frame", FrameCrop.NONE, process.lastCrop)
        assertEquals(FrameSize(384, 272), engine.frameSize(start.model, showBorder = true))
    }

    @Test
    fun aGrabHasTheMachinesPixelShape() {
        val start = engineStart()
        assertNull("nothing running", engine.snapshotFrame())
        assertEquals(EngineStartResult.Started, engine.start(start))
        launcher.launched.last().frame = intArrayOf(1, 1, 0)
        val grab = engine.snapshotFrame()!!
        assertEquals(1, grab.width)
        assertEquals(ORB_PIXEL, grab.pixelAspect)
        assertEquals(ORB_PIXEL, engine.pixelAspect(start.model))
    }

    @Test
    fun aCoreWithNoBorderToHideHasNoBorderPortAndWholeFrames() {
        machine.border = null
        assertNull(engine.capabilities.border)
        val start = engineStart(showBorder = false)
        assertEquals(EngineStartResult.Started, engine.start(start))
        engine.snapshotFrame()
        assertEquals(FrameCrop.NONE, launcher.launched.last().lastCrop)
        assertEquals(FrameSize(384, 272), engine.frameSize(start.model, showBorder = false))
    }

    @Test
    fun aLightShowsOnItsSlotsWithMediaIn() {
        val drives = engine.capabilities.mediaActivity!!
        assertNull(drives.snapshot())
        val process = started()
        process.lightsOn = 1 shl DRIVE_LIGHT
        assertEquals(mapOf(OrbSlots.D1.id to SlotActivity(DriveStatus.READING)), drives.snapshot()!!.slots)
        process.lightsOn = 1 shl (DRIVE_LIGHT + 1)  // another light
        assertEquals(mapOf(OrbSlots.D1.id to SlotActivity(DriveStatus.OFF)), drives.snapshot()!!.slots)

        assertEquals(0, engine.eject(OrbSlots.D1.id))
        assertEquals(emptyMap<Any, Any>(), drives.snapshot()!!.slots)
        assertEquals(0, engine.insert(OrbSlots.D1.id, "/disks/two.dsk"))
        assertEquals(setOf(OrbSlots.D1.id), drives.snapshot()!!.slots.keys)
    }

    @Test
    fun theDrivePillShowsWhereTheHeadIsForACoreThatSays() {
        val drives = engine.capabilities.mediaActivity!!
        val process = started(media = mapOf(OrbSlots.D1.id to "/disks/one.dsk", OrbSlots.D2.id to "/disks/two.dsk"))
        assertNull("no core drive is a slot: no track, not a made-up 0", drives.snapshot()!!.track)

        machine.heads = mapOf(1 to OrbSlots.D1.id, 2 to OrbSlots.D2.id)
        process.heads[1] = DriveHead(18, side = null)
        process.heads[2] = DriveHead(40, side = 1)
        val idle = drives.snapshot()!!
        assertEquals("none lit: the first drive's head, where it last read", OrbSlots.D1.id to 18, idle.active to idle.track)

        process.lightsOn = 1 shl DRIVE_LIGHT  // the Orb's drive light is D1's and D2's
        process.heads.remove(1)
        val reading = drives.snapshot()!!
        assertEquals("the lit drive that says where its head is", Triple(OrbSlots.D2.id, 40, 1), Triple(reading.active, reading.track, reading.side))
    }

    @Test
    fun aCoreWithNoLightsOrWriteProtectHasNoDrivePill() {
        machine.lights = emptyMap()
        machine.writeProtectable = emptySet()
        assertNull(engine.capabilities.mediaActivity)
        assertNull(engine.capabilities.writeProtect)
    }

    @Test
    fun writeProtectPutsAReadOnlyCopyInAndTheDiskBack() {
        val disk = folders.newFile("one.dsk").apply { writeText("DISK") }
        val process = started(mapOf(OrbSlots.D1.id to disk.path))
        val protect = engine.capabilities.writeProtect!!
        val drives = engine.capabilities.mediaActivity!!

        assertEquals(WriteProtectResult.Set, protect.set(OrbSlots.D1.id, true))
        val copy = File(process.mediaCalls().last().removePrefix("insert "))
        assertEquals(listOf("eject", "insert ${copy.path}"), process.mediaCalls())
        assertTrue("the copy is the engine's", copy.path.startsWith(gameFolder.path))
        assertFalse(copy.canWrite())
        assertEquals("DISK", copy.readText())
        assertTrue("the working copy stays writable", disk.canWrite())
        assertEquals(SlotActivity(DriveStatus.OFF, writeProtected = true), drives.snapshot()!!.of(OrbSlots.D1.id))

        assertEquals(WriteProtectResult.Set, protect.set(OrbSlots.D1.id, false))
        assertEquals(listOf("eject", "insert ${disk.path}"), process.mediaCalls().drop(2))
        assertEquals(SlotActivity(DriveStatus.OFF, writeProtected = false), drives.snapshot()!!.of(OrbSlots.D1.id))
    }

    @Test
    fun aWriteProtectedStartGivesTheCoreAReadOnlyCopy() {
        val one = folders.newFile("one.dsk").apply { writeText("ONE") }
        val two = folders.newFile("two.dsk").apply { writeText("TWO") }
        val media = mapOf(OrbSlots.D1.id to one.path, OrbSlots.D2.id to two.path)
        assertEquals(EngineStartResult.Started, engine.start(engineStart(media = media, protectedSlots = listOf(OrbSlots.D1, OrbSlots.D2))))
        val given = machine.given!!.media
        val copy = File(given.getValue(OrbSlots.D1.id))
        assertFalse(copy.canWrite())
        assertEquals("ONE", copy.readText())
        assertEquals("a drive the core can't protect gets its own file", two.path, given[OrbSlots.D2.id])
        assertTrue(engine.capabilities.mediaActivity!!.snapshot()!!.of(OrbSlots.D1.id).writeProtected)
    }

    @Test
    fun aDiskThatCantBeWrittenStaysProtected() {
        val process = started(mapOf(OrbSlots.D1.id to "/disks/game.zip"))
        val protect = engine.capabilities.writeProtect!!
        assertEquals(WriteProtectResult.StaysOn(ZIPPED), protect.set(OrbSlots.D1.id, false))
        assertEquals(WriteProtectResult.Set, protect.set(OrbSlots.D1.id, true))
        assertEquals(emptyList<String>(), process.mediaCalls())
        assertTrue(engine.capabilities.mediaActivity!!.snapshot()!!.of(OrbSlots.D1.id).writeProtected)
    }

    @Test
    fun aDiskPutInDuringPlayIsUnprotected() {
        val disk = folders.newFile("one.dsk")
        started(mapOf(OrbSlots.D1.id to disk.path))
        engine.capabilities.writeProtect!!.set(OrbSlots.D1.id, true)
        assertEquals(0, engine.insert(OrbSlots.D1.id, "/disks/two.dsk"))
        assertFalse(engine.capabilities.mediaActivity!!.snapshot()!!.of(OrbSlots.D1.id).writeProtected)
    }

    @Test
    fun aDriveTheCoreCantProtectIsLeftAsItIs() {
        val process = started(mapOf(OrbSlots.D1.id to folders.newFile("one.dsk").path))
        machine.writeProtectable = setOf(OrbSlots.D2.id)
        assertEquals(WriteProtectResult.Failed(-2), engine.capabilities.writeProtect!!.set(OrbSlots.D1.id, true))
        assertEquals(emptyList<String>(), process.mediaCalls())
    }

    @Test
    fun anEmptyDriveHasNothingToProtect() {
        started(emptyMap())
        assertEquals(WriteProtectResult.Failed(-2), engine.capabilities.writeProtect!!.set(OrbSlots.D1.id, true))
        assertEquals("There's nothing in that drive.", engine.lastError())
    }

    @Test
    fun aDiskTheCoreWouldStartGoesInOnceItHasLoaded() {
        machine.driveOneAfterLoad = true
        val process = started(mapOf(OrbSlots.D1.id to "/disks/one.dsk", OrbSlots.D2.id to "/disks/two.dsk"))
        assertEquals("/disks/two.dsk", File(process.lastLoad!!.game.content).readText())
        assertEquals(listOf("load", "insert /disks/one.dsk"), process.calls)
        assertEquals(SlotActivity(DriveStatus.OFF, writeProtected = false), engine.capabilities.mediaActivity!!.snapshot()!!.of(OrbSlots.D1.id))
    }

    @Test
    fun aDiskTheCoreWontTakeOnceLoadedStopsTheStart() {
        machine.driveOneAfterLoad = true
        launcher.mediaResult = MediaResult.Refused("Drive 1 is jammed.")
        assertEquals(EngineStartResult.NotStarted(StartProblem.Failed("Drive 1 is jammed.")), engine.start(engineStart(media = mapOf(OrbSlots.D1.id to "/disks/one.dsk"))))
        assertEquals("Drive 1 is jammed.", engine.lastError())
        assertEquals(listOf("load", "insert /disks/one.dsk", "close"), launcher.launched.single().calls)
    }

    @Test
    fun aGamesSectorsReadAsGivenOnceTheDiskTheyAreAboutIsIn() {
        machine.driveOneAfterLoad = true
        machine.sectorReads = listOf(SectorRead(1, 37, ByteArray(128)), SectorRead(1, 38, ByteArray(128)))
        val process = started(mapOf(OrbSlots.D1.id to "/disks/one.dsk"))
        assertEquals(listOf("load", "insert /disks/one.dsk", "readSectorAs 1 37", "readSectorAs 1 38"), process.calls)
    }

    @Test
    fun aSectorTheCoreWontReadAsGivenStopsTheStart() {
        machine.sectorReads = listOf(SectorRead(1, 37, ByteArray(128)))
        launcher.mediaResult = MediaResult.Refused("drive 1 didn't take sector 37 as given (128 bytes)")
        assertEquals(
            EngineStartResult.NotStarted(StartProblem.Failed("drive 1 didn't take sector 37 as given (128 bytes)")),
            engine.start(engineStart(media = mapOf(OrbSlots.D1.id to "/disks/one.dsk")))
        )
        assertEquals("the process is closed, not left half ready", listOf("load", "readSectorAs 1 37", "close"), launcher.launched.single().calls)
    }

    @Test
    fun onlyAFileTheSlotTakesGoesInAfterLoad() {
        assertThrows(IllegalArgumentException::class.java) { MediaSwap(OrbSlots.D1.id, setOf("dsk"), inAfterLoad = "/disks/one.woz") }
    }

    @Test
    fun aMachineWithNoTextScreenHasNoneToRead() {
        assertNull(engine.capabilities.textScreen)
    }

    @Test
    fun theTextScreenIsTheCoresMemoryInsideTheBorderUnlessItsHidden() {
        val areas = mutableListOf<ScreenArea>()
        machine.textScreen = CoreTextScreen { memory, area ->
            areas += area
            memory.read("TXT", 0, 5)?.let { TextGrid(columns = 5, screenRows = 1, firstRow = 0, rows = listOf(String(it)), area = area) }
        }
        val screen = engine.capabilities.textScreen!!
        assertNull("nothing running", screen.read())

        started().memory["TXT"] = "HELLO".toByteArray()
        assertEquals(listOf("hello"), screen.read()!!.words())
        engine.capabilities.border!!.show(false)
        screen.read()
        assertEquals(listOf(ScreenArea(32 / 384f, 36 / 272f, 352 / 384f, 236 / 272f), ScreenArea.WHOLE), areas)
    }

    @Test
    fun startAProgramIsTheCoresStartWithTheGame() {
        started()
        assertEquals(ProgramStartOutcome.Ended(LibretroEngine.PROGRAM_STARTED_BY_CORE), engine.capabilities.programStart!!.outcome())
    }

    @Test
    fun aMachineWithNoTapeDeckHasNone() {
        assertNull(engine.capabilities.tapeDeck)
    }

    @Test
    fun theTapeDecksKeysReachTheCoreAndItShowsAsTheCoreHasIt() {
        machine.tapeDeck = ORB_DECK
        val deck = engine.capabilities.tapeDeck!!
        assertEquals(OrbSlots.TAPE.id, deck.slot)
        assertNull("nothing running", deck.now())
        assertEquals(TapeKeyResult.Refused(LibretroEngine.NOTHING_RUNNING), deck.press(TapeKey.PLAY))

        val process = started()
        process.deck = TapeDeckNow(TapeMotion.PLAYING, 42)
        assertEquals(TapeKeyResult.Pressed, deck.press(TapeKey.REWIND))
        assertEquals("tape REWIND", process.calls.last())
        assertEquals(TapeDeckNow(TapeMotion.PLAYING, 42), deck.now())
    }

    @Test
    fun aRecordingPutInDuringPlayGoesIntoTheDeckAndOutAgain() {
        machine.tapeDeck = ORB_DECK
        val process = started()
        assertEquals(0, engine.insert(OrbSlots.TAPE.id, "/tapes/level2.tap"))
        assertEquals("insertTape /tapes/level2.tap", process.calls.last())
        assertEquals(0, engine.eject(OrbSlots.TAPE.id))
        assertEquals("ejectTape", process.calls.last())
    }

    @Test
    fun aTapeTheDeckDoesntPlayWaitsForTheNextStart() {
        machine.tapeDeck = ORB_DECK
        machine.resetStartsMedia = false  // as the C64's: what can't go in now goes in at the next start
        val process = started(model = OrbModel.GRAND)
        val calls = process.calls.size
        assertEquals("accepted, for the next start", 0, engine.insert(OrbSlots.TAPE.id, "/tapes/archive.t64"))
        assertEquals("nothing reaches the core now", calls, process.calls.size)
    }

    @Test
    fun aKeyTheDeckRefusesSaysWhy() {
        machine.tapeDeck = ORB_DECK
        started().tapeKeyResult = MediaResult.Refused("no tape in")
        assertEquals(TapeKeyResult.Refused("no tape in"), engine.capabilities.tapeDeck!!.press(TapeKey.PLAY))
        assertEquals("no tape in", engine.lastError())
    }

    @Test
    fun afterACrashTheDeckShowsNothing() {
        machine.tapeDeck = ORB_DECK
        val process = started()
        process.deck = TapeDeckNow(TapeMotion.STOPPED, 0)
        process.crash()
        assertNull(engine.capabilities.tapeDeck!!.now())
        assertEquals(TapeKeyResult.Refused(LibretroEngine.STOPPED), engine.capabilities.tapeDeck!!.press(TapeKey.PLAY))
    }

    @Test
    fun aMachineWithNoColourModesHasNoVideoPort() {
        assertNull(engine.capabilities.videoModes)
    }

    /** An Orb whose core shows its modes by [ORB_PALETTE], which a started core has. */
    private fun startedWithPalettes(model: MachineModel = OrbModel.MARK_I): FakeEngineProcess {
        machine.videoModes = CoreVideoModes { shown, mode -> mapOf(ORB_PALETTE to "${shown.label} ${mode.label}") }
        return started(model = model).also { it.coreOptions = setOf(ORB_PALETTE) }
    }

    @Test
    fun aColourModeIsShownByTheCoresOptionsForTheModelRunning() {
        val process = startedWithPalettes()
        assertEquals(OrbVideoMode.TV.index, engine.capabilities.videoModes!!.set(OrbVideoMode.TV.index))
        assertEquals("options {$ORB_PALETTE=Mark I TV}", process.calls.last())
    }

    @Test
    fun aColourModeTheModelHasntIsRefused() {
        startedWithPalettes()
        assertEquals(LibretroEngine.REFUSED, engine.capabilities.videoModes!!.set(3))
        assertEquals("Mark I has no video mode 3.", engine.lastError())
        engine.stop()
        startedWithPalettes(OrbModel.GRAND)
        assertEquals("the Grand has none", LibretroEngine.REFUSED, engine.capabilities.videoModes!!.set(OrbVideoMode.TV.index))
    }

    @Test
    fun aColourModeTheCoreWontTakeIsRefused() {
        startedWithPalettes().coreOptions = emptySet()
        assertEquals(LibretroEngine.REFUSED, engine.capabilities.videoModes!!.set(OrbVideoMode.TV.index))
        assertEquals(LibretroEngine.CANT_SHOW_MODE, engine.lastError())
    }

    @Test
    fun aColourModeNeedsARunningMachine() {
        machine.videoModes = CoreVideoModes { _, _ -> mapOf(ORB_PALETTE to "any") }
        assertEquals(LibretroEngine.NOT_RUNNING, engine.capabilities.videoModes!!.set(OrbVideoMode.TV.index))
    }

    @Test
    fun theKeyboardIsTheStartsAsTheCoreShowsItAndAsLastShownWhenItDoesnt() {
        val keyboard = engine.capabilities.keyboardNow!!
        assertNull("nothing running", keyboard.read())
        val process = started()
        assertNull("not shown yet", keyboard.read())
        process.memory["KBD"] = byteArrayOf(1)
        assertSame(machine.keyboard.shown, keyboard.read())
        process.memory["KBD"] = byteArrayOf(0)
        assertSame("as last shown", machine.keyboard.shown, keyboard.read())
        engine.stop()
        assertNull("stopped", keyboard.read())
    }

    @Test
    fun typingGoesToTheProcess() {
        assertEquals(-1, engine.capabilities.paste!!.remaining())
        val process = started()
        process.typingRemaining = 3
        assertEquals(3, engine.capabilities.paste!!.start("abc".toByteArray()))
        assertEquals(3, engine.capabilities.paste!!.remaining())
        assertEquals("type abc", process.calls.last())
    }

    @Test
    fun aGameMayNotSetThePortsOptions() {
        machine.gameOptions = mapOf(ORB_PORT to "mouse 0")
        assertThrows(IllegalArgumentException::class.java) { engine.start(engineStart()) }
    }

    @Test
    fun pluggingADeviceSetsItsOptionsAndTheSticksFollow() {
        val process = startedKit().apply { coreOptions = setOf(ORB_PORT) }
        val sticks = engine.capabilities.digitalJoysticks!!
        sticks.set(0, JoystickState.FIRE)
        assertTrue(engine.capabilities.controlPortWiring!!.wire(kitMouseIn(1)))
        sticks.set(0, JoystickState.FIRE)
        sticks.set(1, JoystickState.FIRE)  // the mouse's port: its stick is off
        assertEquals(
            listOf("joypad 1=1", "joypad 1=0", "joypad 0=0", "options {$ORB_PORT=mouse 1}", "joypad 0=1"),
            process.calls.filter { it.startsWith("joypad") || it.startsWith("options") }
        )
    }

    @Test
    fun aPlugTheCoreRefusesLeavesThePortsAsTheyWere() {
        val process = startedKit()
        assertFalse(engine.capabilities.controlPortWiring!!.wire(kitMouseIn(1)))
        assertEquals(LibretroEngine.CANT_PLUG, engine.lastError())
        engine.capabilities.digitalJoysticks!!.set(0, JoystickState.FIRE)
        assertEquals("joypad 1=1", process.calls.last())
        assertEquals(0, engine.capabilities.mouse!!.buttons)
    }

    @Test
    fun nothingIsPluggedWithNoMachineRunning() {
        assertFalse(engine.capabilities.controlPortWiring!!.wire(kitMouseIn(1)))
    }

    @Test
    fun wiringAnotherModelsPortsIsAMistake() {
        startedKit()
        assertThrows(IllegalArgumentException::class.java) {
            engine.capabilities.controlPortWiring!!.wire(OrbModel.GRAND_PORTS.default)
        }
    }

    @Test
    fun theMouseHasTheButtonsOfTheDeviceInAndNoneWithoutOne() {
        startedKit().coreOptions = setOf(ORB_PORT)
        val mouse = engine.capabilities.mouse!!
        assertEquals(0, mouse.buttons)
        engine.capabilities.controlPortWiring!!.wire(kitMouseIn(0))
        assertEquals(2, mouse.buttons)
        engine.capabilities.controlPortWiring!!.wire(KitModel.PORTS.default)
        assertEquals(0, mouse.buttons)
    }

    @Test
    fun aMouseMoveGoesToTheCoreWithItsButtonsAsTheHosts() {
        val process = started()
        engine.capabilities.mouse!!.move(3, -2, MouseButtons.PRIMARY)
        engine.capabilities.mouse!!.move(0, 1, MouseButtons(0b110))
        assertEquals(listOf("mouse 3,-2 1", "mouse 0,1 6"), process.calls.filter { it.startsWith("mouse") })
    }

    @Test
    fun theDialTurnsItsPadsLeftStickAcrossAndFiresAsAStick() {
        val process = startedKit().apply { coreOptions = setOf(ORB_PORT) }
        assertTrue(engine.capabilities.controlPortWiring!!.wire(kitDialsIn(0)))
        val dial = engine.capabilities.dial!!
        dial.set(100 / 255f, firing = true)
        dial.set(0f, firing = false)
        dial.set(1f, firing = false)
        assertEquals(
            listOf("analog 1.0=0,0", "analog 1.0=-7068,0", "joypad 1=1", "analog 1.0=-32768,0", "joypad 1=0", "analog 1.0=32767,0", "joypad 1=0"),
            process.calls.filter { it.startsWith("analog") || it.startsWith("joypad 1") }.drop(1)
        )
    }

    @Test
    fun theDialDoesNothingWithNothingInTakingIt() {
        val process = startedKit()
        engine.capabilities.dial!!.set(0.5f, firing = true)
        assertFalse(process.calls.any { it.startsWith("analog") || it.startsWith("joypad") })
    }

    @Test
    fun theDialTurnsFrom0To1() {
        startedKit()
        assertThrows(IllegalArgumentException::class.java) { engine.capabilities.dial!!.set(1.5f, firing = false) }
    }

    @Test
    fun aDialsPadIsLetGoAndCentredWhenItChanges() {
        val process = startedKit().apply { coreOptions = setOf(ORB_PORT) }
        val wiring = engine.capabilities.controlPortWiring!!
        wiring.wire(kitDialsIn(0))
        engine.capabilities.dial!!.set(1f, firing = true)
        wiring.wire(kitDialsIn(0).with(1, PortOccupant.Device(KitPortDevice.MOUSE)))
        assertEquals(
            "the pad changes: RetroPad 1 is let go and centred, RetroPad 0 turned where the dial is",
            listOf("joypad 1=0", "analog 1.0=0,0", "options {$ORB_PORT=mouse 1}", "analog 0.0=32767,0"),
            process.calls.takeLast(4)
        )
        val before = process.calls.size
        wiring.wire(kitDialsIn(0).with(1, PortOccupant.Device(KitPortDevice.PEN)))
        assertEquals(
            "the same pad, RetroPad 0: let go and left where it's turned",
            listOf("joypad 0=0", "options {$ORB_PORT=mouse 1}"),
            process.calls.drop(before)
        )
    }

    @Test
    fun releasingAllInputLetsGoOfTheDialsFireNotWhereItsTurned() {
        val process = startedKit().apply { coreOptions = setOf(ORB_PORT) }
        engine.capabilities.controlPortWiring!!.wire(kitDialsIn(0))
        engine.capabilities.dial!!.set(1f, firing = true)
        val before = process.calls.size
        engine.releaseAllInput()
        val released = process.calls.drop(before)
        assertTrue("its fire is let go", "joypad 1=0" in released)
        assertFalse("it stays where it's turned", released.any { it.startsWith("analog") })
    }

    @Test
    fun aStartTurnsTheDialsPadWhereTheDialWasLastTurned() {
        engine.capabilities.dial!!.set(1f, firing = false)
        engine.start(engineStart(KitModel.ONE, media = mapOf(OrbSlots.D1.id to "/disks/one.dsk"), controlPorts = kitDialsIn(0)))
        assertEquals("turned with nothing running", listOf("analog 1.0=32767,0"), launcher.launched.last().calls.filter { it.startsWith("analog") })
        engine.capabilities.dial!!.set(0f, firing = false)
        engine.start(engineStart(KitModel.ONE, media = mapOf(OrbSlots.D1.id to "/disks/one.dsk"), controlPorts = kitDialsIn(0)))
        assertEquals("and the next game", listOf("analog 1.0=-32768,0"), launcher.launched.last().calls.filter { it.startsWith("analog") })
    }

    @Test
    fun aStartWithNothingTakingTheDialTurnsNothing() {
        startedKit()
        assertFalse(launcher.launched.last().calls.any { it.startsWith("analog") })
    }

    @Test
    fun aStartPlugsInTheDeviceItsSettingsSay() {
        engine.start(engineStart(KitModel.ONE, media = mapOf(OrbSlots.D1.id to "/disks/one.dsk"), controlPorts = kitMouseIn(0)))
        assertEquals("mouse 0", launcher.launched.last().lastLoad!!.game.options[ORB_PORT])
        assertEquals(2, engine.capabilities.mouse!!.buttons)
        engine.capabilities.digitalJoysticks!!.set(0, JoystickState.FIRE)
        assertFalse("the mouse's port: its stick is off", launcher.launched.last().calls.any { it.startsWith("joypad") })
    }

    @Test
    fun aStartWithAnotherModelsPortsIsAMistake() {
        assertThrows(IllegalArgumentException::class.java) {
            engine.start(engineStart(OrbModel.MARK_I, controlPorts = kitMouseIn(0)))
        }
    }

    @Test
    fun aNewGameStartsWithOnlyTheSticks() {
        startedKit().coreOptions = setOf(ORB_PORT)
        engine.capabilities.controlPortWiring!!.wire(kitMouseIn(1))
        val next = startedKit()
        assertEquals("sticks", next.lastLoad!!.game.options[ORB_PORT])
        assertEquals(0, engine.capabilities.mouse!!.buttons)
    }

    @Test
    fun aMachineThatDoesntWireItsPortsHasNoMouse() {
        machine.wiresControlPorts = false
        assertNull(engine.capabilities.mouse)
        assertNull(engine.capabilities.dial)
        assertNull(engine.capabilities.controlPortWiring)
    }

    @Test
    fun theGameFolderStartsEmptyEachGame() {
        gameFolder.mkdirs()
        File(gameFolder, "left-over.m3u").writeText("old")
        started()
        assertEquals(listOf("orb.m3u"), gameFolder.list()!!.toList())
    }

    private companion object {
        const val DRIVE_LIGHT = 1
        const val ORB_PIXEL = 0.9f
        const val ZIPPED = "A zipped disk's writes would go nowhere."
        const val ORB_PORT = "orb_port"
        const val ORB_DISK = "orb_disk_speed"
        const val ORB_CROP = "orb_crop"
        const val ORB_PALETTE = "orb_palette"
        /** The Orb's deck: TAPE, taking a .tap during play. */
        val ORB_DECK = CoreTapeDeck(OrbSlots.TAPE.id, setOf("tap"))
        /** The Orb's 320x200 screen in its 384x272 frame. */
        val ORB_SCREEN = FrameCrop(left = 32, top = 36, right = 32, bottom = 36)
    }
}
