package com.prod.contentnews.util

import kotlin.test.Test
import kotlin.test.assertEquals

class FormattingTest {

    @Test
    fun decodeHtmlEntitiesConvertsNumericQuotesAndApostrophes() {
        val raw =
            "It&#8217;s a &#8220;Task&#8221; and &#8220;Mare of Easttown&#8221; crossover."
        assertEquals(
            "It's a \"Task\" and \"Mare of Easttown\" crossover.",
            raw.sanitizeNewsText(),
        )
    }

    @Test
    fun sanitizeNewsTextStripsTagsAndCollapsesWhitespace() {
        assertEquals(
            "Hello world",
            "<p>Hello&nbsp;world</p>".sanitizeNewsText(),
        )
    }
}
