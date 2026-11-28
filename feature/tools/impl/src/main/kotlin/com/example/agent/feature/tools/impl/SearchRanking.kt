package com.example.agent.feature.tools.impl

import java.net.URI
import java.util.Locale

/**
 * Lightweight, provider-agnostic ranking for raw search results.
 *
 * Search HTML often puts an SEO/仿站 result first. Prefer hosts whose registrable label exactly
 * matches a meaningful query token (`openai.com` for "OpenAI official website"), then hosts with
 * the token as a subdomain, then hosts that merely contain the token. The original provider order
 * remains the tie-breaker.
 */
internal fun rankSearchResults(
    query: String,
    results: List<WebSearchResult>,
): List<WebSearchResult> {
    val tokens = meaningfulTokens(query)
    if (tokens.isEmpty()) return results

    return results
        .withIndex()
        .sortedWith(
            compareByDescending<IndexedValue<WebSearchResult>> { (_, result) ->
                scoreResult(tokens, result)
            }.thenBy { it.index },
        ).map { it.value }
}

/** True when the top result's registrable domain exactly matches a query brand token. */
internal fun hasExactBrandDomain(
    query: String,
    result: WebSearchResult,
): Boolean {
    val tokens = meaningfulTokens(query)
    val labels = hostLabels(result.url) ?: return false
    val root = labels.getOrNull(labels.size - 2) ?: return false
    return root in tokens
}

private fun scoreResult(
    tokens: Set<String>,
    result: WebSearchResult,
): Int {
    val labels = hostLabels(result.url) ?: return 0
    val root = labels.getOrNull(labels.size - 2).orEmpty()
    val subdomains = labels.dropLast(2)
    var score = 0
    if (root in tokens) score += 50
    if (subdomains.any { it in tokens }) score += 20
    if (root !in tokens && tokens.any { token -> root.contains(token) }) score += 5

    val title = result.title.lowercase(Locale.ROOT)
    if (tokens.any { title.contains(it) }) score += 2
    if (result.url.startsWith("https://", ignoreCase = true)) score += 1
    return score
}

private fun hostLabels(url: String): List<String>? =
    runCatching {
        URI(url)
            .host
            ?.removePrefix("www.")
            ?.lowercase(Locale.ROOT)
            ?.split('.')
            ?.filter(String::isNotBlank)
    }.getOrNull()

private fun meaningfulTokens(query: String): Set<String> =
    query
        .lowercase(Locale.ROOT)
        .split(TOKEN_SEPARATOR)
        .filter { token -> token.length >= MIN_TOKEN_LENGTH && token !in STOP_WORDS }
        .toSet()

private val TOKEN_SEPARATOR = Regex("[^a-z0-9]+")
private const val MIN_TOKEN_LENGTH = 3
private val STOP_WORDS =
    setOf(
        "the",
        "and",
        "for",
        "with",
        "from",
        "what",
        "who",
        "how",
        "are",
        "is",
        "use",
        "search",
        "web",
        "online",
        "current",
        "latest",
        "official",
        "website",
        "site",
        "about",
        "tell",
        "find",
    )
