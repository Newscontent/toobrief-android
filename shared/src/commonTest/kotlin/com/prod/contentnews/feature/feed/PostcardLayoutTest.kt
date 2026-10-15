package com.prod.contentnews.feature.feed

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PostcardLayoutTest {
    @Test fun ordinaryPhoneKeepsCoverAndCompleteStoryWithinCard() {
        val hero = postcardHeroHeight(640f, 393f, 370f)
        assertEquals(270f, hero)
        assertEquals(640f, hero + 370f)
    }

    @Test fun shorterStoryGetsAFullerCoverInsteadOfAnEmptyFooterGap() {
        val hero = postcardHeroHeight(640f, 393f, 270f)
        assertEquals(370f, hero)
        assertEquals(640f, hero + 270f)
    }

    @Test fun longerBriefTakesSpaceFromPhotoBeforeRequiringScroll() {
        val hero = postcardHeroHeight(640f, 393f, 500f)
        assertEquals(140f, hero)
        assertEquals(640f, hero + 500f)
    }

    @Test fun LargeFontsPreserveAPhotoAndKeepOverflowOnTheSameCard() {
        val hero = postcardHeroHeight(500f, 320f, 600f)
        assertEquals(104f, hero)
        assertTrue(hero + 600f > 500f) // Native card scrolling; no text clipping.
    }
}
