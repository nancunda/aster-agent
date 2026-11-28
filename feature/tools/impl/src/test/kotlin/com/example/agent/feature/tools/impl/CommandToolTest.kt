package com.example.agent.feature.tools.impl

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CommandToolTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `runs allowed command in the workspace`() =
        runTest {
            val runner =
                FakeCommandRunner(
                    CommandResult(exitCode = 0, stdout = "hello\n", stderr = "warn\n"),
                )
            val registry = testRegistry(temporaryFolder.root, commandRunner = runner)

            val result =
                registry.execute(
                    toolCall(
                        "run_command",
                        """{"program":"echo","args":["hello"]}""",
                    ),
                )

            assertFalse(result.content, result.isError)
            assertTrue(result.content.contains("Command: echo hello"))
            assertTrue(result.content.contains("Exit code: 0"))
            assertTrue(result.content.contains("Stdout:\nhello\n"))
            assertTrue(result.content.contains("Stderr:\nwarn\n"))
            assertEquals("echo", runner.lastProgram)
            assertEquals(listOf("hello"), runner.lastArgs)
            assertEquals(temporaryFolder.root.canonicalFile, runner.lastWorkingDirectory)
        }

    @Test
    fun `rejects programs outside the allow list`() =
        runTest {
            val runner = FakeCommandRunner()
            val registry = testRegistry(temporaryFolder.root, commandRunner = runner)

            val result = registry.execute(toolCall("run_command", """{"program":"sh"}"""))

            assertTrue(result.isError)
            assertTrue(result.content.contains("program must be one of"))
            assertEquals(0, runner.calls)
        }

    @Test
    fun `rejects unsafe and oversized arguments`() =
        runTest {
            val runner = FakeCommandRunner()
            val registry = testRegistry(temporaryFolder.root, commandRunner = runner)

            val badArguments =
                listOf(
                    """["../secret"]""",
                    """["/etc/passwd"]""",
                    """["~/secret"]""",
                    """["bad\u0000arg"]""",
                    """["${"a".repeat(201)}"]""",
                )
            badArguments.forEach { arguments ->
                val result =
                    registry.execute(
                        toolCall("run_command", """{"program":"cat","args":$arguments}"""),
                    )
                assertTrue("$arguments should be rejected: ${result.content}", result.isError)
            }

            val tooMany = (1..21).joinToString(",") { "\"a$it\"" }
            val result =
                registry.execute(
                    toolCall("run_command", """{"program":"echo","args":[$tooMany]}"""),
                )
            assertTrue(result.isError)
            assertTrue(result.content.contains("at most 20"))
            assertEquals(0, runner.calls)
        }

    @Test
    fun `reports timeout as an error`() =
        runTest {
            val runner =
                FakeCommandRunner(
                    CommandResult(exitCode = -1, stdout = "", stderr = "", timedOut = true),
                )
            val registry = testRegistry(temporaryFolder.root, commandRunner = runner)

            val result = registry.execute(toolCall("run_command", """{"program":"ls"}"""))

            assertTrue(result.isError)
            assertTrue(result.content.contains("Timed out after 10 seconds"))
            assertTrue(result.content.contains("Exit code: -1"))
        }

    @Test
    fun `reports non zero exit code as an error`() =
        runTest {
            val runner =
                FakeCommandRunner(
                    CommandResult(exitCode = 2, stdout = "", stderr = "no such file\n"),
                )
            val registry = testRegistry(temporaryFolder.root, commandRunner = runner)

            val result = registry.execute(toolCall("run_command", """{"program":"cat","args":["x"]}"""))

            assertTrue(result.isError)
            assertTrue(result.content.contains("Exit code: 2"))
            assertTrue(result.content.contains("no such file"))
        }

    @Test
    fun `notes truncated output on success`() =
        runTest {
            val runner =
                FakeCommandRunner(
                    CommandResult(exitCode = 0, stdout = "partial", stderr = "", truncated = true),
                )
            val registry = testRegistry(temporaryFolder.root, commandRunner = runner)

            val result = registry.execute(toolCall("run_command", """{"program":"ls"}"""))

            assertFalse(result.isError)
            assertTrue(result.content.contains("output truncated at 16 KB"))
        }

    @Test
    fun `rejects date clock changes`() =
        runTest {
            val result =
                registry().execute(
                    toolCall("run_command", """{"program":"date","args":["-s","2020-01-01"]}"""),
                )

            assertTrue(result.isError)
            assertTrue(result.content.contains("system clock"))
        }

    private fun registry(): DefaultToolRegistry = testRegistry(temporaryFolder.root)
}
