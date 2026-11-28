package com.example.agent.feature.tools.impl

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BingWebSearchParserTest {
    private val sample =
        """
        <html><body><ol id="b_results">
          <li class="b_algo">
            <div class="b_algoheader"><a href="https://example.com/a?x=1&amp;y=2" target="_blank">
              <strong>Example</strong> &amp; Title</a></div>
            <p class="b_lineclamp">First &lt;b&gt; snippet&nbsp;text</p>
          </li>
          <li class="b_algo b_algoBorder">
            <div class="b_algoheader"><a href="https://example.org/b">Second</a></div>
            <p>Second <em>snippet</em> with <br> break</p>
          </li>
          <li class="b_algo">
            <div class="b_algoheader"><a href="https://www.bing.com/ck/a?!&amp;&amp;p=abc">Click</a></div>
            <p>Skip me</p>
          </li>
          <li class="b_algo">
            <div class="b_algoheader"><a href="https://example.net/c">   </a></div>
            <p>Empty title</p>
          </li>
          <li class="b_algo">
            <h2><a href="https://fallback.example/d">Fallback <b>title</b></a></h2>
            <p>Fallback snippet</p>
          </li>
        </ol></body></html>
        """.trimIndent()

    @Test
    fun `parses result blocks and skips empty or click-tracked links`() {
        val results = BingHtmlParser.parse(sample, maxResults = 8)

        assertEquals(3, results.size)
        assertEquals("Example & Title", results[0].title)
        assertEquals("https://example.com/a?x=1&y=2", results[0].url)
        assertEquals("First <b> snippet text", results[0].snippet)
        assertEquals("Second", results[1].title)
        assertEquals("Second snippet with break", results[1].snippet)
        assertEquals("Fallback title", results[2].title)
        assertEquals("https://fallback.example/d", results[2].url)
    }

    @Test
    fun `respects max results`() {
        val results = BingHtmlParser.parse(sample, maxResults = 1)

        assertEquals(1, results.size)
        assertEquals("Example & Title", results.single().title)
    }

    @Test
    fun `returns empty for documents without result blocks`() {
        assertTrue(BingHtmlParser.parse("<html><body>No results</body></html>", 5).isEmpty())
        assertTrue(BingHtmlParser.parse("", 5).isEmpty())
        assertTrue(BingHtmlParser.parse(sample, 0).isEmpty())
    }

    @Test
    fun `decodes numeric entities in snippets`() {
        val html =
            """
            <li class="b_algo">
              <div class="b_algoheader"><a href="https://example.com/num">Num</a></div>
              <p>Emoji &#128512; and hex &#x41;</p>
            </li>
            """.trimIndent()

        val results = BingHtmlParser.parse(html, 5)

        assertEquals("Emoji \uD83D\uDE00 and hex A", results.single().snippet)
    }
}
