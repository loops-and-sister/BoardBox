package com.example.network

import com.example.engine.core.GameId
import com.example.engine.core.GameMatchConfig
import com.example.engine.core.GamePlayerConfig
import com.example.ui.theme.BoardThemeId
import org.json.JSONArray
import org.json.JSONObject

enum class ConnectionTransport(val titleFa: String) {
    HOTSPOT_LAN("هات‌اسپات / شبکه محلی"),
    WIFI_DIRECT("Wi-Fi Direct (مستقیم)")
}

enum class NetworkConnectionStatus(val titleFa: String) {
    DISCONNECTED("قطع‌شده"),
    DISCOVERING("در حال جست‌وجو در شبکه محلی..."),
    WAITING_APPROVAL("در انتظار تأیید میزبان..."),
    CONNECTED("متصل"),
    RECONNECTING("تلاش برای اتصال مجدد..."),
    HOST_MIGRATED("میزبانی به بازیکن دیگر منتقل شد"),
    HOST_DISCONNECTED("میزبان قطع شد — بازی قابل بازیابی است")
}

data class NetworkPlayer(
    val playerId: String,
    val playerIndex: Int,
    val name: String,
    val isHost: Boolean,
    val isBot: Boolean,
    val botLevel: Int,
    val isReady: Boolean,
    val isConnected: Boolean,
    val colorIndex: Int,
    val avatarBase64: String? = null
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("playerId", playerId)
        put("playerIndex", playerIndex)
        put("name", name)
        put("isHost", isHost)
        put("isBot", isBot)
        put("botLevel", botLevel)
        put("isReady", isReady)
        put("isConnected", isConnected)
        put("colorIndex", colorIndex)
        if (avatarBase64 != null) put("avatarBase64", avatarBase64)
    }

    companion object {
        fun fromJson(obj: JSONObject): NetworkPlayer = NetworkPlayer(
            playerId = obj.getString("playerId"),
            playerIndex = obj.getInt("playerIndex"),
            name = obj.getString("name"),
            isHost = obj.getBoolean("isHost"),
            isBot = obj.getBoolean("isBot"),
            botLevel = obj.optInt("botLevel", 1),
            isReady = obj.getBoolean("isReady"),
            isConnected = obj.getBoolean("isConnected"),
            colorIndex = obj.optInt("colorIndex", obj.getInt("playerIndex")),
            avatarBase64 = if (obj.has("avatarBase64")) obj.getString("avatarBase64") else null
        )
    }
}

data class PendingJoinRequest(
    val requestId: String,
    val playerId: String,
    val playerName: String,
    val avatarBase64: String?,
    val providedPin: String
)

data class DiscoveredRoom(
    val roomId: String,
    val roomCode: String,
    val hostName: String,
    val hostIp: String,
    val tcpPort: Int,
    val gameId: GameId,
    val currentPlayers: Int,
    val maxPlayers: Int,
    val requiresPin: Boolean
)

data class RoomLobbyState(
    val roomId: String = "",
    val roomCode: String = "",
    val roomPin: String = "",
    val isHost: Boolean = false,
    val localPlayerId: String = "",
    val localPlayerIndex: Int = 0,
    val sessionId: String = "",
    val hostName: String = "",
    val hostIp: String = "",
    val tcpPort: Int = 45821,
    val gameId: GameId = GameId.LUDO,
    val themeId: BoardThemeId = BoardThemeId.CLASSIC,
    val maxPlayers: Int = 4,
    val botCount: Int = 0,
    val botDifficulty: Int = 2,
    val matchConfig: GameMatchConfig = GameMatchConfig(
        gameId = GameId.LUDO,
        players = listOf(GamePlayerConfig(0, "p0", "میزبان"))
    ),
    val players: List<NetworkPlayer> = emptyList(),
    val pendingRequests: List<PendingJoinRequest> = emptyList(),
    val status: NetworkConnectionStatus = NetworkConnectionStatus.DISCONNECTED,
    val matchStarted: Boolean = false,
    val statusMessageFa: String = "",
    val transport: ConnectionTransport = ConnectionTransport.HOTSPOT_LAN
) {
    val remainingCapacity: Int
        get() = (maxPlayers - players.size).coerceAtLeast(0)

    fun toLobbyPayload(): JSONObject = JSONObject().apply {
        put("roomId", roomId)
        put("roomCode", roomCode)
        put("hostName", hostName)
        put("gameId", gameId.id)
        put("themeId", themeId.id)
        put("maxPlayers", maxPlayers)
        put("botCount", botCount)
        put("botDifficulty", botDifficulty)
        put("matchConfig", matchConfig.toJson())
        put("matchStarted", matchStarted)
        put("players", JSONArray().apply { players.forEach { put(it.toJson()) } })
    }
}
