package com.example.agent.feature.tools.impl

import java.io.File

/** Allow-list and argument policy for `run_command`. */
internal object CommandPolicy {
    val ALLOWED_PROGRAMS: Set<String> =
        linkedSetOf("ls", "pwd", "cat", "head", "tail", "wc", "grep", "date", "echo")

    const val MAX_ARGS: Int = 20
    const val MAX_ARG_CHARS: Int = 200

    private val driveLetter = Regex("""^[A-Za-z]:""")
    private const val INVALID_PREFIX = "Invalid arguments for run_command: "

    fun validate(
        program: String,
        args: List<String>,
    ) {
        if (program !in ALLOWED_PROGRAMS) {
            throw invalid(
                "program must be one of: ${ALLOWED_PROGRAMS.joinToString(", ")}",
            )
        }
        if (args.size > MAX_ARGS) {
            throw invalid("args must contain at most $MAX_ARGS items")
        }
        args.forEachIndexed { index, arg ->
            if (arg.length > MAX_ARG_CHARS) {
                throw invalid("args[$index] must be at most $MAX_ARG_CHARS characters")
            }
            if (arg.contains('\u0000')) {
                throw invalid("args[$index] must not contain NUL")
            }
            if (arg.contains("..")) {
                throw invalid("args[$index] must not contain '..'")
            }
            if (arg.contains('~')) {
                throw invalid("args[$index] must not contain '~'")
            }
            if (arg.startsWith("/") ||
                arg.startsWith("\\") ||
                driveLetter.containsMatchIn(arg) ||
                File(arg).isAbsolute
            ) {
                throw invalid("args[$index] must not be an absolute path")
            }
        }
        if (program == "date" && args.any { it == "-s" || it.startsWith("--set") }) {
            throw invalid("date may not change the system clock")
        }
    }

    private fun invalid(detail: String): ToolArgumentException = ToolArgumentException(INVALID_PREFIX + detail)
}
