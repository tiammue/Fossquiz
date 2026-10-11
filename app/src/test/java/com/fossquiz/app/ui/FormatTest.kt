package com.fossquiz.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {
    @Test
    fun normalizeAnswerIgnoresCaseSpacesAndTrailingPunctuation() {
        assertEquals("hello world", normalizeAnswer("  Hello   World. "))
    }

    @Test
    fun normalizeAnswerMapsSmartQuotes() {
        assertEquals("it's \"fine\"", normalizeAnswer("it’s “fine”"))
    }

    @Test
    fun formatDurationUnderAMinute() {
        assertEquals("3.4s", formatDuration(3400))
    }

    @Test
    fun formatDurationOverAMinute() {
        assertEquals("1:05", formatDuration(65_000))
    }
}
