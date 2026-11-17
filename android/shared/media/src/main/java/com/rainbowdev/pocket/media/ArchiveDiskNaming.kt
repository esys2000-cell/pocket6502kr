package com.rainbowdev.pocket.media

/**
 * How an archive's disks are named ([DiskNaming]): the general rules for
 * game archives' file names ([ArchiveTitles], [ArchiveNames]) with the
 * archive's own [words].
 */
class ArchiveDiskNaming(words: ArchiveWords) : DiskNaming {
    val titles = ArchiveTitles(words)
    val names = ArchiveNames(words, titles)

    override fun groups(names: List<String>) = titles.groups(names)

    override fun displayTitle(fileName: String) = names.displayTitle(fileName)

    override fun tags(fileName: String) = names.tags(fileName)

    /** The words after the game's shortest title name the disk ("ultima_v_castle": Castle). */
    override fun diskLabel(fileName: String, gameFiles: List<String>) =
        names.diskLabel(fileName, gameFiles.map(titles::title).minByOrNull { it.size }.orEmpty())

    override fun orderKey(label: String?, fileName: String) = names.orderKey(label, fileName)

    override fun guessBoot(disks: List<Pair<String, String?>>) = names.guessBoot(disks)

    override fun disksToOffer(current: String, names: List<String>) = titles.disksToOffer(current, names)
}
