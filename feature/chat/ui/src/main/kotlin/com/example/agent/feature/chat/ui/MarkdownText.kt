@file:Suppress("ktlint:standard:function-naming")

package com.example.agent.feature.chat.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

/**
 * Lightweight Markdown renderer for assistant replies.
 *
 * Models commonly return bold text, inline code, fenced code blocks, headings and bullet lists.
 * A full Markdown engine would add a large dependency, so this renderer handles those constructs
 * and leaves everything else as literal text. User messages stay plain text.
 */
@Composable
internal fun MarkdownText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val annotated =
        remember(text, colors.surfaceContainerHighest, colors.onSurface) {
            markdownAnnotatedString(
                source = text,
                codeBackground = colors.surfaceContainerHighest,
                codeColor = colors.onSurface,
            )
        }
    Text(text = annotated, style = style, modifier = modifier)
}

internal fun markdownAnnotatedString(
    source: String,
    codeBackground: Color,
    codeColor: Color,
): AnnotatedString {
    val builder = AnnotatedString.Builder()
    var inCodeBlock = false
    var wroteLine = false
    for (line in source.replace("\r\n", "\n").replace('\r', '\n').split('\n')) {
        if (line.trimStart().startsWith("```")) {
            inCodeBlock = !inCodeBlock
            continue
        }
        if (wroteLine) builder.append('\n')
        if (inCodeBlock) {
            val start = builder.length
            builder.append(line)
            builder.addStyle(
                SpanStyle(
                    fontFamily = FontFamily.Monospace,
                    background = codeBackground,
                    color = codeColor,
                ),
                start,
                builder.length,
            )
        } else {
            appendMarkdownLine(builder, line, codeBackground, codeColor)
        }
        wroteLine = true
    }
    return builder.toAnnotatedString()
}

private fun appendMarkdownLine(
    builder: AnnotatedString.Builder,
    line: String,
    codeBackground: Color,
    codeColor: Color,
) {
    val heading = HEADING.find(line)
    if (heading != null) {
        val start = builder.length
        appendInline(builder, line.substring(heading.range.last + 1), codeBackground, codeColor)
        builder.addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, builder.length)
        return
    }

    val bullet = BULLET.find(line)
    if (bullet != null) {
        builder.append("• ")
        appendInline(builder, line.substring(bullet.range.last + 1), codeBackground, codeColor)
        return
    }

    val numbered = NUMBERED.find(line)
    if (numbered != null) {
        builder.append(line.substring(0, numbered.range.last + 1))
        appendInline(builder, line.substring(numbered.range.last + 1), codeBackground, codeColor)
        return
    }

    appendInline(builder, line, codeBackground, codeColor)
}

private fun appendInline(
    builder: AnnotatedString.Builder,
    text: String,
    codeBackground: Color,
    codeColor: Color,
) {
    var index = 0
    while (index < text.length) {
        val char = text[index]

        if (char == '`') {
            val end = text.indexOf('`', index + 1)
            if (end > index + 1) {
                val start = builder.length
                builder.append(text.substring(index + 1, end))
                builder.addStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        background = codeBackground,
                        color = codeColor,
                    ),
                    start,
                    builder.length,
                )
                index = end + 1
                continue
            }
        }

        if (char == '*') {
            if (index + 1 < text.length && text[index + 1] == '*') {
                val end = text.indexOf("**", index + 2)
                if (end > index + 2) {
                    val start = builder.length
                    builder.append(text.substring(index + 2, end))
                    builder.addStyle(
                        SpanStyle(fontWeight = FontWeight.Bold),
                        start,
                        builder.length,
                    )
                    index = end + 2
                    continue
                }
            }
            if (index + 1 < text.length && !text[index + 1].isWhitespace()) {
                val end = text.indexOf('*', index + 1)
                if (end > index + 1) {
                    val content = text.substring(index + 1, end)
                    if (content.isNotBlank()) {
                        val start = builder.length
                        builder.append(content)
                        builder.addStyle(SpanStyle(fontStyle = FontStyle.Italic), start, builder.length)
                        index = end + 1
                        continue
                    }
                }
            }
        }

        builder.append(char)
        index += 1
    }
}

private val HEADING = Regex("^#{1,6}\\s+")
private val BULLET = Regex("^\\s*[-*•]\\s+")
private val NUMBERED = Regex("^\\s*\\d+[.)]\\s+")
