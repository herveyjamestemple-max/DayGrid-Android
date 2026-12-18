package com.daygrid.app.ui.components

import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-JVM tests for the assistant's dependency-free markdown renderer. */
class MarkdownLiteTest {

    @Test
    fun plainText_isPreserved() {
        val out = MarkdownLite.render("Just a sentence.")
        assertEquals("Just a sentence.", out.text)
    }

    @Test
    fun bold_isStyledWithoutMarkers() {
        val out = MarkdownLite.render("Do **this** now")
        assertEquals("Do this now", out.text)
        val bold = out.spanStyles.firstOrNull { it.item.fontWeight == FontWeight.Bold }
        assertTrue(bold != null)
        assertEquals("this", out.text.substring(bold!!.start, bold.end))
    }

    @Test
    fun italic_isStyledWithoutMarkers() {
        val out = MarkdownLite.render("say *softly* please")
        assertEquals("say softly please", out.text)
        assertTrue(out.spanStyles.any { it.item.fontStyle == FontStyle.Italic })
    }

    @Test
    fun inlineCode_isMonospace() {
        val out = MarkdownLite.render("run `gradlew test` first")
        assertEquals("run gradlew test first", out.text)
        assertTrue(out.spanStyles.any { it.item.fontFamily == FontFamily.Monospace })
    }

    @Test
    fun bullets_becomeDotPrefix() {
        val out = MarkdownLite.render("- one\n- two")
        assertEquals("• one\n• two", out.text)
    }

    @Test
    fun heading_isBoldAndStripsHash() {
        val out = MarkdownLite.render("## Plan")
        assertEquals("Plan", out.text)
        assertTrue(out.spanStyles.any { it.item.fontWeight == FontWeight.Bold })
    }

    @Test
    fun fencedCode_isKeptAsMonospaceLinesWithoutFences() {
        val out = MarkdownLite.render("before\n```\nval x = 1\n```\nafter")
        assertEquals("before\n\nval x = 1\n\nafter", out.text)
        assertTrue(out.spanStyles.any { it.item.fontFamily == FontFamily.Monospace })
    }

    @Test
    fun unmatchedMarkers_areLiteral() {
        val out = MarkdownLite.render("2 * 3 = 6 and **unclosed")
        assertEquals("2 * 3 = 6 and **unclosed", out.text)
    }
}
