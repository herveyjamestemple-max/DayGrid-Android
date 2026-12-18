package com.daygrid.app.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp

/**
 * Dependency-free "markdown lite" renderer for assistant replies.
 * Supports headings, bullet lists, bold, italic, inline code and fenced code
 * blocks. Pure JVM code (AnnotatedString) so it is unit-testable without a
 * device.
 */
object MarkdownLite {

    fun render(markdown: String): AnnotatedString = buildAnnotatedString {
        var inCodeBlock = false
        markdown.replace("\r\n", "\n").split('\n').forEachIndexed { index, rawLine ->
            if (index > 0) append('\n')
            val line = rawLine.trimEnd()
            when {
                line.trimStart().startsWith("```") -> inCodeBlock = !inCodeBlock
                inCodeBlock -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) {
                    append(line)
                }
                else -> appendLineFormatted(line)
            }
        }
    }

    private fun AnnotatedString.Builder.appendLineFormatted(line: String) {
        val trimmed = line.trimStart()
        when {
            trimmed.startsWith("### ") -> heading(trimmed, 4, 14f)
            trimmed.startsWith("## ") -> heading(trimmed, 3, 15f)
            trimmed.startsWith("# ") -> heading(trimmed, 2, 16f)
            trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ") -> {
                append("• ")
                appendSpans(trimmed.substring(2))
            }
            else -> appendSpans(line)
        }
    }

    private fun AnnotatedString.Builder.heading(line: String, contentStart: Int, sizeSp: Float) {
        if (contentStart >= line.length) {
            append(line)
            return
        }
        withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = sizeSp.sp)) {
            appendSpans(line.substring(contentStart))
        }
    }

    /** Parses **bold**, *italic* and `code` spans; everything else is literal. */
    private fun AnnotatedString.Builder.appendSpans(text: String) {
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                text.startsWith("**", i) -> {
                    val end = text.indexOf("**", i + 2)
                    if (end > i + 2) {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                            append(text.substring(i + 2, end))
                        }
                        i = end + 2
                    } else {
                        append(c); i++
                    }
                }
                c == '`' -> {
                    val end = text.indexOf('`', i + 1)
                    if (end > i + 1) {
                        withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) {
                            append(text.substring(i + 1, end))
                        }
                        i = end + 1
                    } else {
                        append(c); i++
                    }
                }
                c == '*' && i + 1 < text.length && text[i + 1] != ' ' -> {
                    val end = text.indexOf('*', i + 1)
                    if (end > i + 1) {
                        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                            append(text.substring(i + 1, end))
                        }
                        i = end + 1
                    } else {
                        append(c); i++
                    }
                }
                else -> {
                    append(c); i++
                }
            }
        }
    }
}
