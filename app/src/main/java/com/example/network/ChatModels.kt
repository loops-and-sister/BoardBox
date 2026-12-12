package com.example.network

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.util.Collections

enum class ChatMessageType {
    TEXT,
    QUICK_REPLY,
    EMOJI,
    SYSTEM
}

data class ChatMessage(
    val msgId: String,
    val roomId: String,
    val senderId: String,
    val senderName: String,
    val senderAvatarBase64: String? = null,
    val senderColorIndex: Int = 0,
    val type: ChatMessageType = ChatMessageType.TEXT,
    val content: String,
    val timestampMs: Long = System.currentTimeMillis()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("msgId", msgId)
        put("roomId", roomId)
        put("senderId", senderId)
        put("senderName", senderName)
        if (senderAvatarBase64 != null) put("senderAvatarBase64", senderAvatarBase64)
        put("senderColorIndex", senderColorIndex)
        put("chatType", type.name)
        put("content", content)
        put("timestampMs", timestampMs)
    }

    companion object {
        fun fromJson(obj: JSONObject): ChatMessage = ChatMessage(
            msgId = obj.getString("msgId"),
            roomId = obj.getString("roomId"),
            senderId = obj.getString("senderId"),
            senderName = obj.getString("senderName"),
            senderAvatarBase64 = if (obj.has("senderAvatarBase64")) obj.getString("senderAvatarBase64") else null,
            senderColorIndex = obj.optInt("senderColorIndex", 0),
            type = runCatching { ChatMessageType.valueOf(obj.optString("chatType", "TEXT")) }
                .getOrDefault(ChatMessageType.TEXT),
            content = obj.getString("content"),
            timestampMs = obj.optLong("timestampMs", System.currentTimeMillis())
        )
    }
}

sealed class ChatSendValidation {
    data class Valid(val sanitizedText: String) : ChatSendValidation()
    data class Rejected(val reasonFa: String) : ChatSendValidation()
}

class ChatController {
    companion object {
        const val MAX_MESSAGE_LENGTH = 240
        const val MAX_HISTORY_PER_ROOM = 120
        const val MIN_INTERVAL_MS = 650L
        const val BURST_WINDOW_MS = 10_000L
        const val BURST_MAX_COUNT = 6

        val QUICK_REPLIES: List<Pair<String, ChatMessageType>> = listOf(
            "سلام!" to ChatMessageType.QUICK_REPLY,
            "نوبت توست!" to ChatMessageType.QUICK_REPLY,
            "حرکت خوبی بود!" to ChatMessageType.QUICK_REPLY,
            "موفق باشی!" to ChatMessageType.QUICK_REPLY,
            "نزدیک بود!" to ChatMessageType.QUICK_REPLY,
            "دوباره بازی کنیم؟" to ChatMessageType.QUICK_REPLY,
            "آفرین!" to ChatMessageType.QUICK_REPLY,
            "😄" to ChatMessageType.EMOJI,
            "😂" to ChatMessageType.EMOJI,
            "👍" to ChatMessageType.EMOJI,
            "❤️" to ChatMessageType.EMOJI
        )
    }

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _unreadCount = MutableStateFlow(0)
    val unreadCount: StateFlow<Int> = _unreadCount.asStateFlow()

    @Volatile
    private var activeRoomId: String = ""

    @Volatile
    private var isChatPanelOpen: Boolean = false

    private val seenMsgIds: MutableSet<String> = Collections.synchronizedSet(HashSet())
    private val senderRecentTimestamps = mutableMapOf<String, MutableList<Long>>()

    fun bindRoom(roomId: String) {
        if (activeRoomId != roomId) {
            clear()
            activeRoomId = roomId
        }
    }

    fun setPanelOpen(open: Boolean) {
        isChatPanelOpen = open
        if (open) _unreadCount.value = 0
    }

    fun validateOutgoing(
        senderId: String,
        rawText: String,
        nowMs: Long = System.currentTimeMillis()
    ): ChatSendValidation {
        val cleaned = rawText.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isEmpty()) {
            return ChatSendValidation.Rejected("پیام نمی‌تواند خالی باشد.")
        }
        if (cleaned.length > MAX_MESSAGE_LENGTH) {
            return ChatSendValidation.Rejected("طول پیام نباید بیشتر از $MAX_MESSAGE_LENGTH کاراکتر باشد.")
        }
        synchronized(senderRecentTimestamps) {
            val list = senderRecentTimestamps.getOrPut(senderId) { mutableListOf() }
            list.removeAll { nowMs - it > BURST_WINDOW_MS }
            val last = list.lastOrNull()
            if (last != null && nowMs - last < MIN_INTERVAL_MS) {
                return ChatSendValidation.Rejected("لطفاً کمی آهسته‌تر پیام بفرستید.")
            }
            if (list.size >= BURST_MAX_COUNT) {
                return ChatSendValidation.Rejected("محدودیت موقت ارسال پیام؛ چند لحظه صبر کنید.")
            }
            list.add(nowMs)
        }
        return ChatSendValidation.Valid(cleaned)
    }

    fun appendIncoming(msg: ChatMessage, localPlayerId: String): Boolean {
        if (activeRoomId.isNotEmpty() && msg.roomId != activeRoomId) return false
        if (!seenMsgIds.add(msg.msgId)) return false
        val trimmed = if (msg.content.length > MAX_MESSAGE_LENGTH) {
            msg.copy(content = msg.content.take(MAX_MESSAGE_LENGTH))
        } else msg

        val next = (_messages.value + trimmed).takeLast(MAX_HISTORY_PER_ROOM)
        _messages.value = next
        if (!isChatPanelOpen && trimmed.senderId != localPlayerId) {
            _unreadCount.value = _unreadCount.value + 1
        }
        return true
    }

    fun appendSystemNotice(roomId: String, textFa: String) {
        if (activeRoomId.isNotEmpty() && roomId != activeRoomId) return
        val sys = ChatMessage(
            msgId = "sys_${RoomSecurityManager.generateId().take(10)}",
            roomId = roomId,
            senderId = "system",
            senderName = "سیستم",
            type = ChatMessageType.SYSTEM,
            content = textFa
        )
        seenMsgIds.add(sys.msgId)
        _messages.value = (_messages.value + sys).takeLast(MAX_HISTORY_PER_ROOM)
    }

    fun clear() {
        activeRoomId = ""
        isChatPanelOpen = false
        _messages.value = emptyList()
        _unreadCount.value = 0
        seenMsgIds.clear()
        synchronized(senderRecentTimestamps) { senderRecentTimestamps.clear() }
    }
}
