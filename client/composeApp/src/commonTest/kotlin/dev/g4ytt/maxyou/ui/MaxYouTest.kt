package dev.g4ytt.maxyou.ui

import dev.g4ytt.maxyou.data.*
import dev.g4ytt.maxyou.model.*
import dev.g4ytt.maxyou.ui.screens.AccountSlots
import kotlin.test.*

class MaxYouTest {
    @Test
    fun accountPickerOffersOnlyOneFreeSlotAndKeepsSavedAccounts() {
        val first = AccountSlots(0, listOf("Оля", null, null)) {}
        assertEquals(1, first.nextAvailable)
        assertEquals(listOf(0, 1), first.visible)
        val second = AccountSlots(1, listOf("Оля", "Иван", null)) {}
        assertEquals(listOf(0), second.otherAccounts)
        assertEquals(listOf(0, 1, 2), second.visible)
        assertEquals(2, second.nextAvailable)
        val all = AccountSlots(2, listOf("Оля", "Иван", "Яна")) {}
        assertNull(all.nextAvailable)
        assertEquals(listOf(0, 1, 2), all.visible)
    }

    @Test
    fun loginCanReturnToTheFirstAccountAndFillAVacantSlot() {
        val login = AccountSlots(1, listOf("Анна", null, null)) {}
        assertEquals(0, login.otherAccounts.single())
        val afterLogout = AccountSlots(2, listOf(null, "Коля", "Саша")) {}
        assertEquals(0, afterLogout.nextAvailable)
        assertEquals(listOf(1, 2, 0), afterLogout.visible)
    }

    @Test
    fun reviewUsesTheActualHostAndFlagsMisleadingUrls() {
        assertEquals("example.org", reviewLink("https://example.org/a?b=c").host)
        assertNull(reviewLink("https://example.org").warning)
        val misleading = reviewLink("https://max.ru@example.org/path")
        assertEquals("example.org", misleading.host)
        assertNotNull(misleading.warning)
        assertNotNull(reviewLink("https://bit.ly/123").warning)
        assertNotNull(reviewLink("http://example.org").warning)
        assertNotNull(reviewLink("https://127.0.0.1").warning)
        assertNotNull(reviewLink("https://xn--e1afmkfd.xn--p1ai").warning)
    }

    @Test
    fun rejectsNonWebTargetsAndAddressObfuscation() {
        for (url in listOf("javascript:alert(1)", "file:///example", "intent://example", "https:///bad", "https://good.org\\@bad.org", "https://abc\u202e.org")) {
            assertTrue(reviewLink(url).blocked, url)
        }
        assertFalse(reviewLink("tel:+70000000000").blocked)
        assertFalse(reviewLink("mailto:person@example.org").blocked)
    }

    @Test
    fun onlyFinishedCallsEnterTheListAndLogoutClearsIt() {
        val store = InMemoryStorage()
        val prefs = Prefs(store)
        val call = CallState("id", 42, 52, CallKind.VIDEO, CallDirection.INCOMING, CallStatus.RINGING)
        prefs.history.observe(call, 1000)
        assertTrue(prefs.history.entries.value.isEmpty())
        prefs.history.observe(call.copy(status = CallStatus.ENDED), 2000)
        prefs.history.observe(call.copy(status = CallStatus.ENDED), 2001)
        assertEquals(RecentCall(42L, 2000L, true, true, false), Prefs(store).history.entries.value.single())
        prefs.clear()
        assertTrue(Prefs(store).history.entries.value.isEmpty())
    }

    @Test
    fun corruptOrFutureOptionsAreIgnoredAndCallLogIsBounded() {
        val store = InMemoryStorage()
        store.putString("maxyou_options", "HIDE_TYPING,future")
        store.putString("maxyou_recent_calls", "invalid")
        val prefs = Prefs(store)
        assertEquals(setOf(MaxOption.HIDE_TYPING), prefs.maxOptions)
        assertTrue(prefs.history.entries.value.isEmpty())
        repeat(103) {
            prefs.history.observe(CallState("$it", 42, 52, CallKind.AUDIO, CallDirection.OUTGOING, CallStatus.ENDED, connectedAtMs = 1L), it.toLong())
        }
        val log = Prefs(store).history.entries.value
        assertEquals(100, log.size)
        assertEquals(102L, log.first().time)
        assertTrue(log.first().answered)
    }
}
