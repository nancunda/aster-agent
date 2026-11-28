package com.example.agent.application

import org.junit.Assert.assertEquals
import org.junit.Test

class ConversationTitleTest {
    @Test
    fun `collapses whitespace and trims`() {
        assertEquals("Plan my day", ConversationTitle.from("  Plan \n  my\tday  "))
    }

    @Test
    fun `limits titles to sixty characters`() {
        val title = ConversationTitle.from("a".repeat(100))

        assertEquals(60, title.length)
    }

    @Test
    fun `blank input stays empty`() {
        assertEquals("", ConversationTitle.from("   \n\t "))
    }
}
