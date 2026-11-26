package com.pocket6502.asimov

import com.pocket6502.apple.core.AppleFormats
import com.pocket6502.apple.core.AppleModel
import com.pocket6502.apple.core.AppleSlots
import com.rainbowdev.pocket.online.OnlineEntry
import com.rainbowdev.pocket.online.OnlineMedia
import com.rainbowdev.pocket.online.OnlinePages
import com.rainbowdev.pocket.online.OnlineSource
import java.net.URLDecoder

/** The Asimov archive's Apple II disks: its folders, by their address, read from the mirror's folder pages ([pages]). */
class AsimovSource(private val pages: OnlinePages) : OnlineSource<String> {
    override val family = AppleModel.FAMILY
    override val sites = listOf("Asimov")
    override val title = "ASIMOV"
    override val media = MEDIA
    override val top = TOP_URL

    override suspend fun list(place: String): List<OnlineEntry<String>> = folder(place, pages.text(place))

    companion object {
        const val TOP_URL = "https://mirrors.apple2.org.za/ftp.apple.asimov.net/images/"

        /** The Apple's disks, and ShrinkIt archives named as ones it can't open. */
        val MEDIA = OnlineMedia(
            AppleFormats.IMAGES,
            AppleSlots.LARGEST_DISK_BYTES,
            cantOpen = AppleFormats.SHRINKIT.associateWith { "ShrinkIt" }
        )

        private val link = Regex("""<a\s+href="([^"?]+)"[^>]*>""", RegexOption.IGNORE_CASE)

        /**
         * The folder page [html] at [url]: its folders, then its files the
         * Apple takes ([MEDIA]), each in name order ignoring case. Links up, to
         * other sites and to sort orders are left out.
         */
        fun folder(url: String, html: String): List<OnlineEntry<String>> =
            link.findAll(html).mapNotNull { match ->
                val href = match.groupValues[1]
                if (href == "../" || href.startsWith("/") || href.startsWith("http")) return@mapNotNull null
                val name = URLDecoder.decode(href.trimEnd('/'), "UTF-8")
                when {
                    href.endsWith("/") -> OnlineEntry.Place(name, url + href)
                    MEDIA.isListed(name) -> OnlineEntry.File(name, url + href)
                    else -> null
                }
            }.sortedWith(compareBy({ it is OnlineEntry.File }, { it.name.lowercase() })).toList()
    }
}
