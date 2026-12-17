package dev.g4ytt.maxyou.data

import dev.g4ytt.maxyou.model.CallDirection
import dev.g4ytt.maxyou.model.CallKind
import dev.g4ytt.maxyou.model.CallState
import dev.g4ytt.maxyou.model.CallStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Device preferences. Stable names allow adding options without shifting an existing flag. */
enum class MaxOption {
    SILENT_READ, HIDE_TYPING, HIDE_PREVIEW, PRIVATE_NOTIFICATIONS, SCREEN_GUARD,
    CHECK_LINKS, COMPACT, HIDE_ONLINE_DOTS, SEND_SOUND, BLACK_THEME,
}

@Serializable
data class RecentCall(
    val peerId: Long,
    val time: Long,
    val incoming: Boolean,
    val video: Boolean,
    val answered: Boolean,
)

/** Only local call metadata. Never retain signaling data, URLs or media. */
internal class CallHistory(private val storage: AppStorage) {
    private val key = "maxyou_recent_calls"
    val entries = MutableStateFlow(
        runCatching { Json.decodeFromString<List<RecentCall>>(storage.getString(key) ?: "[]").take(100) }
            .getOrDefault(emptyList()),
    )
    private var recorded: String? = null

    fun observe(call: CallState?, time: Long) {
        if (call == null || call.status != CallStatus.ENDED) {
            recorded = null
            return
        }
        if (recorded == call.conversationId || call.peerId == 0L) return
        recorded = call.conversationId
        val row = RecentCall(
            call.peerId, time, call.direction == CallDirection.INCOMING,
            call.kind == CallKind.VIDEO, call.connectedAtMs != null,
        )
        entries.value = listOf(row) + entries.value.take(99)
        storage.putString(key, Json.encodeToString(entries.value))
    }

    fun clear() {
        entries.value = emptyList()
        storage.putString(key, null)
    }
}
