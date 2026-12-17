package dev.g4ytt.maxyou

import android.app.Application
import android.content.Context
import dev.g4ytt.maxyou.data.Prefs
import dev.g4ytt.maxyou.net.CallSession
import dev.g4ytt.maxyou.net.MaxClient
import dev.g4ytt.maxyou.ui.clearMediaTempFiles
import kotlinx.coroutines.cancel
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

/**
 * App-scoped singletons shared by the UI (MainActivity/AppViewModel) and the
 * background [ConnectionService]. The single [client] is what lets the connection
 * survive when the Activity is gone — the service keeps the process alive and the
 * client's coroutines (reader + ping) keep running.
 *
 * The volatile flags are written by the Activity and read by the service to decide
 * whether a given incoming message should raise a notification.
 */
object Session {
    lateinit var client: MaxClient
        private set
    lateinit var prefs: Prefs
        private set

    /**
     * The call orchestrator, app-scoped for the same reason as [client]: an inbound
     * call must ring (via [ConnectionService]) even when no Activity is alive.
     */
    lateinit var callSession: CallSession
        private set

    /** Application context, for work needing one outside an Activity (e.g. downloads). */
    lateinit var appContext: Context
        private set

    @Volatile var appInForeground: Boolean = false

    @Volatile var openChatId: Long? = null

    @Volatile var contacts: Map<Long, String> = emptyMap()

    /** chatId -> (title, isDialog), so notifications can show the chat + sender. */
    @Volatile var chatInfo: Map<Long, ChatBrief> = emptyMap()

    private var observers = MainScope()
    var slot: Int = 0
        private set
    private val slots get() = appContext.getSharedPreferences("maxyou_slots", Context.MODE_PRIVATE)

    fun labels(): List<String?> =
        List(3) { index ->
            val saved = Prefs(AndroidStorage(appContext, index))
            if (saved.token.isNullOrBlank()) null
            else saved.accountLabel?.takeIf { it.isNotBlank() } ?: "Аккаунт ${index + 1}"
        }

    fun select(next: Int) {
        require(next in 0..2)
        observers.cancel()
        callSession.dispose()
        client.dispose()
        contacts = emptyMap()
        chatInfo = emptyMap()
        openChatId = null
        slot = next
        slots.edit().putInt("active", next).apply()
        observers = MainScope()
        openSlot()
    }

    fun init(context: Context) {
        if (::client.isInitialized) return
        appContext = context.applicationContext
        slot = slots.getInt("active", 0).coerceIn(0, 2)
        openSlot()
    }

    private fun openSlot() {
        prefs = Prefs(AndroidStorage(appContext, slot))
        client = MaxClient()
        callSession = CallSession(client, System::currentTimeMillis)
        val scope = observers
        scope.launch {
            callSession.state.collect { call ->
                if (prefs.token != null) prefs.history.observe(call, System.currentTimeMillis())
            }
        }
        val copies = prefs.deletedMessages
        scope.launch {
            client.incoming.collect { message ->
                if (copies.activeViewModels == 0 && prefs.keepDeleted && prefs.userId != message.senderId) {
                    copies.received(message)
                }
            }
        }
        scope.launch {
            client.deletions.collect { event ->
                val owner = prefs.userId ?: return@collect
                if (copies.activeViewModels == 0) {
                    copies.deleted(owner, event.chatId, event.messageIds.toSet(), prefs.keepDeleted)
                }
            }
        }
    }
}

data class ChatBrief(
    val title: String,
    val isDialog: Boolean,
    val muted: Boolean = false,
)

class MaxYouApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Session.init(this)
        // Copies of shared-in content and camera captures live in the cache dir.
        // Nothing can be staged for sending this early, so anything still there is
        // left over from a previous run.
        clearMediaTempFiles(this)
    }
}
