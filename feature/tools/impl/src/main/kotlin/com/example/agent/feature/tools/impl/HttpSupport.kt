package com.example.agent.feature.tools.impl

import okhttp3.OkHttpClient
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeUnit

internal object HttpSupport {
    const val MAX_RESPONSE_BYTES: Int = 1_048_576
    const val NETWORK_TIMEOUT_SECONDS: Long = 12

    fun defaultClient(): OkHttpClient =
        OkHttpClient
            .Builder()
            .connectTimeout(NETWORK_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(NETWORK_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .callTimeout(NETWORK_TIMEOUT_SECONDS + 3, TimeUnit.SECONDS)
            .build()

    /** Reads at most [maxBytes]; throws if the stream has even one more byte. */
    fun readBounded(
        stream: InputStream,
        maxBytes: Int,
    ): ByteArray {
        val output = ByteArrayOutputStream(minOf(maxBytes, INITIAL_BUFFER_SIZE))
        val buffer = ByteArray(READ_BUFFER_SIZE)
        var total = 0
        while (true) {
            val read = stream.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                throw IOException("Response exceeded the ${maxBytes / 1024} KB limit")
            }
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private const val INITIAL_BUFFER_SIZE = 16 * 1024
    private const val READ_BUFFER_SIZE = 8 * 1024
}
