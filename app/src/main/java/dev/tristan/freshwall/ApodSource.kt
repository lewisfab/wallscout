package dev.tristan.freshwall

import android.text.Html

/**
 * NASA's Astronomy Picture of the Day, read from the public feed on science.nasa.gov. The feed
 * lists the last 30 days, newest first. (NASA's APOD API at api.nasa.gov needs a key and was
 * down for weeks in December 2026, so the feed is used instead.)
 */
object ApodSource {
    private const val FEED = "https://science.nasa.gov/feed/apod-basic/"
    private const val ASSETS = "https://assets.science.nasa.gov/"

    private val ITEM = Regex("<item>(.*?)</item>", RegexOption.DOT_MATCHES_ALL)
    private val TITLE = Regex("<title>(.*?)</title>", RegexOption.DOT_MATCHES_ALL)
    private val LINK = Regex("<link>(.*?)</link>", RegexOption.DOT_MATCHES_ALL)
    /** Page slugs look like "apod-2026-december-8-carina-nebula-…". */
    private val DATE = Regex("apod-(\\d{4})-([a-z]+)-(\\d{1,2})-")
    /** The day's image, as a resized copy; the original sits under content/dam/ instead. */
    private val IMAGE = Regex(
        "https://assets\\.science\\.nasa\\.gov/dynamicimage/assets/(science/cds/apod/[^\"\\s<?]+\\.(?:jpe?g|png))",
        RegexOption.IGNORE_CASE,
    )
    /** Video days embed a player and show only a still from it. */
    private val VIDEO = Regex("<iframe|youtube\\.com|youtu\\.be|vimeo\\.com|first_frame", RegexOption.IGNORE_CASE)
    private val MONTHS = listOf(
        "january", "february", "march", "april", "may", "june",
        "july", "august", "september", "october", "november", "december",
    )

    /** Recent pictures, newest first. Video days and days without an image are left out. */
    fun recent(): List<Wallpaper> {
        val xml = String(WallhavenSource.download(FEED), Charsets.UTF_8)
        return ITEM.findAll(xml).mapNotNull { match ->
            val item = match.groupValues[1]
            val page = LINK.find(item)?.groupValues?.get(1)?.trim() ?: return@mapNotNull null
            val image = IMAGE.find(item)?.groupValues?.get(1) ?: return@mapNotNull null
            if (VIDEO.containsMatchIn(item)) return@mapNotNull null
            val (year, month, day) = DATE.find(page)?.destructured ?: return@mapNotNull null
            val m = MONTHS.indexOf(month) + 1
            if (m == 0) return@mapNotNull null
            val title = TITLE.find(item)?.groupValues?.get(1)?.let {
                Html.fromHtml(it.removePrefix("<![CDATA[").removeSuffix("]]>"), Html.FROM_HTML_MODE_LEGACY).toString().trim()
            }
            Wallpaper(
                id = "apod-$year-%02d-%02d".format(m, day.toInt()),
                imageUrl = ASSETS + "content/dam/" + image,
                pageUrl = page,
                width = 0, // not in the feed; checked after downloading
                height = 0,
                title = title,
            )
        }.distinctBy { it.id }.toList()
    }
}
