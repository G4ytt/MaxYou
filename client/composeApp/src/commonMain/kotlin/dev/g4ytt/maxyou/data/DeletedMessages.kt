package dev.g4ytt.maxyou.data

import dev.g4ytt.maxyou.model.Message
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Only text that this installation already received can be retained. */
internal class DeletedMessages(private val storage: AppStorage) {
    // Android keeps the connection alive between activities. A live ViewModel
    // can also supply older messages currently loaded on screen.
    var activeViewModels = 0
    private val recent = linkedMapOf<Pair<Long, String>, Message>()
    private val cache = MessageCache(storage)
    private val json = Json { ignoreUnknownKeys = true }

    fun received(message: Message) {
        val id = message.id ?: return
        val key = message.chatId to id
        recent.remove(key)
        if (message.text.isBlank() || message.service != null) return
        recent[key] = Message(id, null, message.chatId, message.senderId, message.text, message.time)
        if (recent.size > LIMIT) recent.remove(recent.keys.first())
    }

    private fun load(owner: Long): List<Message> {
        val raw = storage.readBlob("maxyou_deleted_$owner") ?: return emptyList()
        return runCatching { json.decodeFromString<List<Message>>(raw) }.getOrDefault(emptyList())
    }

    fun inChat(owner: Long, chatId: Long): List<Message> = load(owner).filter { it.chatId == chatId }

    fun deleted(owner: Long, chatId: Long, ids: Set<String>, enabled: Boolean, open: List<Message> = emptyList()): List<Message> {
        val cached = cache.load(chatId)
        if (cached.any { it.id in ids }) cache.save(chatId, cached.filterNot { it.id in ids })
        if (!enabled) return emptyList()
        val available = open.filter { it.chatId == chatId && it.id in ids }.associateBy { it.id }
        val copies = ids.mapNotNull { id ->
            val live = recent.remove(chatId to id)
            val message = available[id] ?: live ?: cached.find { it.id == id } ?: return@mapNotNull null
            if (message.senderId == owner || message.text.isBlank() || message.service != null) return@mapNotNull null
            Message(id, null, chatId, message.senderId, message.text, message.time)
        }
        val previous = load(owner)
        val updated = (previous + copies).distinctBy { it.chatId to it.id }.takeLast(LIMIT)
        if (updated != previous) save(owner, updated)
        return updated.filter { it.chatId == chatId }
    }

    fun clearChat(owner: Long, chatId: Long) {
        recent.keys.removeAll { it.first == chatId }
        cache.save(chatId, emptyList())
        save(owner, load(owner).filterNot { it.chatId == chatId })
    }

    fun reset(owner: Long?) {
        recent.clear()
        if (owner != null) storage.deleteBlob("maxyou_deleted_$owner")
    }

    private fun save(owner: Long, messages: List<Message>) {
        val name = "maxyou_deleted_$owner"
        if (messages.isEmpty()) storage.deleteBlob(name) else storage.writeBlob(name, json.encodeToString(messages))
    }

    private companion object {
        const val LIMIT = 500
    }
}
