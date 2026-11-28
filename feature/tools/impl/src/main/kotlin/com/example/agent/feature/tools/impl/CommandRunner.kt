package com.example.agent.feature.tools.impl

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

public data class CommandResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
    val timedOut: Boolean = false,
    val truncated: Boolean = false,
)

/** Replaceable command executor; unit tests inject a fake. */
public interface CommandRunner {
    public suspend fun run(
        workingDirectory: File,
        program: String,
        args: List<String>,
    ): CommandResult
}

public class CommandExecutionException(
    message: String,
) : Exception(message)

/**
 * Executes one of the allow-listed binaries with a fixed working directory and no shell.
 *
 * stdout and stderr are drained concurrently to avoid pipe deadlocks. Their combined captured
 * output is capped at [maxOutputBytes], and the process is killed after [timeoutMillis].
 */
public class AndroidCommandRunner(
    private val timeoutMillis: Long = DEFAULT_TIMEOUT_MILLIS,
    private val maxOutputBytes: Int = DEFAULT_MAX_OUTPUT_BYTES,
    private val systemBin: File = File("/system/bin"),
) : CommandRunner {
    override suspend fun run(
        workingDirectory: File,
        program: String,
        args: List<String>,
    ): CommandResult =
        withContext(Dispatchers.IO) {
            val executable =
                File(systemBin, program)
                    .takeIf { it.isFile && it.canExecute() }
                    ?.absolutePath
                    ?: program
            val command = ArrayList<String>(args.size + 1)
            command += executable
            command += args

            val process =
                try {
                    ProcessBuilder(command)
                        .directory(workingDirectory)
                        .redirectErrorStream(false)
                        .start()
                } catch (_: IOException) {
                    throw CommandExecutionException("Failed to start command '$program'.")
                } catch (_: SecurityException) {
                    throw CommandExecutionException("Not allowed to start command '$program'.")
                }

            val budget = OutputBudget(maxOutputBytes)
            val stdout = ByteArrayOutputStream()
            val stderr = ByteArrayOutputStream()
            val stdoutThread =
                thread(start = true, isDaemon = true) {
                    drain(process.inputStream, stdout, budget)
                }
            val stderrThread =
                thread(start = true, isDaemon = true) {
                    drain(process.errorStream, stderr, budget)
                }

            var finished = false
            try {
                finished = process.waitFor(timeoutMillis, TimeUnit.MILLISECONDS)
                if (!finished) {
                    process.destroyForcibly()
                    process.waitFor(DESTROY_WAIT_SECONDS, TimeUnit.SECONDS)
                }
                stdoutThread.join(STREAM_JOIN_MILLIS)
                stderrThread.join(STREAM_JOIN_MILLIS)
            } catch (e: InterruptedException) {
                process.destroyForcibly()
                Thread.currentThread().interrupt()
                throw CommandExecutionException("Command was interrupted.")
            } finally {
                runCatching { process.inputStream.close() }
                runCatching { process.errorStream.close() }
            }

            val exitCode = if (finished) runCatching { process.exitValue() }.getOrDefault(-1) else -1
            CommandResult(
                exitCode = exitCode,
                stdout = stdout.toByteArray().toString(Charsets.UTF_8),
                stderr = stderr.toByteArray().toString(Charsets.UTF_8),
                timedOut = !finished,
                truncated = budget.truncated,
            )
        }

    private fun drain(
        input: InputStream,
        output: ByteArrayOutputStream,
        budget: OutputBudget,
    ) {
        val buffer = ByteArray(DRAIN_BUFFER_SIZE)
        try {
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                val allowed = budget.claim(read)
                if (allowed > 0) output.write(buffer, 0, allowed)
            }
        } catch (_: IOException) {
            // The process was killed or the pipe closed; partial output is still useful.
        }
    }

    private class OutputBudget(
        private val maxBytes: Int,
    ) {
        private var remaining = maxBytes

        @Volatile
        var truncated: Boolean = false
            private set

        @Synchronized
        fun claim(requested: Int): Int {
            val allowed = minOf(requested, remaining)
            if (allowed < requested) truncated = true
            remaining -= allowed
            return allowed
        }
    }

    private companion object {
        const val DEFAULT_TIMEOUT_MILLIS = 10_000L
        const val DEFAULT_MAX_OUTPUT_BYTES = 16 * 1024
        const val DESTROY_WAIT_SECONDS = 2L
        const val STREAM_JOIN_MILLIS = 1_000L
        const val DRAIN_BUFFER_SIZE = 8 * 1024
    }
}
