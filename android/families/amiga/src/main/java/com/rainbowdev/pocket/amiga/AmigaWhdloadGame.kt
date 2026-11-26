package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.library.DiskFile
import com.rainbowdev.pocket.library.FileType
import com.rainbowdev.pocket.media.LhaArchive
import java.io.IOException

/**
 * A WHDLoad game's archive as a player starts it (WHDLOAD_DESIGN.md, WH-c):
 * by its icons, as on Workbench. Each icon that runs WHDLoad with a slave in
 * the archive is a [WhdloadProgram], with the icon's settings WHDLoad takes
 * ([WhdloadOptions]); an archive
 * with no such icon is started by its slaves. One program: BOOT starts it
 * ([main]); several: BOOT asks which.
 */
internal class AmigaWhdloadGame(private val lha: LhaArchive) {
    /** Its programs, in the archive's order ([programPaths]). */
    val programs: List<WhdloadProgram> by lazy { programPaths(files(lha)).mapNotNull(::program) }

    /** The one program BOOT starts; null when it has several (BOOT asks) or none. */
    fun main(): WhdloadProgram? = programs.singleOrNull()

    /** The program at [path] in the archive (an icon or a slave, as [files] lists them); null when it isn't one. */
    fun program(path: String): WhdloadProgram? {
        val entry = lha.find(path) ?: return null
        if (isSlave(entry.path)) return WhdloadProgram(entry.path, entry.path, emptyList())
        val icon = iconOf(entry.path) ?: return null
        val slave = slaveOf(entry.path, icon) ?: return null
        // The icon's settings WHDLoad takes, as its arguments; not those the app sets itself.
        val arguments = icon.settings.mapNotNull(WhdloadOptions::argument).filterNot { it.substringBefore('=') in OVERRIDDEN }
        return WhdloadProgram(entry.path, slave, arguments)
    }

    private fun iconOf(path: String): AmigaIcon? =
        lha.find(path)?.takeIf { it.size <= MAX_ICON_BYTES }?.let { AmigaIcon.read(lha.read(it, MAX_ICON_BYTES)) }?.takeIf { it.runsWhdload }

    /** The slave [icon] at [iconPath] names, found beside it, as WHDLoad looks for it; null when it isn't there. */
    private fun slaveOf(iconPath: String, icon: AmigaIcon): String? {
        val name = icon.value(SLAVE_SETTING) ?: return null
        val folder = iconPath.substringBeforeLast('/', "")
        val path = if (folder.isEmpty()) name else "$folder/$name"
        return lha.find(path)?.takeIf { isSlave(it.path) }?.path
    }

    companion object {
        /** A slave: WHDLoad starts the game with it. */
        val SLAVE = FileType("SLAVE")
        /** An icon that runs WHDLoad with a slave in the archive, and its settings. */
        val ICON = FileType("ICON")

        private const val SLAVE_SETTING = "SLAVE"
        /** Options the app sets itself: the slave, and where saves go ([AmigaWhdload]). */
        private val OVERRIDDEN = setOf("Slave", "SavePath")
        private const val MAX_ICON_BYTES = 256L * 1024

        private fun isSlave(path: String) = path.endsWith(".slave", ignoreCase = true)

        /**
         * The archive's files as PROGRAMS lists them: each icon that runs
         * WHDLoad with a slave in it an [ICON], each slave a [SLAVE], the rest
         * not started. Throws [IOException] for an archive it can't read.
         */
        fun files(lha: LhaArchive): List<DiskFile> {
            val game = AmigaWhdloadGame(lha)
            return lha.entries.filter { !it.isFolder }.map { entry ->
                val type = when {
                    isSlave(entry.path) -> SLAVE
                    entry.name.endsWith(".info", ignoreCase = true) && game.iconOf(entry.path)?.let { game.slaveOf(entry.path, it) } != null -> ICON
                    else -> null
                }
                DiskFile(entry.path, type)
            }
        }

        /** Of an archive's [files], its programs: its WHDLoad icons, or, with none, its slaves. */
        fun programPaths(files: List<DiskFile>): List<String> {
            val icons = files.filter { it.startType == ICON }
            return (icons.ifEmpty { files.filter { it.startType == SLAVE } }).map { it.name }
        }

        /** A program as the player knows it: its icon's or slave's name, without folder, ".info" or ".slave". */
        fun title(path: String): String = path.substringAfterLast('/').substringBeforeLast('.')
    }
}

/**
 * One way to start a WHDLoad game: its [path] in the archive (an icon or a
 * slave), the [slave] WHDLoad runs, and the icon's settings for it as
 * WHDLoad's [arguments] ("Custom1=1", [WhdloadOptions.argument]).
 */
internal data class WhdloadProgram(val path: String, val slave: String, val arguments: List<String>)
