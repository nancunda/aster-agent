package com.example.agent.feature.tools.impl

/** Small, dependency-free HTML helpers shared by search snippets and URL fetches. */
internal object HtmlText {
    private val blockedBlocks =
        Regex(
            "<(script|style|noscript|svg|head)\\b[^>]*>.*?</\\1\\s*>",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
    private val lineBreaks = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)
    private val blockEnds =
        Regex(
            "</(p|div|li|tr|td|th|h[1-6]|section|article|header|footer|pre|blockquote|ul|ol|table)\\s*>",
            RegexOption.IGNORE_CASE,
        )
    private val anyTag = Regex("<[^>]*>", RegexOption.DOT_MATCHES_ALL)
    private val horizontalWhitespace = Regex("[\\t\\u000B\\f\\r ]+")
    private val controlCharacters = Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F]")
    private val entity = Regex("&(#[0-9]+|#x[0-9a-fA-F]+|[a-zA-Z]+);")
    private val inlineWhitespace = Regex("\\s+")

    fun stripHtml(input: String): String =
        decodeEntities(anyTag.replace(input, " "))
            .replace(inlineWhitespace, " ")
            .replace(controlCharacters, "")
            .trim()

    /** Converts an HTML document into readable plain text with compressed whitespace. */
    fun documentToText(html: String): String {
        var text = blockedBlocks.replace(html, " ")
        text = lineBreaks.replace(text, "\n")
        text = blockEnds.replace(text, "\n")
        text = anyTag.replace(text, " ")
        text = decodeEntities(text)
        text = controlCharacters.replace(text, "")
        return text
            .lineSequence()
            .map { line -> horizontalWhitespace.replace(line, " ").trim() }
            .filter(String::isNotEmpty)
            .joinToString("\n")
    }

    fun decodeEntities(input: String): String =
        entity.replace(input) { match ->
            val token = match.groupValues[1]
            when {
                token.startsWith("#x", ignoreCase = true) ->
                    codePointToString(token.drop(2).toIntOrNull(16)) ?: match.value
                token.startsWith("#") ->
                    codePointToString(token.drop(1).toIntOrNull()) ?: match.value
                else -> NAMED_ENTITIES[token.lowercase()] ?: match.value
            }
        }

    private fun codePointToString(codePoint: Int?): String? {
        if (codePoint == null || !Character.isValidCodePoint(codePoint)) return null
        if (codePoint in 0xD800..0xDFFF) return null
        return StringBuilder().appendCodePoint(codePoint).toString()
    }

    private val NAMED_ENTITIES: Map<String, String> =
        mapOf(
            "amp" to "&",
            "lt" to "<",
            "gt" to ">",
            "quot" to "\"",
            "apos" to "'",
            "nbsp" to " ",
            "ndash" to "\u2013",
            "mdash" to "\u2014",
            "hellip" to "\u2026",
            "lsquo" to "\u2018",
            "rsquo" to "\u2019",
            "ldquo" to "\u201C",
            "rdquo" to "\u201D",
            "middot" to "\u00B7",
            "bull" to "\u2022",
            "copy" to "\u00A9",
            "reg" to "\u00AE",
            "trade" to "\u2122",
        )
}
