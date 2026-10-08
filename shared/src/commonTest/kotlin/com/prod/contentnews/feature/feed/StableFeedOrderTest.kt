package com.prod.contentnews.feature.feed

import kotlin.test.Test
import kotlin.test.assertEquals

class StableFeedOrderTest {
    @Test fun backgroundInsertionDoesNotMoveCurrentCard() {
        val order = StableFeedOrder()
        assertEquals(listOf("a", "b"), order.reconcile("en|Technology", listOf("a", "b")))
        assertEquals(listOf("a", "b", "new"), order.reconcile("en|Technology", listOf("new", "b", "a")))
    }
    @Test fun readUpdatesKeepSwipeBackAndForwardOrder() {
        val order = StableFeedOrder()
        order.reconcile("en|Home", listOf("a", "b", "c"))
        assertEquals(listOf("a", "b", "c"), order.reconcile("en|Home", listOf("c", "b", "a")))
    }
    @Test fun explicitResetAndLanguageSwitchStartFreshOrder() {
        val order = StableFeedOrder()
        order.reconcile("en|Home", listOf("a", "b"))
        order.reset()
        assertEquals(listOf("b", "a"), order.reconcile("en|Home", listOf("b", "a")))
        assertEquals(listOf("hi"), order.reconcile("hi|Home", listOf("hi")))
    }
    @Test fun removedStoriesAndDuplicatesDoNotLeaveHoles() {
        val order = StableFeedOrder()
        order.reconcile("en|Home", listOf("a", "b"))
        assertEquals(listOf("b", "c"), order.reconcile("en|Home", listOf("c", "b", "c")))
    }
    @Test fun freshVisitExcludesReadCardsAndLiveDwellPreservesCurrentCard() {
        val order = StableFeedOrder()
        assertEquals(listOf("new", "unseen"), order.reconcile("visit-1", listOf("old", "new", "unseen"), setOf("old")))
        assertEquals(listOf("new", "unseen", "latest"), order.reconcile("visit-1", listOf("latest", "new", "unseen", "old"), setOf("old", "new")))
        assertEquals(listOf("latest", "unseen"), order.reconcile("visit-2", listOf("latest", "new", "unseen", "old"), setOf("old", "new")))
    }
    @Test fun allReadIsAnHonestEmptyQueue() {
        assertEquals(emptyList(), StableFeedOrder().reconcile("visit", listOf("old"), setOf("old")))
    }
}
