package com.example.agent.feature.tools.impl

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URI
import java.util.concurrent.TimeUnit

public data class FetchedPage(
    val url: String,
    val text: String,
)

/** Replaceable page downloader used by `fetch_url`. */
public interface UrlFetcher {
    public suspend fun fetch(url: String): FetchedPage
}

/**
 * HTTPS-only fetcher with SSRF defenses, a 10 second budget and a 1 MB response cap.
 *
 * Redirects are followed manually so every hop is re-validated by [UrlSafety].
 */
public class OkHttpUrlFetcher(
    client: OkHttpClient = defaultClient(),
) : UrlFetcher {
    private val client =
        client
            .newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build()

    override suspend fun fetch(url: String): FetchedPage =
        withContext(Dispatchers.IO) {
            fetchPage(url)
        }

    private fun fetchPage(url: String): FetchedPage {
        var current = UrlSafety.validate(url)
        var redirects = 0
        val deadlineNanos = System.nanoTime() + FETCH_TIMEOUT_NANOS
        while (true) {
            val remainingNanos = deadlineNanos - System.nanoTime()
            if (remainingNanos <= 0) throw IOException("Fetch failed: timed out after 10 seconds")
            UrlSafety.resolvePublicAddresses(current)
            val call = client.newCall(buildRequest(current))
            call.timeout().timeout(remainingNanos, TimeUnit.NANOSECONDS)
            val response =
                try {
                    call.execute()
                } catch (e: IOException) {
                    throw IOException("Fetch failed: ${safeMessage(e)}")
                }
            var next: URI? = null
            response.use { result ->
                if (result.isRedirect) {
                    if (redirects >= MAX_REDIRECTS) {
                        throw IOException("Fetch failed: too many redirects")
                    }
                    val location = result.header("Location")
                    if (location.isNullOrBlank()) {
                        throw IOException("Fetch failed: redirect without a Location header")
                    }
                    next = UrlSafety.validate(current.resolve(location).toString())
                    redirects++
                } else {
                    if (!result.isSuccessful) {
                        throw IOException("Fetch failed: HTTP ${result.code}")
                    }
                    val body = result.body
                    val declaredLength = body.contentLength()
                    if (declaredLength > HttpSupport.MAX_RESPONSE_BYTES) {
                        throw IOException("Fetch failed: response exceeded the 1 MB limit")
                    }
                    val html =
                        body.byteStream().use { stream ->
                            String(
                                HttpSupport.readBounded(stream, HttpSupport.MAX_RESPONSE_BYTES),
                                Charsets.UTF_8,
                            )
                        }
                    return FetchedPage(
                        url = current.toString(),
                        text = HtmlText.documentToText(html),
                    )
                }
            }
            current = next ?: throw IOException("Fetch failed: redirect handling error")
        }
    }

    private fun buildRequest(uri: URI): Request =
        Request
            .Builder()
            .url(uri.toString())
            .header("User-Agent", DESKTOP_CHROME_USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml,text/plain;q=0.9")
            .header("Accept-Language", "en-US,en;q=0.8")
            .build()

    private fun safeMessage(error: Exception): String {
        val message = error.message?.trim().orEmpty()
        return if (message.isEmpty()) "network error" else message.take(MAX_ERROR_CHARS)
    }

    private companion object {
        const val MAX_REDIRECTS = 3
        const val MAX_ERROR_CHARS = 300
        val FETCH_TIMEOUT_NANOS: Long = TimeUnit.SECONDS.toNanos(10)
        const val DESKTOP_CHROME_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

        fun defaultClient(): OkHttpClient =
            HttpSupport
                .defaultClient()
                .newBuilder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .callTimeout(10, TimeUnit.SECONDS)
                .build()
    }
}
