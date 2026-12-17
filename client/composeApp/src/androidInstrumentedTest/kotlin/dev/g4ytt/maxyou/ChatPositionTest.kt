package dev.g4ytt.maxyou

import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import dev.g4ytt.maxyou.data.AppCache
import dev.g4ytt.maxyou.data.Prefs
import dev.g4ytt.maxyou.model.Message
import dev.g4ytt.maxyou.net.DemoMaxApi
import dev.g4ytt.maxyou.ui.App
import dev.g4ytt.maxyou.ui.AppViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Run on a clean emulator. All message pushes and account data are local to the test. */
class ChatPositionTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun accountsKeepIndependentSessionsDraftsAndThemes() {
        val context = compose.activity
        val first = AndroidStorage(context, 97)
        val second = AndroidStorage(context, 98)
        try {
            Prefs(first).apply { token = "offline-a"; theme = "light" }
            Prefs(second).apply { token = "offline-b"; theme = "dark" }
            AppCache(first).saveDrafts(mapOf(23L to "A"))
            AppCache(second).saveDrafts(mapOf(23L to "B"))
            assertEquals("dark", Prefs(AndroidStorage(context, 98)).theme)
            assertEquals("B", AppCache(AndroidStorage(context, 98)).drafts()[23L])
            Prefs(second).clear()
            AppCache(second).clearAll()
            val restored = AndroidStorage(context, 97)
            assertEquals("offline-a", Prefs(restored).token)
            assertEquals("light", Prefs(restored).theme)
            assertEquals("A", AppCache(restored).drafts()[23L])
        } finally {
            listOf(first, second).forEach {
                Prefs(it).clear()
                AppCache(it).clearAll()
            }
        }
    }

    @Test
    fun incomingMessagesKeepTheViewportUntilTheDownArrowIsPressed() {
        val api = DemoMaxApi()
        lateinit var vm: AppViewModel
        compose.runOnIdle {
            val storage = AndroidStorage(compose.activity, 99)
            AppCache(storage).clearAll()
            val prefs = Prefs(storage).apply { clear(); token = "offline" }
            vm = AppViewModel(prefs, api)
            compose.activity.setContent { App(vm) }
        }
        compose.waitUntil(10000) { vm.state.value.chats.isNotEmpty() }
        val chat = vm.state.value.chats.first { it.title.contains("Алиса") }
        compose.runOnIdle { vm.openChat(chat) }
        compose.waitForIdle()
        fun receive(n: Int) = runBlocking {
            api.incoming.emit(Message("test-$n", null, chat.id, 2, "Тестовое сообщение $n", System.currentTimeMillis() + n))
        }
        for (i in 1..18) receive(i)
        compose.waitForIdle()
        val list = compose.onAllNodes(hasScrollAction())[0]
        list.performScrollToIndex(vm.state.value.messages.size - 1)
        compose.waitForIdle()
        compose.onNodeWithText("Тестовое сообщение 18").assertIsDisplayed()
        // Leave the tail on screen but partly clipped, then move farther up the chat.
        val anchor = compose.onNodeWithText("Тестовое сообщение 13", useUnmergedTree = true)
        fun checkPosition(n: Int, scrollPx: Float) {
            list.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, -scrollPx) }
            compose.waitForIdle()
            val y = anchor.assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top
            receive(n)
            compose.waitForIdle()
            assertEquals(y, anchor.fetchSemanticsNode().boundsInRoot.top, 2f)
        }
        checkPosition(19, 35f)
        checkPosition(20, 260f)
        compose.onNodeWithText("Тестовое сообщение 20").assertIsNotDisplayed()
        compose.onNodeWithContentDescription("Новых сообщений: 2").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Тестовое сообщение 20").assertIsDisplayed()
        receive(21)
        compose.waitForIdle()
        compose.onNodeWithText("Тестовое сообщение 21").assertIsDisplayed()
    }
}
