package com.example.agent.feature.tools.impl

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileToolsTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private lateinit var registry: DefaultToolRegistry

    @Before
    fun setUp() {
        registry = testRegistry(temporaryFolder.root)
    }

    @Test
    fun `writes reads lists and edits inside the workspace`() =
        runTest {
            val write =
                registry.execute(
                    toolCall("write_file", """{"path":"notes/a.txt","content":"hello world"}"""),
                )
            assertFalse(write.content, write.isError)
            assertTrue(write.content.contains("11 bytes"))
            assertTrue(write.content.contains("notes/a.txt"))
            assertFalse(write.content.contains(temporaryFolder.root.absolutePath))

            val read = registry.execute(toolCall("read_file", """{"path":"notes/a.txt"}"""))
            assertFalse(read.isError)
            assertTrue(read.content.contains("Read 11 of 11 bytes"))
            assertTrue(read.content.contains("hello world"))

            val list = registry.execute(toolCall("list_files", """{"path":".","recursive":true}"""))
            assertFalse(list.isError)
            assertTrue(list.content.contains("notes/ (directory)"))
            assertTrue(list.content.contains("notes/a.txt (file, 11 bytes)"))

            val edit =
                registry.execute(
                    toolCall(
                        "edit_file",
                        """{"path":"notes/a.txt","old_text":"world","new_text":"agent"}""",
                    ),
                )
            assertFalse(edit.content, edit.isError)
            assertTrue(edit.content.contains("notes/a.txt"))

            val updated = registry.execute(toolCall("read_file", """{"path":"notes/a.txt"}"""))
            assertTrue(updated.content.contains("hello agent"))
        }

    @Test
    fun `truncates read at max bytes`() =
        runTest {
            registry.execute(toolCall("write_file", """{"path":"a.txt","content":"abcdefghij"}"""))

            val read = registry.execute(toolCall("read_file", """{"path":"a.txt","max_bytes":4}"""))

            assertFalse(read.isError)
            assertTrue(read.content.contains("Read 4 of 10 bytes"))
            assertTrue(read.content.contains("truncated at max_bytes=4"))
            assertTrue(read.content.endsWith("abcd"))
        }

    @Test
    fun `edit fails when old text is not unique`() =
        runTest {
            registry.execute(toolCall("write_file", """{"path":"a.txt","content":"one two one"}"""))

            val result =
                registry.execute(
                    toolCall(
                        "edit_file",
                        """{"path":"a.txt","old_text":"one","new_text":"1"}""",
                    ),
                )

            assertTrue(result.isError)
            assertTrue(result.content.contains("exactly once"))
            assertTrue(result.content.contains("found 2"))
        }

    @Test
    fun `edit fails when old text is missing`() =
        runTest {
            registry.execute(toolCall("write_file", """{"path":"a.txt","content":"hello"}"""))

            val result =
                registry.execute(
                    toolCall(
                        "edit_file",
                        """{"path":"a.txt","old_text":"missing","new_text":"x"}""",
                    ),
                )

            assertTrue(result.isError)
            assertTrue(result.content.contains("not found"))
        }

    @Test
    fun `rejects parent traversal and absolute paths`() =
        runTest {
            val outside = File(temporaryFolder.root.parentFile, "escape.txt")
            if (outside.exists()) outside.delete()

            val traversal =
                registry.execute(
                    toolCall("write_file", """{"path":"../escape.txt","content":"nope"}"""),
                )
            assertTrue(traversal.isError)
            assertTrue(traversal.content.contains(".."))
            assertFalse(outside.exists())

            val backslash =
                registry.execute(
                    toolCall("write_file", """{"path":"..\\escape.txt","content":"nope"}"""),
                )
            assertTrue(backslash.isError)
            assertFalse(outside.exists())

            val absolute =
                registry.execute(
                    toolCall("write_file", """{"path":"/tmp/escape.txt","content":"nope"}"""),
                )
            assertTrue(absolute.isError)
            assertTrue(absolute.content.contains("absolute"))

            val read = registry.execute(toolCall("read_file", """{"path":"../escape.txt"}"""))
            assertTrue(read.isError)
        }

    @Test
    fun `rejects oversized write content`() =
        runTest {
            // 50k multi-byte chars exceed the 128 KB UTF-8 byte limit while staying under the
            // 131072-character schema limit, so the byte-level guard is exercised.
            val content = "\u4f60".repeat(50_000)

            val result =
                registry.execute(
                    toolCall("write_file", """{"path":"big.txt","content":"$content"}"""),
                )

            assertTrue(result.isError)
            assertTrue(result.content.contains("too large"))
        }

    @Test
    fun `list rejects a missing directory`() =
        runTest {
            val result = registry.execute(toolCall("list_files", """{"path":"missing"}"""))

            assertTrue(result.isError)
            assertTrue(result.content.contains("Path not found"))
        }

    @Test
    fun `created workspace files use relative displays`() =
        runTest {
            registry.execute(toolCall("write_file", """{"path":"a.txt","content":"x"}"""))

            val list = registry.execute(toolCall("list_files", """{"path":"."}"""))

            assertEquals(
                "Contents of .:\na.txt (file, 1 bytes)",
                list.content,
            )
        }
}
