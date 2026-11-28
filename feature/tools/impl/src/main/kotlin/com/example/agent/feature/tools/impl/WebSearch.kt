package com.example.agent.feature.tools.impl

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder

public data class WebSearchResult(
    val title: String,
    val url: String,
    val snippet: String,
)

/** Replaceable search backend (Brave, Tavily, a backend proxy, ...). */
public interface WebSearch {
    public suspend fun search(
        query: String,
        maxResults: Int,
    ): List<WebSearchResult>
}

/**
 * Keyless default search backed by Bing's HTML result page.
 *
 * Bing may serve a different DOM to desktop clients, so this implementation sends a mobile
 * Chrome user agent. It is best-effort: HTML scraping is inherently brittle and Bing can rate
 * limit or challenge automated requests. Production deployments should prefer a search API or a
 * backend proxy.
 */
public class BingWebSearch(
    client: OkHttpClient = HttpSupport.defaultClient(),
) : WebSearch {
    private val client = client

    override suspend fun search(
        query: String,
        maxResults: Int,
    ): List<WebSearchResult> =
        withContext(Dispatchers.IO) {
            val encodedQuery = URLEncoder.encode(query, Charsets.UTF_8.name())
            val request =
                Request
                    .Builder()
                    .url("$BING_SEARCH_URL?q=$encodedQuery&setlang=en")
                    .header("User-Agent", MOBILE_CHROME_USER_AGENT)
                    .header("Accept", "text/html,application/xhtml+xml")
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Bing search failed with HTTP ${response.code}")
                }
                val body = response.body
                val declaredLength = body.contentLength()
                if (declaredLength > HttpSupport.MAX_RESPONSE_BYTES) {
                    throw IOException("Bing search response exceeded the 1 MB limit")
                }
                val html =
                    body.byteStream().use { stream ->
                        String(HttpSupport.readBounded(stream, HttpSupport.MAX_RESPONSE_BYTES), Charsets.UTF_8)
                    }
                BingHtmlParser.parse(html, maxResults)
            }
        }

    private companion object {
        const val BING_SEARCH_URL = "https://www.bing.com/search"
        const val MOBILE_CHROME_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    }
}
