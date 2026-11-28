package com.example.agent.adapter.storage.room

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AgentDatabaseMigrationTest {
    @get:Rule
    val helper =
        MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(),
            AgentDatabase::class.java,
        )

    @Test
    fun migrate1To2PreservesMessagesAndAddsToolColumns() {
        helper.createDatabase(TEST_DATABASE, 1).apply {
            execSQL("INSERT INTO conversations (id) VALUES ('default')")
            execSQL(
                "INSERT INTO messages (id, conversationId, role, content, sequence) " +
                    "VALUES ('m1', 'default', 'USER', 'hello', 0)",
            )
            close()
        }

        val migrated =
            helper.runMigrationsAndValidate(
                TEST_DATABASE,
                2,
                true,
                AgentDatabase.MIGRATION_1_2,
            )

        migrated
            .query("SELECT content, toolCallId, toolCallsJson FROM messages WHERE id = 'm1'")
            .use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("hello", cursor.getString(0))
                assertTrue(cursor.isNull(1))
                assertTrue(cursor.isNull(2))
            }
    }

    @Test
    fun migrate1To3PreservesDataAndAddsConversationMetadata() {
        helper.createDatabase(TEST_DATABASE, 1).apply {
            execSQL("INSERT INTO conversations (id) VALUES ('legacy')")
            execSQL(
                "INSERT INTO messages (id, conversationId, role, content, sequence) " +
                    "VALUES ('m2', 'legacy', 'USER', 'hello', 0)",
            )
            close()
        }

        val migrated =
            helper.runMigrationsAndValidate(
                TEST_DATABASE,
                3,
                true,
                AgentDatabase.MIGRATION_1_2,
                AgentDatabase.MIGRATION_2_3,
            )

        migrated
            .query(
                "SELECT id, title, updatedAt, preview FROM conversations WHERE id = 'legacy'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("legacy", cursor.getString(0))
                assertTrue(cursor.isNull(1))
                assertEquals(0L, cursor.getLong(2))
                assertTrue(cursor.isNull(3))
            }
        migrated
            .query("SELECT content FROM messages WHERE id = 'm2'")
            .use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("hello", cursor.getString(0))
            }
    }

    private companion object {
        private const val TEST_DATABASE = "migration-test.db"
    }
}
