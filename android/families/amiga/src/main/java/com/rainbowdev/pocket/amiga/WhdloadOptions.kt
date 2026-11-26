package com.rainbowdev.pocket.amiga

/**
 * WHDLoad's options an icon can set, as WHDLoad's own manual lists them
 * (Docs/en/opt.html in its package: "Local" options), each with its type:
 * what [argument] takes from an icon's tool types for WHDLoad's command
 * line, as WHDLoad itself takes them when an icon starts it on Workbench.
 *
 * On Workbench, WHDLoad looks up the tool types it knows and ignores the
 * rest; its command line refuses anything it doesn't know ("Wrong number of
 * arguments"). So a tool type that isn't one of these (another tool's data,
 * a NewIcons picture's line, an option of a later WHDLoad) is left out: the
 * game starts, at worst without it. The list is the options every WHDLoad
 * the app takes knows (18.2 on, [AmigaWhdload.WHDLOAD_PACKAGE]): those added
 * since (per the manual's History.txt: NoWriteInfo and WriteCache 18.7,
 * ExecuteArgs 18.9, PreloadSmart 19.0, AddChipMem, AddExpMem and MemConfig
 * 20.0) are left out too, so an older WHDLoad never meets one it refuses.
 */
internal object WhdloadOptions {
    /** How an option takes its value. */
    enum class Kind {
        /** On when named: "Preload". */
        SWITCH,
        /** A number, decimal on the command line though an icon may give it in hex ("$1F"). */
        NUMBER,
        /** Text: "Data=data", quoted on the command line. */
        TEXT
    }

    private val SWITCHES = listOf(
        "BranchCache", "ButtonWait", "Cache", "Chk", "ChkAudPt", "ChkBltHog", "ChkBltSize", "ChkBltWait", "ChkColBst",
        "ChkCopCon", "ChkInts", "ChipNoCache", "CoreDump", "D", "DblNTSC", "DblPAL", "DCache", "ExpChip", "ExpLocal",
        "Exp24Bit", "FileLog", "FullChip", "MMU", "NoAutoVec", "NoCache", "NoFileCache", "NoFilter", "NoFlushMem",
        "NoMMU", "NoNetwork", "NoResInt", "NoReq", "NoVBRMove", "NoWriteCache", "NTSC", "PAL", "Preload", "Snoop",
        "SnoopAGA", "SnoopECS", "SnoopOCS", "StoreBuffer", "SuperScalar", "Trace", "TraceCon"
    )
    private val NUMBERS = listOf(
        "ConfigDelay", "Custom1", "Custom2", "Custom3", "Custom4", "Custom5", "DebugKey", "FreezeKey", "LogBuffer",
        "PreloadSize", "QuitKey", "RestartKey", "SplashDelay", "TimeOut", "WriteDelay"
    )
    private val TEXTS = listOf(
        "Config", "Custom", "Data", "ExecuteCleanup", "ExecutePreDisk", "ExecutePostDisk", "ExecuteStartup",
        "SaveDir", "SavePath", "Slave"
    )

    /** The options, by their names as the manual writes them, each with its kind. */
    val all: Map<String, Kind> =
        (SWITCHES.map { it to Kind.SWITCH } + NUMBERS.map { it to Kind.NUMBER } + TEXTS.map { it to Kind.TEXT }).toMap()

    /** Each option by its name in lower case, as an icon may write it: its name as the manual writes it, and its kind. */
    private val OPTIONS: Map<String, Pair<String, Kind>> = all.entries.associate { (name, kind) -> name.lowercase() to (name to kind) }

    /**
     * Tool type [toolType] ("CUSTOM1=$1F", "Preload", "Data=my data") as
     * WHDLoad's command-line argument ("Custom1=31", "Preload",
     * "Data=\"my data\""); null when WHDLoad wouldn't take it from an icon:
     * not one of its options, or a number that isn't one.
     */
    fun argument(toolType: String): String? {
        val (name, kind) = OPTIONS[toolType.substringBefore('=').trim().lowercase()] ?: return null
        val value = toolType.substringAfter('=', "").trim()
        return when (kind) {
            // Named is on, whatever follows: Workbench's lookup only asks whether it's there.
            Kind.SWITCH -> name
            Kind.NUMBER -> number(value)?.let { "$name=$it" }
            Kind.TEXT -> "$name=${quoted(value.removeSurrounding("\""))}"
        }
    }

    /** A tool type's number as decimal: "31", "-1", or hex as Workbench writes it, "$1F"; null when it isn't one. */
    private fun number(value: String): Long? =
        if (value.startsWith('$')) value.drop(1).toLongOrNull(16) else value.toLongOrNull()

    /** [text] in AmigaDOS quotes: its own quotes and asterisks escaped with "*". */
    private fun quoted(text: String) = "\"" + text.replace("*", "**").replace("\"", "*\"") + "\""
}
