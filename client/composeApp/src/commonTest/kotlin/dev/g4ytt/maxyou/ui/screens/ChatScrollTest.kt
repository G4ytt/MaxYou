package dev.g4ytt.maxyou.ui.screens

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChatScrollTest {
    @Test
    fun aNewMessageUnderAStaleAnchorIsNoPrependOfOlderHistory() {
        // Paging back at the start of the history brings nothing and leaves the anchor on the first message:
        // a poll (or any message) sent next must be followed, not taken for an older page and scrolled to the top.
        assertFalse(olderPrepended(firstKey = "m1", anchorKey = "m1"))
        assertFalse(olderPrepended(firstKey = "m1", anchorKey = null))
        assertTrue(olderPrepended(firstKey = "m0", anchorKey = "m1"), "an older page came in before the anchor")
    }

    @Test
    fun onlyFollowIncomingAtTheRealEndAndOutsideAGesture() {
        assertTrue(followAppended(mine = true, oldBottom = null, viewportEnd = 600, scrolling = false))
        assertFalse(followAppended(mine = false, oldBottom = null, viewportEnd = 600, scrolling = false))
        assertTrue(followAppended(mine = false, oldBottom = 600, viewportEnd = 600, scrolling = false))
        assertTrue(followAppended(mine = false, oldBottom = 350, viewportEnd = 600, scrolling = false))
        assertFalse(followAppended(mine = false, oldBottom = 612, viewportEnd = 600, scrolling = false))
        assertFalse(followAppended(mine = false, oldBottom = 1300, viewportEnd = 600, scrolling = false))
        assertFalse(followAppended(mine = false, oldBottom = 600, viewportEnd = 600, scrolling = true))
    }
}
