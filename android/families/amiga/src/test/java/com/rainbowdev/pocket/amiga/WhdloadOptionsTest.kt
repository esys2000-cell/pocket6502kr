package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.media.LhaArchive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/** An icon's tool types as WHDLoad's command line takes them ([WhdloadOptions]). */
class WhdloadOptionsTest {
    @Test
    fun anOptionIsWrittenAsWhdloadWritesItAnyCaseInTheIcon() {
        assertEquals("Preload", WhdloadOptions.argument("PRELOAD"))
        assertEquals("Custom1=1", WhdloadOptions.argument("custom1=1"))
        assertEquals("Slave=\"Turrican2.slave\"", WhdloadOptions.argument("Slave=Turrican2.slave"))
    }

    @Test
    fun aSwitchIsOnWhenNamedWhateverFollows() {
        assertEquals("as Workbench's lookup sees it", "NoVBRMove", WhdloadOptions.argument("NoVBRMove=yes"))
    }

    @Test
    fun aNumberIsDecimalOnTheCommandLineThoughTheIconMayGiveItInHex() {
        assertEquals("QuitKey=89", WhdloadOptions.argument("QuitKey=\$59"))
        assertEquals("Custom2=-1", WhdloadOptions.argument("Custom2=-1"))
        assertNull("not a number: WHDLoad wouldn't take it", WhdloadOptions.argument("Custom3=lots"))
    }

    @Test
    fun textIsQuotedItsOwnQuotesEscaped() {
        assertEquals("Data=\"my data\"", WhdloadOptions.argument("Data=my data"))
        assertEquals("already quoted, quoted once", "Data=\"my data\"", WhdloadOptions.argument("Data=\"my data\""))
        assertEquals("Custom=\"say *\"hi*\" **\"", WhdloadOptions.argument("Custom=say \"hi\" *"))
    }

    @Test
    fun whatIsntAnOptionEveryWhdloadTakesIsLeftOut() {
        listOf(
            "*** DON'T EDIT THE FOLLOWING LINES!! ***", "IM1=C||%!`B0", // a NewIcons picture
            "DONATE=yes", "Author=Wepl",                              // another tool's, or a note
            "Expert", "Proxy=host:80",                                // global or startup only, not an icon's
            "PreloadSmart", "NoWriteInfo", "AddChipMem=64"            // newer than WHDLoad 18.2
        ).forEach { assertNull(it, WhdloadOptions.argument(it)) }
    }

    /**
     * The list is the manual's, checked against it: the player's own WHDLoad
     * package (roms/amiga/WHDLoad_usr.lha, WHDLoad 20.1), its Docs/en/opt.html
     * table of options. Every option here is one an icon sets ("Local"), of the
     * same kind; every such option is here but those newer than 18.2. Skips
     * without the package.
     */
    @Test
    fun theListIsWhdloadsOwnManualsLessWhatsNewerThanTheOldestWhdloadTaken() {
        val pack = File(System.getProperty("pocket.amiga.roms").orEmpty(), AmigaRoms.WHDLOAD.canonicalName)
        assumeTrue("no $pack (the user's own; roms/amiga)", pack.isFile)
        val lha = LhaArchive(pack)
        val manual = String(lha.read(checkNotNull(lha.find("WHDLoad/Docs/en/opt.html")) { "no manual in $pack" }), Charsets.ISO_8859_1)
        val row = Regex("<tr[^>]*>(.*?)</tr>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val cell = Regex("<t[dh][^>]*>(.*?)</t[dh]>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val kinds = mapOf("switch" to WhdloadOptions.Kind.SWITCH, "numerical" to WhdloadOptions.Kind.NUMBER, "string" to WhdloadOptions.Kind.TEXT)
        val iconOptions = row.findAll(manual).mapNotNull { r ->
            val cells = cell.findAll(r.groupValues[1]).map { it.groupValues[1].replace(Regex("<[^>]+>"), "").trim() }.toList()
            cells.takeIf { it.size >= 3 && it[1] in kinds && it[2] == "x" }?.let { it[0] to kinds.getValue(it[1]) }
        }.toMap()
        assertEquals("the manual's table was read", true, iconOptions.size > 60)
        val newerThan182 = setOf("NoWriteInfo", "WriteCache", "ExecuteArgs", "PreloadSmart", "AddChipMem", "AddExpMem", "MemConfig")
        assertEquals("every icon option of the manual, but the newer ones, with its kind", iconOptions - newerThan182, WhdloadOptions.all)
    }
}
