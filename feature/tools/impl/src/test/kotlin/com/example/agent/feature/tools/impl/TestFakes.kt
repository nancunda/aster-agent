package com.example.agent.feature.tools.impl

import com.example.agent.domain.ToolCall
import com.example.agent.domain.ToolCallId
import java.io.File

internal fun toolCall(
    name: String,
    argumentsJson: String,
): ToolCall = ToolCall(id = ToolCallId("call-$name"), name = name, argumentsJson = argumentsJson)

internal class FakeWebSearch(
    var results: List<WebSearchResult> = emptyList(),
) : WebSearch {
    var lastQuery: String? = null
    var lastMaxResults: Int? = null
    var calls: Int = 0

    override suspend fun search(
        query: String,
        maxResults: Int,
    ): List<WebSearchResult> {
        calls++
        lastQuery = query
        lastMaxResults = maxResults
        return results.take(maxResults)
    }
}

internal class FakeUrlFetcher(
    var page: FetchedPage = FetchedPage(url = "https://example.com/", text = ""),
) : UrlFetcher {
    var lastUrl: String? = null
    var calls: Int = 0

    override suspend fun fetch(url: String): FetchedPage {
        calls++
        lastUrl = url
        return page
    }
}

internal class FakeCommandRunner(
    var result: CommandResult = CommandResult(exitCode = 0, stdout = "", stderr = ""),
) : CommandRunner {
    var lastWorkingDirectory: File? = null
    var lastProgram: String? = null
    var lastArgs: List<String>? = null
    var calls: Int = 0

    override suspend fun run(
        workingDirectory: File,
        program: String,
        args: List<String>,
    ): CommandResult {
        calls++
        lastWorkingDirectory = workingDirectory
        lastProgram = program
        lastArgs = args
        return result
    }
}

internal fun testRegistry(
    workspace: File,
    webSearch: WebSearch = FakeWebSearch(),
    urlFetcher: UrlFetcher = FakeUrlFetcher(),
    commandRunner: CommandRunner = FakeCommandRunner(),
): DefaultToolRegistry =
    DefaultToolRegistry(
        workspaceRoot = workspace,
        webSearch = webSearch,
        urlFetcher = urlFetcher,
        commandRunner = commandRunner,
    )
