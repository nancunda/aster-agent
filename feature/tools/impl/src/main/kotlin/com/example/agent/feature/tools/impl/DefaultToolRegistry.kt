package com.example.agent.feature.tools.impl

import com.example.agent.application.ToolRegistryPort
import com.example.agent.application.ToolResult
import com.example.agent.application.ToolSpec
import com.example.agent.domain.ToolCall
import kotlinx.coroutines.CancellationException
import java.io.File
import java.io.IOException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

public class DefaultToolRegistry(
    workspaceRoot: File,
    private val webSearch: WebSearch = BingWebSearch(),
    private val urlFetcher: UrlFetcher = OkHttpUrlFetcher(),
    private val commandRunner: CommandRunner = AndroidCommandRunner(),
) : ToolRegistryPort {
    private val files = WorkspaceFileTools(workspaceRoot)

    override fun tools(): List<ToolSpec> = TOOLS

    override suspend fun execute(call: ToolCall): ToolResult =
        try {
            when (call.name) {
                CURRENT_TIME_TOOL.name -> currentTime(call)
                SEARCH_WEB_TOOL.name -> searchWeb(call)
                FETCH_URL_TOOL.name -> fetchUrl(call)
                LIST_FILES_TOOL.name -> listFiles(call)
                READ_FILE_TOOL.name -> readFile(call)
                WRITE_FILE_TOOL.name -> writeFile(call)
                EDIT_FILE_TOOL.name -> editFile(call)
                RUN_COMMAND_TOOL.name -> runCommand(call)
                else -> errorResult(call, "Unknown tool: ${call.name.take(MAX_TOOL_NAME_CHARS)}")
            }
        } catch (e: ToolArgumentException) {
            errorResult(call, e.message.orEmpty())
        } catch (e: CommandExecutionException) {
            errorResult(call, e.message.orEmpty())
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            errorResult(call, "Tool execution failed: ${safeMessage(e)}")
        } catch (_: Exception) {
            errorResult(call, "Tool execution failed unexpectedly.")
        }

    private fun currentTime(call: ToolCall): ToolResult {
        ToolArguments.parse(call.name, call.argumentsJson, allowedFields = emptySet())
        return successResult(call, ZonedDateTime.now().format(TIME_FORMATTER))
    }

    private suspend fun searchWeb(call: ToolCall): ToolResult {
        val arguments =
            ToolArguments.parse(
                call.name,
                call.argumentsJson,
                allowedFields = setOf("query", "max_results"),
            )
        val query = normalizeWhitespace(arguments.requiredString("query", maxLength = 300))
        if (query.isEmpty()) {
            throw ToolArgumentException("Invalid arguments for search_web: query must not be blank")
        }
        val maxResults = arguments.optionalInt("max_results", min = 1, max = 8, default = 5)
        val results = rankSearchResults(query, webSearch.search(query, maxResults))
        if (results.isEmpty()) {
            return errorResult(call, "No web results found for \"$query\". Try a different query.")
        }
        val content =
            buildString {
                append("Search results for \"")
                append(query)
                append("\":")
                results.take(maxResults).forEachIndexed { index, result ->
                    append("\n")
                    append(index + 1)
                    append(". ")
                    append(result.title)
                    append("\n   URL: ")
                    append(result.url)
                    append("\n   Snippet: ")
                    append(result.snippet.ifBlank { "(no snippet)" })
                }
                if (query.contains("official", ignoreCase = true) &&
                    !hasExactBrandDomain(query, results.first())
                ) {
                    append(
                        "\n\nNote: no exact-match domain was found among these results; " +
                            "verify official sources before relying on them.",
                    )
                }
            }
        return successResult(call, content)
    }

    private suspend fun fetchUrl(call: ToolCall): ToolResult {
        val arguments =
            ToolArguments.parse(
                call.name,
                call.argumentsJson,
                allowedFields = setOf("url", "max_chars"),
            )
        val rawUrl = arguments.requiredString("url", maxLength = UrlSafety.MAX_URL_CHARS)
        val maxChars = arguments.optionalInt("max_chars", min = 1000, max = 20_000, default = 6000)
        val uri = UrlSafety.validate(rawUrl)
        val page = urlFetcher.fetch(uri.toString())
        val text = page.text.trim()
        if (text.isEmpty()) {
            return errorResult(call, "No readable text found at ${page.url}")
        }
        val truncated = text.length > maxChars
        val shown = if (truncated) text.take(maxChars).trimEnd() else text
        val content =
            buildString {
                append("Fetched ")
                append(page.url)
                append("\nCharacters: ")
                append(text.length)
                if (truncated) append(" (showing first $maxChars)")
                append("\n\n")
                append(shown)
            }
        return successResult(call, content)
    }

    private fun listFiles(call: ToolCall): ToolResult {
        val arguments =
            ToolArguments.parse(
                call.name,
                call.argumentsJson,
                allowedFields = setOf("path", "recursive"),
            )
        val path = arguments.optionalString("path", maxLength = MAX_PATH_CHARS, default = ".")
        val recursive = arguments.optionalBoolean("recursive", default = false)
        return successResult(call, files.list(path, recursive))
    }

    private fun readFile(call: ToolCall): ToolResult {
        val arguments =
            ToolArguments.parse(
                call.name,
                call.argumentsJson,
                allowedFields = setOf("path", "max_bytes"),
            )
        val path = arguments.requiredString("path", maxLength = MAX_PATH_CHARS)
        val maxBytes = arguments.optionalInt("max_bytes", min = 1, max = MAX_READ_BYTES, default = 16_384)
        return successResult(call, files.read(path, maxBytes))
    }

    private fun writeFile(call: ToolCall): ToolResult {
        val arguments =
            ToolArguments.parse(
                call.name,
                call.argumentsJson,
                allowedFields = setOf("path", "content"),
            )
        val path = arguments.requiredString("path", maxLength = MAX_PATH_CHARS)
        val content = arguments.requiredString("content", maxLength = MAX_FILE_CHARS)
        return successResult(call, files.write(path, content))
    }

    private fun editFile(call: ToolCall): ToolResult {
        val arguments =
            ToolArguments.parse(
                call.name,
                call.argumentsJson,
                allowedFields = setOf("path", "old_text", "new_text"),
            )
        val path = arguments.requiredString("path", maxLength = MAX_PATH_CHARS)
        val oldText = arguments.requiredString("old_text", maxLength = MAX_FILE_CHARS)
        val newText = arguments.requiredString("new_text", maxLength = MAX_FILE_CHARS)
        return successResult(call, files.edit(path, oldText, newText))
    }

    private suspend fun runCommand(call: ToolCall): ToolResult {
        val arguments =
            ToolArguments.parse(
                call.name,
                call.argumentsJson,
                allowedFields = setOf("program", "args"),
            )
        val program = arguments.requiredString("program", maxLength = 64)
        val commandArgs =
            arguments.optionalStringList(
                "args",
                maxItems = CommandPolicy.MAX_ARGS,
                maxItemLength = CommandPolicy.MAX_ARG_CHARS,
            )
        CommandPolicy.validate(program, commandArgs)
        val result = commandRunner.run(files.directory, program, commandArgs)
        val content =
            buildString {
                append("Command: ")
                append(program)
                if (commandArgs.isNotEmpty()) {
                    append(' ')
                    append(commandArgs.joinToString(" "))
                }
                append('\n')
                if (result.timedOut) append("Timed out after 10 seconds.\n")
                append("Exit code: ")
                append(result.exitCode)
                append("\nStdout:\n")
                append(result.stdout.ifEmpty { "(empty)" })
                append("\nStderr:\n")
                append(result.stderr.ifEmpty { "(empty)" })
                if (result.truncated) append("\n(output truncated at 16 KB)")
            }
        return ToolResult(
            callId = call.id.value,
            content = content,
            isError = result.timedOut || result.exitCode != 0,
        )
    }

    private fun successResult(
        call: ToolCall,
        content: String,
    ): ToolResult = ToolResult(callId = call.id.value, content = content)

    private fun errorResult(
        call: ToolCall,
        message: String,
    ): ToolResult =
        ToolResult(
            callId = call.id.value,
            content = message.ifBlank { "Tool execution failed." },
            isError = true,
        )

    private fun safeMessage(error: Exception): String =
        error.message
            ?.trim()
            ?.take(MAX_ERROR_CHARS)
            ?.ifEmpty { "network error" } ?: "network error"

    private fun normalizeWhitespace(value: String): String = value.replace(WHITESPACE, " ").trim()

    private companion object {
        const val MAX_TOOL_NAME_CHARS = 100
        const val MAX_PATH_CHARS = 512
        const val MAX_READ_BYTES = 64 * 1024
        const val MAX_FILE_CHARS = 128 * 1024
        const val MAX_ERROR_CHARS = 300
        val WHITESPACE = Regex("\\s+")
        val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z")

        val CURRENT_TIME_TOOL =
            ToolSpec(
                name = "get_current_time",
                description =
                    "Return the device's current local date and time. Use when the user asks for the current " +
                        "time or date, or when a task depends on today's date. Do not use it to estimate elapsed " +
                        "time or to infer the user's timezone.",
                parametersJson =
                    """{"type":"object","properties":{},"required":[],"additionalProperties":false}""",
            )

        val SEARCH_WEB_TOOL =
            ToolSpec(
                name = "search_web",
                description =
                    "Search the public web for current or external information. Use for recent events, live " +
                        "facts, prices, releases, or anything you cannot verify from reasoning alone; use " +
                        "fetch_url to read a specific page in full. Do not use it for pure reasoning, math, or " +
                        "stable knowledge you already know. Returns up to 8 results with title, URL and snippet. " +
                        "The default Bing HTML backend may be rate limited.",
                parametersJson =
                    """{"type":"object","properties":{"query":{"type":"string","minLength":1,"maxLength":300},""" +
                        """"max_results":{"type":"integer","minimum":1,"maximum":8,"default":5}},""" +
                        """"required":["query"],"additionalProperties":false}""",
            )

        val FETCH_URL_TOOL =
            ToolSpec(
                name = "fetch_url",
                description =
                    "Fetch a known public HTTPS page and return readable text with HTML and scripts removed. " +
                        "Use after search_web when you need the full text of a specific result, or when the user " +
                        "provides a public URL. Only port 443 and public hosts are allowed; localhost, private " +
                        "networks and non-HTTPS URLs are rejected. Content is truncated to max_chars.",
                parametersJson =
                    """{"type":"object","properties":{"url":{"type":"string","maxLength":2048},""" +
                        """"max_chars":{"type":"integer","minimum":1000,"maximum":20000,"default":6000}},""" +
                        """"required":["url"],"additionalProperties":false}""",
            )

        val LIST_FILES_TOOL =
            ToolSpec(
                name = "list_files",
                description =
                    "List files and directories inside the agent workspace. Use to discover files before " +
                        "reading or editing. Paths must be relative to the workspace root. Absolute paths, '..', " +
                        "and paths outside the workspace are rejected.",
                parametersJson =
                    """{"type":"object","properties":{"path":{"type":"string","maxLength":512,"default":"."},""" +
                        """"recursive":{"type":"boolean","default":false}},""" +
                        """"required":[],"additionalProperties":false}""",
            )

        val READ_FILE_TOOL =
            ToolSpec(
                name = "read_file",
                description =
                    "Read a UTF-8 text file from the agent workspace. Use when you need existing content before " +
                        "answering or editing. Paths must be relative to the workspace. Reads at most max_bytes " +
                        "(default 16 KB, hard limit 64 KB).",
                parametersJson =
                    """{"type":"object","properties":{"path":{"type":"string","maxLength":512},""" +
                        """"max_bytes":{"type":"integer","minimum":1,"maximum":65536,"default":16384}},""" +
                        """"required":["path"],"additionalProperties":false}""",
            )

        val WRITE_FILE_TOOL =
            ToolSpec(
                name = "write_file",
                description =
                    "Create or overwrite a UTF-8 text file inside the agent workspace. Use for new files or full " +
                        "rewrites; prefer edit_file for small changes. Paths must be relative to the workspace. " +
                        "Parent directories are created automatically; content is limited to 128 KB.",
                parametersJson =
                    """{"type":"object","properties":{"path":{"type":"string","maxLength":512},""" +
                        """"content":{"type":"string","maxLength":131072}},""" +
                        """"required":["path","content"],"additionalProperties":false}""",
            )

        val EDIT_FILE_TOOL =
            ToolSpec(
                name = "edit_file",
                description =
                    "Replace old_text with new_text in a workspace file. Use for targeted edits; old_text must " +
                        "occur exactly once. Paths must be relative to the workspace and the file is limited " +
                        "to 128 KB.",
                parametersJson =
                    """{"type":"object","properties":{"path":{"type":"string","maxLength":512},""" +
                        """"old_text":{"type":"string","maxLength":131072},""" +
                        """"new_text":{"type":"string","maxLength":131072}},""" +
                        """"required":["path","old_text","new_text"],"additionalProperties":false}""",
            )

        val RUN_COMMAND_TOOL =
            ToolSpec(
                name = "run_command",
                description =
                    "Run a read-only, allow-listed command inside the workspace without a shell. Use only when " +
                        "file tools cannot answer, such as counting lines or filtering text. Allowed programs: " +
                        "ls, pwd, cat, head, tail, wc, grep, date, echo. No pipes, redirects, shell syntax, " +
                        "absolute paths, '..' or '~'. Timeout 10s, output 16 KB.",
                parametersJson =
                    """{"type":"object","properties":{"program":{"type":"string","enum":[""" +
                        """"ls","pwd","cat","head","tail","wc","grep","date","echo"]},""" +
                        """"args":{"type":"array","maxItems":20,"items":{"type":"string","maxLength":200}}},""" +
                        """"required":["program"],"additionalProperties":false}""",
            )

        val TOOLS: List<ToolSpec> =
            listOf(
                CURRENT_TIME_TOOL,
                SEARCH_WEB_TOOL,
                FETCH_URL_TOOL,
                LIST_FILES_TOOL,
                READ_FILE_TOOL,
                WRITE_FILE_TOOL,
                EDIT_FILE_TOOL,
                RUN_COMMAND_TOOL,
            )
    }
}
