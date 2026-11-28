package com.example.agent.feature.tools.impl

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

/**
 * File tools restricted to one workspace directory.
 *
 * Every path is canonicalized and checked against the canonical workspace root. Absolute paths,
 * `..` segments, `~` and paths whose canonical form escapes the root are rejected. Displayed paths
 * are always relative so the workspace location is never revealed.
 */
internal class WorkspaceFileTools(
    workspaceRoot: File,
) {
    val directory: File = runCatching { workspaceRoot.canonicalFile }.getOrElse { workspaceRoot.absoluteFile }

    init {
        if (!directory.exists()) directory.mkdirs()
    }

    fun list(
        path: String,
        recursive: Boolean,
    ): String {
        val root = resolve(path, allowRoot = true)
        if (!root.exists()) throw ToolArgumentException("Path not found: ${display(root)}")
        if (!root.isDirectory) throw ToolArgumentException("Not a directory: ${display(root)}")

        val entries = mutableListOf<String>()
        var skipped = 0
        var truncated = false
        val queue = ArrayDeque<Pair<File, Int>>()
        queue.add(root to 0)
        while (queue.isNotEmpty() && !truncated) {
            val (current, depth) = queue.removeFirst()
            val children = current.listFiles()?.sortedBy { it.name.lowercase() }.orEmpty()
            for (child in children) {
                if (entries.size >= MAX_LIST_ENTRIES) {
                    truncated = true
                    break
                }
                val canonical =
                    runCatching { child.canonicalFile }.getOrNull()
                if (canonical == null || !isInside(canonical)) {
                    skipped++
                    continue
                }
                val label = display(canonical)
                if (canonical.isDirectory) {
                    entries += "$label/ (directory)"
                    if (recursive && depth < MAX_LIST_DEPTH) {
                        queue.add(canonical to depth + 1)
                    }
                } else {
                    entries += "$label (file, ${canonical.length()} bytes)"
                }
            }
        }

        val header = "Contents of ${display(root)}${if (recursive) " (recursive)" else ""}:"
        return buildString {
            append(header)
            append('\n')
            if (entries.isEmpty()) {
                append("(empty)")
            } else {
                append(entries.joinToString("\n"))
            }
            if (truncated) append("\n(showing first $MAX_LIST_ENTRIES entries)")
            if (skipped > 0) append("\n(skipped $skipped entries outside the workspace)")
        }
    }

    fun read(
        path: String,
        maxBytes: Int,
    ): String {
        ensureRoot()
        val file = resolve(path, allowRoot = false)
        if (!file.exists()) throw ToolArgumentException("File not found: ${display(file)}")
        if (!file.isFile) throw ToolArgumentException("Not a file: ${display(file)}")

        val size = file.length()
        val truncated = size > maxBytes
        val bytes =
            try {
                file.inputStream().use { stream -> readAtMost(stream, maxBytes) }
            } catch (_: IOException) {
                throw ToolArgumentException("Failed to read ${display(file)}")
            }
        var text = String(bytes, Charsets.UTF_8)
        if (truncated) {
            // A byte-limited read can split a multi-byte UTF-8 sequence.
            while (text.endsWith('\uFFFD')) text = text.dropLast(1)
        }
        return buildString {
            append("Read ${bytes.size} of $size bytes from ${display(file)}")
            if (truncated) append(" (truncated at max_bytes=$maxBytes)")
            append(":\n")
            append(text)
        }
    }

    fun write(
        path: String,
        content: String,
    ): String {
        ensureRoot()
        val file = resolve(path, allowRoot = false)
        val bytes = content.toByteArray(Charsets.UTF_8)
        if (bytes.size > MAX_FILE_BYTES) {
            throw ToolArgumentException("Content is too large: ${bytes.size} bytes (limit $MAX_FILE_BYTES)")
        }
        if (file.exists() && file.isDirectory) {
            throw ToolArgumentException("Path is a directory: ${display(file)}")
        }
        val parent = file.parentFile ?: throw ToolArgumentException("Invalid path: ${display(file)}")
        if (!parent.exists() && !parent.mkdirs() && !parent.isDirectory) {
            throw ToolArgumentException("Failed to create parent directories for ${display(file)}")
        }
        try {
            file.writeBytes(bytes)
        } catch (_: IOException) {
            throw ToolArgumentException("Failed to write ${display(file)}")
        }
        return "Wrote ${bytes.size} bytes to ${display(file)}"
    }

    fun edit(
        path: String,
        oldText: String,
        newText: String,
    ): String {
        ensureRoot()
        if (oldText.isEmpty()) {
            throw ToolArgumentException("Invalid arguments for edit_file: old_text must not be empty")
        }
        val file = resolve(path, allowRoot = false)
        if (!file.exists()) throw ToolArgumentException("File not found: ${display(file)}")
        if (!file.isFile) throw ToolArgumentException("Not a file: ${display(file)}")
        if (file.length() > MAX_FILE_BYTES) {
            throw ToolArgumentException("File is too large to edit: ${file.length()} bytes (limit $MAX_FILE_BYTES)")
        }
        val original =
            try {
                file.readText(Charsets.UTF_8)
            } catch (_: IOException) {
                throw ToolArgumentException("Failed to read ${display(file)}")
            }
        val occurrences = countOccurrences(original, oldText)
        if (occurrences == 0) {
            throw ToolArgumentException("old_text was not found in ${display(file)}")
        }
        if (occurrences > 1) {
            throw ToolArgumentException(
                "old_text must occur exactly once in ${display(file)}; found $occurrences occurrences",
            )
        }
        val updated = original.replaceFirst(oldText, newText)
        val bytes = updated.toByteArray(Charsets.UTF_8)
        if (bytes.size > MAX_FILE_BYTES) {
            throw ToolArgumentException("Edited file would be too large: ${bytes.size} bytes (limit $MAX_FILE_BYTES)")
        }
        try {
            file.writeBytes(bytes)
        } catch (_: IOException) {
            throw ToolArgumentException("Failed to write ${display(file)}")
        }
        return "Edited ${display(file)} (${bytes.size} bytes)"
    }

    private fun ensureRoot() {
        if (!directory.isDirectory) {
            if (!directory.mkdirs() && !directory.isDirectory) {
                throw ToolArgumentException("Workspace is not available")
            }
        }
    }

    private fun resolve(
        path: String,
        allowRoot: Boolean,
    ): File {
        if (path.isEmpty()) throw ToolArgumentException("Invalid path: path must not be empty")
        if (path.length > MAX_PATH_CHARS) {
            throw ToolArgumentException("Invalid path: path must be at most $MAX_PATH_CHARS characters")
        }
        if (path.any { it.code < 0x20 }) {
            throw ToolArgumentException("Invalid path: control characters are not allowed")
        }
        if (path.startsWith("~")) throw ToolArgumentException("Invalid path: '~' is not allowed")
        if (File(path).isAbsolute ||
            path.startsWith("/") ||
            path.startsWith("\\") ||
            DRIVE_LETTER.containsMatchIn(path)
        ) {
            throw ToolArgumentException("Invalid path: absolute paths are not allowed")
        }
        val normalized = path.replace('\\', '/')
        if (normalized.split('/').any { it == ".." }) {
            throw ToolArgumentException("Invalid path: '..' is not allowed")
        }

        val target =
            try {
                File(directory, normalized).canonicalFile
            } catch (_: IOException) {
                throw ToolArgumentException("Invalid path: could not resolve path")
            }
        if (!isInside(target) || (!allowRoot && target == directory)) {
            throw ToolArgumentException("Invalid path: path escapes the workspace")
        }
        return target
    }

    private fun isInside(file: File): Boolean {
        val rootPath = directory.path
        val path = file.path
        return if (File.separatorChar == '\\') {
            path.equals(rootPath, ignoreCase = true) ||
                path.startsWith(rootPath + File.separator, ignoreCase = true)
        } else {
            path == rootPath || path.startsWith(rootPath + File.separator)
        }
    }

    private fun display(file: File): String {
        val relative = runCatching { file.relativeTo(directory).invariantSeparatorsPath }.getOrNull()
        return relative?.takeIf(String::isNotEmpty) ?: "."
    }

    private fun countOccurrences(
        text: String,
        needle: String,
    ): Int {
        var count = 0
        var index = text.indexOf(needle)
        while (index >= 0) {
            count++
            index = text.indexOf(needle, index + needle.length)
        }
        return count
    }

    private fun readAtMost(
        stream: java.io.InputStream,
        maxBytes: Int,
    ): ByteArray {
        val output = ByteArrayOutputStream(minOf(maxBytes, READ_BUFFER_SIZE))
        val buffer = ByteArray(READ_BUFFER_SIZE)
        var total = 0
        while (total < maxBytes) {
            val read = stream.read(buffer, 0, minOf(buffer.size, maxBytes - total))
            if (read == -1) break
            output.write(buffer, 0, read)
            total += read
        }
        return output.toByteArray()
    }

    private companion object {
        const val MAX_FILE_BYTES = 128 * 1024
        const val MAX_PATH_CHARS = 512
        const val MAX_LIST_ENTRIES = 500
        const val MAX_LIST_DEPTH = 16
        const val READ_BUFFER_SIZE = 8 * 1024
        val DRIVE_LETTER = Regex("""^[A-Za-z]:""")
    }
}
