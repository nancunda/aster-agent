package com.example.agent.feature.tools.impl

/**
 * Parses the `li.b_algo` blocks returned by Bing's mobile HTML page.
 *
 * Kept separate from the HTTP layer so it can be tested against inline sample documents without
 * touching the network.
 */
public object BingHtmlParser {
    private val algoOpen =
        Regex(
            """<li[^>]*\bclass\s*=\s*["'][^"']*\bb_algo\b[^"']*["'][^>]*>""",
            RegexOption.IGNORE_CASE,
        )
    private val headerLink =
        Regex(
            """<div[^>]*\bclass\s*=\s*["'][^"']*\bb_algoheader\b[^"']*["'][^>]*>\s*""" +
                """<a[^>]*\bhref\s*=\s*["']([^"']+)["'][^>]*>(.*?)</a>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
    private val headingLink =
        Regex(
            """<h2[^>]*>\s*<a[^>]*\bhref\s*=\s*["']([^"']+)["'][^>]*>(.*?)</a>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
    private val firstParagraph =
        Regex(
            """<p[^>]*>(.*?)</p>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )

    public fun parse(
        html: String,
        maxResults: Int,
    ): List<WebSearchResult> {
        if (maxResults <= 0) return emptyList()
        val results = mutableListOf<WebSearchResult>()
        var cursor = 0
        while (results.size < maxResults) {
            val opening = algoOpen.find(html, cursor) ?: break
            val blockStart = opening.range.last + 1
            val closingIndex = html.indexOf("</li>", blockStart, ignoreCase = true)
            val blockEnd = if (closingIndex == -1) html.length else closingIndex
            if (blockEnd > blockStart) {
                val block = html.substring(blockStart, blockEnd)
                parseBlock(block)?.let(results::add)
            }
            cursor = if (closingIndex == -1) html.length else closingIndex + "</li>".length
        }
        return results
    }

    private fun parseBlock(block: String): WebSearchResult? {
        val link = headerLink.find(block) ?: headingLink.find(block) ?: return null
        val url = HtmlText.decodeEntities(link.groupValues[1]).trim()
        val title = HtmlText.stripHtml(link.groupValues[2])
        if (url.isEmpty() || title.isEmpty()) return null
        if (url.any { it.isWhitespace() || it.code < 0x20 }) return null
        if (!url.startsWith("https://", ignoreCase = true) && !url.startsWith("http://", ignoreCase = true)) {
            return null
        }
        if (url.contains("bing.com/ck/a", ignoreCase = true)) return null

        val snippet =
            firstParagraph
                .find(block)
                ?.groupValues
                ?.get(1)
                ?.let(HtmlText::stripHtml)
                .orEmpty()
        return WebSearchResult(title = title, url = url, snippet = snippet)
    }
}
