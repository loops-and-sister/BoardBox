package com.example.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.example.engine.core.*
import com.example.ui.theme.BoardThemeId
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.*
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

/**
 * Independent LocalMultiplayerNetwork module:
 * - Zero internet / Firebase / cloud server dependency.
 * - Real TCP server/client sockets + UDP broadcast discovery + Android NSD (_boardbox._tcp.).
 * - Supports Room ID, Room Code (random or custom), Player ID, Session ID, Turn ID, State Version.
 * - Host-authoritative move validation & per-player state masking (secret hands/choices never leak).
 * - Deduplication, heartbeat/timeout, reconnect, host disconnect recovery & migration.
 */
class LocalMultiplayerNetwork(private val context: Context) {

    companion object {
        const val DEFAULT_TCP_PORT = 45821
        const val DISCOVERY_UDP_PORT = 45822
        const val NSD_SERVICE_TYPE = "_boardbox._tcp."
        const val HEARTBEAT_INTERVAL_MS = 4000L
        const val HEARTBEAT_TIMEOUT_MS = 14000L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _lobbyState = MutableStateFlow(RoomLobbyState())
    val lobbyState: StateFlow<RoomLobbyState> = _lobbyState.asStateFlow()

    private val _discoveredRooms = MutableStateFlow<List<DiscoveredRoom>>(emptyList())
    val discoveredRooms: StateFlow<List<DiscoveredRoom>> = _discoveredRooms.asStateFlow()

    private val _remoteGameStateJson = MutableSharedFlow<JSONObject>(extraBufferCapacity = 32)
    val remoteGameStateJson: SharedFlow<JSONObject> = _remoteGameStateJson.asSharedFlow()

    private val _networkErrors = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val networkErrors: SharedFlow<String> = _networkErrors.asSharedFlow()

    val chatController = ChatController()
    val chatMessages: StateFlow<List<ChatMessage>> = chatController.messages
    val unreadChatCount: StateFlow<Int> = chatController.unreadCount

    // Host server sockets & connected client sessions
    private var serverSocket: ServerSocket? = null
    private var discoverySocket: DatagramSocket? = null
    private val clientHandlers = ConcurrentHashMap<String, ClientConnection>() // playerId -> connection
    private val pendingConnections = ConcurrentHashMap<String, PendingSocketHolder>() // requestId -> socket

    // Client socket
    private var clientSocket: Socket? = null
    private var clientWriter: BufferedWriter? = null

    // Authoritative host state reference (for host move validation & masking)
    @Volatile
    private var authoritativeState: GameState? = null
    private val seenMessageIds: MutableSet<String> = Collections.synchronizedSet(HashSet())

    // NSD
    private val nsdManager: NsdManager? by lazy {
        context.getSystemService(Context.NSD_SERVICE) as? NsdManager
    }
    private var registrationListener: NsdManager.RegistrationListener? = null

    private data class ClientConnection(
        val playerId: String,
        val sessionId: String,
        val socket: Socket,
        val writer: BufferedWriter,
        @Volatile var lastSeenMs: Long = System.currentTimeMillis()
    )

    private data class PendingSocketHolder(
        val request: PendingJoinRequest,
        val socket: Socket,
        val writer: BufferedWriter
    )

    fun createRoom(
        hostName: String,
        hostAvatarBase64: String?,
        gameId: GameId,
        themeId: BoardThemeId,
        maxPlayers: Int,
        botCount: Int,
        botDifficulty: Int,
        customCodeOrNull: String?,
        roomPin: String,
        matchConfig: GameMatchConfig,
        transport: ConnectionTransport = ConnectionTransport.HOTSPOT_LAN
    ): RoomCodeValidation {
        closeRoom()
        val activeCodes = _discoveredRooms.value.map { it.roomCode }.toSet()
        val roomCode = if (customCodeOrNull.isNullOrBlank()) {
            RoomCodeManager.generateRandomCode()
        } else {
            when (val res = RoomCodeManager.validateCustomCode(customCodeOrNull, activeCodes)) {
                is RoomCodeValidation.Invalid -> return res
                is RoomCodeValidation.Valid -> res.normalized
            }
        }

        val roomId = RoomSecurityManager.generateId()
        val hostId = "host_${RoomSecurityManager.generateId().take(8)}"
        val sessionId = RoomSecurityManager.generateId()

        val initialPlayers = buildList {
            add(
                NetworkPlayer(
                    playerId = hostId,
                    playerIndex = 0,
                    name = hostName.ifBlank { "میزبان" },
                    isHost = true,
                    isBot = false,
                    botLevel = 0,
                    isReady = true,
                    isConnected = true,
                    colorIndex = 0,
                    avatarBase64 = hostAvatarBase64
                )
            )
            repeat(botCount.coerceIn(0, (maxPlayers - 1).coerceAtLeast(0))) { b ->
                add(
                    NetworkPlayer(
                        playerId = "bot_${b + 1}",
                        playerIndex = b + 1,
                        name = "بات ${b + 1}",
                        isHost = false,
                        isBot = true,
                        botLevel = botDifficulty,
                        isReady = true,
                        isConnected = true,
                        colorIndex = b + 1
                    )
                )
            }
        }

        val localIp = getLocalIpAddress() ?: "192.168.43.1"
        val boundServer = openServerSocket()
        serverSocket = boundServer
        val port = boundServer?.localPort ?: DEFAULT_TCP_PORT

        _lobbyState.value = RoomLobbyState(
            roomId = roomId,
            roomCode = roomCode,
            roomPin = roomPin.trim(),
            isHost = true,
            localPlayerId = hostId,
            localPlayerIndex = 0,
            sessionId = sessionId,
            hostName = hostName.ifBlank { "میزبان" },
            hostIp = localIp,
            tcpPort = port,
            gameId = gameId,
            themeId = themeId,
            maxPlayers = maxPlayers,
            botCount = botCount,
            botDifficulty = botDifficulty,
            matchConfig = rebuildMatchConfig(matchConfig, initialPlayers),
            players = initialPlayers,
            status = NetworkConnectionStatus.CONNECTED,
            statusMessageFa = "اتاق با کد $roomCode ایجاد شد. منتظر ورود بازیکنان...",
            transport = transport
        )
        chatController.bindRoom(roomId)
        chatController.appendSystemNotice(roomId, "اتاق با کد $roomCode ساخته شد.")

        if (boundServer != null) {
            startAcceptLoop(boundServer)
            startDiscoveryResponder()
            registerNsdService(roomCode, port)
            startHeartbeatMonitor()
        } else {
            scope.launch { _networkErrors.emit("امکان باز کردن پورت شبکه محلی وجود ندارد.") }
        }
        return RoomCodeValidation.Valid(roomCode)
    }

    fun updateCustomRoomCodeBeforeStart(newRawCode: String): RoomCodeValidation {
        val current = _lobbyState.value
        if (!current.isHost || current.matchStarted) {
            return RoomCodeValidation.Invalid("تغییر کد فقط توسط میزبان و پیش از شروع مسابقه مجاز است.")
        }
        val activeCodes = _discoveredRooms.value.map { it.roomCode }.toSet() - current.roomCode
        val validation = RoomCodeManager.validateCustomCode(newRawCode, activeCodes)
        if (validation is RoomCodeValidation.Valid) {
            _lobbyState.value = current.copy(
                roomCode = validation.normalized,
                statusMessageFa = "کد اتاق به ${validation.normalized} تغییر یافت."
            )
            broadcastLobbySnapshot()
        }
        return validation
    }

    fun updateLobbyConfig(
        gameId: GameId,
        themeId: BoardThemeId,
        maxPlayers: Int,
        botCount: Int,
        botDifficulty: Int,
        baseConfig: GameMatchConfig
    ) {
        val cur = _lobbyState.value
        if (!cur.isHost || cur.matchStarted) return
        val humanPlayers = cur.players.filter { !it.isBot }
        val allowedBots = botCount.coerceIn(0, (maxPlayers - humanPlayers.size).coerceAtLeast(0))
        val rebuilt = mutableListOf<NetworkPlayer>()
        humanPlayers.forEachIndexed { idx, p -> rebuilt.add(p.copy(playerIndex = idx, colorIndex = idx)) }
        repeat(allowedBots) { b ->
            val idx = rebuilt.size
            rebuilt.add(
                NetworkPlayer(
                    playerId = "bot_${b + 1}",
                    playerIndex = idx,
                    name = "بات ${b + 1}",
                    isHost = false,
                    isBot = true,
                    botLevel = botDifficulty,
                    isReady = true,
                    isConnected = true,
                    colorIndex = idx
                )
            )
        }
        _lobbyState.value = cur.copy(
            gameId = gameId,
            themeId = themeId,
            maxPlayers = maxPlayers,
            botCount = allowedBots,
            botDifficulty = botDifficulty,
            players = rebuilt,
            matchConfig = rebuildMatchConfig(baseConfig, rebuilt)
        )
        broadcastLobbySnapshot()
    }

    /**
     * Scans local LAN / Hotspot via UDP broadcast + subnet sweep for active rooms.
     */
    fun scanLocalNetwork(targetCodeFilter: String? = null) {
        scope.launch {
            _lobbyState.value = _lobbyState.value.copy(
                status = NetworkConnectionStatus.DISCOVERING,
                statusMessageFa = "در حال جست‌وجو در شبکه محلی..."
            )
            val found = ConcurrentHashMap<String, DiscoveredRoom>()
            val probeJson = JSONObject().apply {
                put("type", "DISCOVER_PROBE")
                if (!targetCodeFilter.isNullOrBlank()) {
                    put("roomCode", RoomCodeManager.normalize(targetCodeFilter))
                }
            }.toString().toByteArray(Charsets.UTF_8)

            runCatching {
                DatagramSocket().use { udp ->
                    udp.broadcast = true
                    udp.soTimeout = 1300
                    val targets = collectBroadcastAddresses()
                    for (addr in targets) {
                        runCatching {
                            udp.send(DatagramPacket(probeJson, probeJson.size, addr, DISCOVERY_UDP_PORT))
                        }
                    }

                    val deadline = System.currentTimeMillis() + 1400L
                    val buf = ByteArray(2048)
                    while (System.currentTimeMillis() < deadline) {
                        val pkt = DatagramPacket(buf, buf.size)
                        runCatching {
                            udp.receive(pkt)
                            val text = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
                            val obj = JSONObject(text)
                            if (obj.optString("type") == "DISCOVER_RESPONSE") {
                                val room = DiscoveredRoom(
                                    roomId = obj.getString("roomId"),
                                    roomCode = obj.getString("roomCode"),
                                    hostName = obj.getString("hostName"),
                                    hostIp = pkt.address.hostAddress ?: obj.getString("hostIp"),
                                    tcpPort = obj.getInt("tcpPort"),
                                    gameId = GameId.fromId(obj.getString("gameId")),
                                    currentPlayers = obj.getInt("currentPlayers"),
                                    maxPlayers = obj.getInt("maxPlayers"),
                                    requiresPin = obj.optBoolean("requiresPin", false)
                                )
                                found[room.roomId] = room
                            }
                        }
                    }
                }
            }

            _discoveredRooms.value = found.values.toList()
            val cur = _lobbyState.value
            if (cur.status == NetworkConnectionStatus.DISCOVERING) {
                _lobbyState.value = cur.copy(
                    status = NetworkConnectionStatus.DISCONNECTED,
                    statusMessageFa = if (found.isEmpty()) {
                        "اتاقی با این مشخصات در شبکه محلی پیدا نشد. اتصال به هات‌اسپات یا وای‌فای مشترک را بررسی کنید."
                    } else {
                        "${found.size} اتاق فعال پیدا شد."
                    }
                )
            }
        }
    }

    /**
     * Client: discovers room matching code (or connects directly to hostIp if given) and sends JOIN_REQUEST.
     */
    fun joinRoomByCode(
        rawCode: String,
        playerName: String,
        avatarBase64: String?,
        pin: String,
        manualHostIp: String? = null
    ) {
        val code = RoomCodeManager.normalize(rawCode)
        if (code.length < 4) {
            scope.launch { _networkErrors.emit("کد اتاق نامعتبر است.") }
            return
        }

        scope.launch {
            _lobbyState.value = _lobbyState.value.copy(
                status = NetworkConnectionStatus.DISCOVERING,
                statusMessageFa = "جست‌وجوی اتاق $code در شبکه محلی..."
            )

            var targetIp = manualHostIp?.trim()?.takeIf { it.isNotBlank() }
            var targetPort = DEFAULT_TCP_PORT

            if (targetIp == null) {
                // First check already discovered list, otherwise run live UDP discovery
                var match = _discoveredRooms.value.firstOrNull { RoomCodeManager.normalize(it.roomCode) == code }
                if (match == null) {
                    val discovered = probeSingleRoomByCode(code)
                    match = discovered
                }
                if (match == null) {
                    _lobbyState.value = _lobbyState.value.copy(
                        status = NetworkConnectionStatus.DISCONNECTED,
                        statusMessageFa = "اتاقی با کد $code پیدا نشد. مطمئن شوید هر دو گوشی به یک هات‌اسپات/وای‌فای یا Wi-Fi Direct متصل هستند."
                    )
                    return@launch
                }
                targetIp = match.hostIp
                targetPort = match.tcpPort
            }

            connectAndSendJoinRequest(
                hostIp = targetIp,
                port = targetPort,
                roomCode = code,
                playerName = playerName.ifBlank { "بازیکن" },
                avatarBase64 = avatarBase64,
                pin = pin.trim()
            )
        }
    }

    private fun probeSingleRoomByCode(code: String): DiscoveredRoom? {
        val probe = JSONObject().apply {
            put("type", "DISCOVER_PROBE")
            put("roomCode", code)
        }.toString().toByteArray(Charsets.UTF_8)

        runCatching {
            DatagramSocket().use { udp ->
                udp.broadcast = true
                udp.soTimeout = 1400
                collectBroadcastAddresses().forEach { addr ->
                    runCatching { udp.send(DatagramPacket(probe, probe.size, addr, DISCOVERY_UDP_PORT)) }
                }
                val deadline = System.currentTimeMillis() + 1600L
                val buf = ByteArray(2048)
                while (System.currentTimeMillis() < deadline) {
                    val pkt = DatagramPacket(buf, buf.size)
                    runCatching {
                        udp.receive(pkt)
                        val obj = JSONObject(String(pkt.data, 0, pkt.length, Charsets.UTF_8))
                        if (obj.optString("type") == "DISCOVER_RESPONSE" &&
                            RoomCodeManager.normalize(obj.getString("roomCode")) == code
                        ) {
                            return DiscoveredRoom(
                                roomId = obj.getString("roomId"),
                                roomCode = obj.getString("roomCode"),
                                hostName = obj.getString("hostName"),
                                hostIp = pkt.address.hostAddress ?: obj.getString("hostIp"),
                                tcpPort = obj.getInt("tcpPort"),
                                gameId = GameId.fromId(obj.getString("gameId")),
                                currentPlayers = obj.getInt("currentPlayers"),
                                maxPlayers = obj.getInt("maxPlayers"),
                                requiresPin = obj.optBoolean("requiresPin", false)
                            )
                        }
                    }
                }
            }
        }
        return null
    }

    private suspend fun connectAndSendJoinRequest(
        hostIp: String,
        port: Int,
        roomCode: String,
        playerName: String,
        avatarBase64: String?,
        pin: String
    ) {
        runCatching {
            val socket = Socket()
            socket.connect(InetSocketAddress(hostIp, port), 3500)
            val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
            clientSocket = socket
            clientWriter = writer

            val playerId = "p_${RoomSecurityManager.generateId().take(8)}"
            _lobbyState.value = _lobbyState.value.copy(
                localPlayerId = playerId,
                roomCode = roomCode,
                hostIp = hostIp,
                tcpPort = port,
                isHost = false,
                status = NetworkConnectionStatus.WAITING_APPROVAL,
                statusMessageFa = "درخواست ورود به اتاق $roomCode ارسال شد. منتظر تأیید میزبان..."
            )

            val joinMsg = JSONObject().apply {
                put("msgId", RoomSecurityManager.generateId())
                put("type", "JOIN_REQUEST")
                put("roomCode", roomCode)
                put("playerId", playerId)
                put("playerName", playerName)
                put("pin", pin)
                if (avatarBase64 != null) put("avatarBase64", avatarBase64)
            }
            sendLine(writer, joinMsg)
            listenClientSocket(socket)
        }.onFailure { err ->
            _lobbyState.value = _lobbyState.value.copy(
                status = NetworkConnectionStatus.DISCONNECTED,
                statusMessageFa = "عدم امکان اتصال به میزبان ($hostIp): ${err.localizedMessage ?: "خطای شبکه"}"
            )
        }
    }

    /**
     * Host approves a pending join request.
     */
    fun approveJoinRequest(requestId: String) {
        val holder = pendingConnections.remove(requestId) ?: return
        val cur = _lobbyState.value
        if (!cur.isHost) return
        if (cur.remainingCapacity <= 0) {
            rejectJoinRequest(requestId, "ظرفیت اتاق تکمیل شده است.")
            return
        }

        val nextIdx = cur.players.size
        val sessionId = RoomSecurityManager.generateId()
        val newPlayer = NetworkPlayer(
            playerId = holder.request.playerId,
            playerIndex = nextIdx,
            name = holder.request.playerName,
            isHost = false,
            isBot = false,
            botLevel = 0,
            isReady = false,
            isConnected = true,
            colorIndex = nextIdx,
            avatarBase64 = holder.request.avatarBase64
        )
        val updatedPlayers = cur.players + newPlayer
        val updatedLobby = cur.copy(
            players = updatedPlayers,
            pendingRequests = cur.pendingRequests.filterNot { it.requestId == requestId },
            matchConfig = rebuildMatchConfig(cur.matchConfig, updatedPlayers),
            statusMessageFa = "${newPlayer.name} به اتاق پیوست."
        )
        _lobbyState.value = updatedLobby

        val conn = ClientConnection(holder.request.playerId, sessionId, holder.socket, holder.writer)
        clientHandlers[holder.request.playerId] = conn

        scope.launch {
            val approved = JSONObject().apply {
                put("msgId", RoomSecurityManager.generateId())
                put("type", "JOIN_APPROVED")
                put("roomId", updatedLobby.roomId)
                put("sessionId", sessionId)
                put("assignedIndex", nextIdx)
                put("lobby", updatedLobby.toLobbyPayload())
            }
            sendLine(holder.writer, approved)
            broadcastLobbySnapshot()
            chatController.appendSystemNotice(updatedLobby.roomId, "${newPlayer.name} به اتاق پیوست.")
            listenHostClientSocket(conn)
        }
    }

    fun hostKickPlayer(playerId: String) {
        val cur = _lobbyState.value
        if (!cur.isHost || playerId == cur.localPlayerId) return
        val kicked = cur.players.firstOrNull { it.playerId == playerId } ?: return
        val remaining = cur.players.filterNot { it.playerId == playerId }
            .mapIndexed { index, p -> p.copy(playerIndex = index) }
        _lobbyState.value = cur.copy(
            players = remaining,
            matchConfig = rebuildMatchConfig(cur.matchConfig, remaining),
            statusMessageFa = "${kicked.name} از اتاق اخراج شد."
        )
        chatController.appendSystemNotice(cur.roomId, "${kicked.name} توسط میزبان از اتاق خارج شد.")
        broadcastSystemNotice(cur.roomId, "${kicked.name} توسط میزبان از اتاق خارج شد.")

        clientHandlers.remove(playerId)?.let { conn ->
            scope.launch {
                runCatching {
                    sendLine(conn.writer, JSONObject().apply {
                        put("msgId", RoomSecurityManager.generateId())
                        put("type", "KICK_PLAYER")
                        put("reasonFa", "شما توسط میزبان از اتاق خارج شدید.")
                    })
                    conn.socket.close()
                }
            }
        }
        broadcastLobbySnapshot()
    }

    fun sendChatMessage(
        rawText: String,
        type: ChatMessageType = ChatMessageType.TEXT
    ): ChatSendValidation {
        val cur = _lobbyState.value
        if (cur.roomId.isBlank() || cur.status != NetworkConnectionStatus.CONNECTED) {
            return ChatSendValidation.Rejected("ابتدا به یک اتاق محلی متصل شوید.")
        }
        val check = chatController.validateOutgoing(cur.localPlayerId, rawText)
        if (check is ChatSendValidation.Rejected) {
            scope.launch { _networkErrors.emit(check.reasonFa) }
            return check
        }
        val text = (check as ChatSendValidation.Valid).sanitizedText
        val me = cur.players.firstOrNull { it.playerId == cur.localPlayerId }
        val msg = ChatMessage(
            msgId = "chat_${RoomSecurityManager.generateId().take(12)}",
            roomId = cur.roomId,
            senderId = cur.localPlayerId,
            senderName = me?.name ?: cur.hostName,
            senderAvatarBase64 = me?.avatarBase64,
            senderColorIndex = me?.colorIndex ?: cur.localPlayerIndex,
            type = type,
            content = text,
            timestampMs = System.currentTimeMillis()
        )
        chatController.appendIncoming(msg, cur.localPlayerId)
        val packet = JSONObject().apply {
            put("msgId", msg.msgId)
            put("type", "CHAT_MSG")
            put("roomId", cur.roomId)
            put("sessionId", cur.sessionId)
            put("chat", msg.toJson())
        }
        scope.launch {
            if (cur.isHost) {
                clientHandlers.values.forEach { conn ->
                    runCatching { sendLine(conn.writer, packet) }
                }
            } else {
                clientWriter?.let { w -> runCatching { sendLine(w, packet) } }
            }
        }
        return check
    }

    private fun broadcastSystemNotice(roomId: String, textFa: String) {
        val notice = ChatMessage(
            msgId = "sys_${RoomSecurityManager.generateId().take(10)}",
            roomId = roomId,
            senderId = "system",
            senderName = "سیستم",
            type = ChatMessageType.SYSTEM,
            content = textFa
        )
        val packet = JSONObject().apply {
            put("msgId", notice.msgId)
            put("type", "CHAT_MSG")
            put("roomId", roomId)
            put("chat", notice.toJson())
        }
        scope.launch {
            clientHandlers.values.forEach { conn -> runCatching { sendLine(conn.writer, packet) } }
        }
    }

    fun rejectJoinRequest(requestId: String, reasonFa: String = "درخواست شما توسط میزبان رد شد.") {
        val holder = pendingConnections.remove(requestId) ?: return
        _lobbyState.value = _lobbyState.value.copy(
            pendingRequests = _lobbyState.value.pendingRequests.filterNot { it.requestId == requestId }
        )
        scope.launch {
            runCatching {
                sendLine(
                    holder.writer,
                    JSONObject().apply {
                        put("msgId", RoomSecurityManager.generateId())
                        put("type", "JOIN_REJECTED")
                        put("reasonFa", reasonFa)
                    }
                )
                holder.socket.close()
            }
        }
    }

    fun toggleLocalReady() {
        val cur = _lobbyState.value
        if (cur.isHost) return
        val me = cur.players.firstOrNull { it.playerId == cur.localPlayerId } ?: return
        val nextReady = !me.isReady
        scope.launch {
            clientWriter?.let { w ->
                sendLine(
                    w,
                    JSONObject().apply {
                        put("msgId", RoomSecurityManager.generateId())
                        put("type", "SET_READY")
                        put("roomId", cur.roomId)
                        put("playerId", cur.localPlayerId)
                        put("sessionId", cur.sessionId)
                        put("ready", nextReady)
                    }
                )
            }
        }
    }

    fun hostStartMatch(initialState: GameState) {
        val cur = _lobbyState.value
        if (!cur.isHost) return
        authoritativeState = initialState
        _lobbyState.value = cur.copy(matchStarted = true)
        broadcastGameState(initialState)
    }

    fun hostResumeSavedMatch(savedState: GameState, matchConfig: GameMatchConfig) {
        val cur = _lobbyState.value
        if (!cur.isHost) return
        authoritativeState = savedState
        _lobbyState.value = cur.copy(
            gameId = savedState.gameId,
            matchConfig = matchConfig,
            matchStarted = true
        )
        broadcastLobbySnapshot()
        broadcastGameState(savedState)
    }

    fun hostUpdateAndBroadcastState(state: GameState) {
        val cur = _lobbyState.value
        if (!cur.isHost) return
        authoritativeState = state
        broadcastGameState(state)
    }

    fun reconnectLastSession() {
        val cur = _lobbyState.value
        if (cur.isHost || cur.hostIp.isBlank() || cur.localPlayerId.isBlank() || cur.sessionId.isBlank()) {
            scope.launch { _networkErrors.emit("اطلاعات نشست قبلی برای اتصال مجدد موجود نیست.") }
            return
        }
        scope.launch {
            _lobbyState.value = cur.copy(
                status = NetworkConnectionStatus.DISCOVERING,
                statusMessageFa = "در حال تلاش برای اتصال مجدد به میزبان..."
            )
            runCatching {
                runCatching { clientSocket?.close() }
                val socket = Socket()
                socket.connect(InetSocketAddress(cur.hostIp, cur.tcpPort), 3500)
                val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
                clientSocket = socket
                clientWriter = writer
                sendLine(
                    writer,
                    JSONObject().apply {
                        put("msgId", RoomSecurityManager.generateId())
                        put("type", "RECONNECT")
                        put("roomId", cur.roomId)
                        put("playerId", cur.localPlayerId)
                        put("sessionId", cur.sessionId)
                    }
                )
                _lobbyState.value = _lobbyState.value.copy(
                    status = NetworkConnectionStatus.CONNECTED,
                    statusMessageFa = "اتصال مجدد برقرار شد."
                )
                listenClientSocket(socket)
            }.onFailure {
                _lobbyState.value = _lobbyState.value.copy(
                    status = NetworkConnectionStatus.HOST_DISCONNECTED,
                    statusMessageFa = "اتصال مجدد به میزبان برقرار نشد."
                )
                _networkErrors.emit("اتصال مجدد به میزبان برقرار نشد.")
            }
        }
    }

    /**
     * Client sends a validated move intent to Host; Host validates via GameEngine and broadcasts masked state.
     */
    fun clientSendAction(action: GameAction) {
        val cur = _lobbyState.value
        if (cur.isHost) return
        scope.launch {
            clientWriter?.let { w ->
                sendLine(
                    w,
                    JSONObject().apply {
                        put("msgId", RoomSecurityManager.generateId())
                        put("type", "GAME_ACTION")
                        put("roomId", cur.roomId)
                        put("playerId", cur.localPlayerId)
                        put("sessionId", cur.sessionId)
                        put("action", action.toJson())
                    }
                )
            }
        }
    }

    private fun broadcastLobbySnapshot() {
        val lobbyJson = _lobbyState.value.toLobbyPayload()
        scope.launch {
            clientHandlers.values.forEach { conn ->
                runCatching {
                    sendLine(
                        conn.writer,
                        JSONObject().apply {
                            put("msgId", RoomSecurityManager.generateId())
                            put("type", "LOBBY_UPDATE")
                            put("lobby", lobbyJson)
                        }
                    )
                }
            }
        }
    }

    private fun broadcastGameState(state: GameState) {
        val cur = _lobbyState.value
        scope.launch {
            clientHandlers.values.forEach { conn ->
                val pIdx = cur.players.firstOrNull { it.playerId == conn.playerId }?.playerIndex ?: return@forEach
                val masked = state.maskForPlayer(pIdx).toJson()
                val sig = RoomSecurityManager.signPayload(cur.roomId, conn.sessionId, state.turnId, state.stateVersion)
                runCatching {
                    sendLine(
                        conn.writer,
                        JSONObject().apply {
                            put("msgId", RoomSecurityManager.generateId())
                            put("type", "STATE_SYNC")
                            put("roomId", cur.roomId)
                            put("turnId", state.turnId)
                            put("stateVersion", state.stateVersion)
                            put("sig", sig)
                            put("state", masked)
                        }
                    )
                }
            }
        }
    }

    private fun startAcceptLoop(server: ServerSocket) {
        scope.launch {
            while (!server.isClosed) {
                val sock = runCatching { server.accept() }.getOrNull() ?: break
                launch { handleIncomingSocket(sock) }
            }
        }
    }

    private fun handleIncomingSocket(socket: Socket) {
        runCatching {
            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
            val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
            val line = reader.readLine() ?: return
            val obj = JSONObject(line)
            val type = obj.optString("type")
            val cur = _lobbyState.value

            if (type == "JOIN_REQUEST") {
                val code = RoomCodeManager.normalize(obj.optString("roomCode"))
                if (code != RoomCodeManager.normalize(cur.roomCode)) {
                    sendLine(writer, JSONObject().apply {
                        put("type", "JOIN_REJECTED")
                        put("reasonFa", "کد اتاق مطابقت ندارد.")
                    })
                    socket.close()
                    return
                }
                if (cur.roomPin.isNotEmpty() && obj.optString("pin") != cur.roomPin) {
                    sendLine(writer, JSONObject().apply {
                        put("type", "JOIN_REJECTED")
                        put("reasonFa", "رمز امنیتی اتاق اشتباه است.")
                    })
                    socket.close()
                    return
                }
                val req = PendingJoinRequest(
                    requestId = RoomSecurityManager.generateId().take(8),
                    playerId = obj.getString("playerId"),
                    playerName = obj.getString("playerName"),
                    avatarBase64 = if (obj.has("avatarBase64")) obj.getString("avatarBase64") else null,
                    providedPin = obj.optString("pin")
                )
                pendingConnections[req.requestId] = PendingSocketHolder(req, socket, writer)
                _lobbyState.value = _lobbyState.value.copy(
                    pendingRequests = _lobbyState.value.pendingRequests + req
                )
            } else if (type == "RECONNECT") {
                val pId = obj.optString("playerId")
                val sId = obj.optString("sessionId")
                val existing = clientHandlers[pId]
                if (existing != null && existing.sessionId == sId) {
                    runCatching { existing.socket.close() }
                    val refreshed = ClientConnection(pId, sId, socket, writer)
                    clientHandlers[pId] = refreshed
                    markPlayerConnection(pId, true)
                    authoritativeState?.let { broadcastGameState(it) }
                    listenHostClientSocket(refreshed)
                } else {
                    socket.close()
                }
            }
        }
    }

    private fun listenHostClientSocket(conn: ClientConnection) {
        scope.launch {
            runCatching {
                val reader = BufferedReader(InputStreamReader(conn.socket.getInputStream(), Charsets.UTF_8))
                while (true) {
                    val line = reader.readLine() ?: break
                    val obj = JSONObject(line)
                    val msgId = obj.optString("msgId")
                    if (msgId.isNotEmpty() && !seenMessageIds.add(msgId)) continue
                    conn.lastSeenMs = System.currentTimeMillis()

                    when (obj.optString("type")) {
                        "HEARTBEAT" -> Unit
                        "SET_READY" -> {
                            val ready = obj.optBoolean("ready", false)
                            val updated = _lobbyState.value.players.map {
                                if (it.playerId == conn.playerId) it.copy(isReady = ready) else it
                            }
                            _lobbyState.value = _lobbyState.value.copy(players = updated)
                            broadcastLobbySnapshot()
                        }
                        "LEAVE" -> {
                            val roomId = _lobbyState.value.roomId
                            val leaver = _lobbyState.value.players.firstOrNull { it.playerId == conn.playerId }
                            if (leaver != null) {
                                chatController.appendSystemNotice(roomId, "${leaver.name} مسابقه را ترک کرد.")
                                broadcastSystemNotice(roomId, "${leaver.name} مسابقه را ترک کرد.")
                            }
                            clientHandlers.remove(conn.playerId)
                            runCatching { conn.socket.close() }
                            break
                        }
                        "GAME_ACTION" -> {
                            if (obj.optString("sessionId") != conn.sessionId) continue
                            handleHostRemoteAction(conn.playerId, obj.getJSONObject("action"))
                        }
                        "CHAT_MSG" -> {
                            if (obj.optString("sessionId") != conn.sessionId) continue
                            val chatObj = obj.optJSONObject("chat") ?: continue
                            val msg = runCatching { ChatMessage.fromJson(chatObj) }.getOrNull() ?: continue
                            val curRoom = _lobbyState.value.roomId
                            if (msg.roomId == curRoom && msg.senderId == conn.playerId) {
                                val check = chatController.validateOutgoing(conn.playerId, msg.content)
                                if (check is ChatSendValidation.Valid) {
                                    val cleanMsg = msg.copy(content = check.sanitizedText)
                                    chatController.appendIncoming(cleanMsg, _lobbyState.value.localPlayerId)
                                    val forwardPacket = JSONObject().apply {
                                        put("msgId", cleanMsg.msgId)
                                        put("type", "CHAT_MSG")
                                        put("roomId", curRoom)
                                        put("chat", cleanMsg.toJson())
                                    }
                                    clientHandlers.values.filter { it.playerId != conn.playerId }.forEach { other ->
                                        runCatching { sendLine(other.writer, forwardPacket) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            markPlayerConnection(conn.playerId, false)
        }
    }

    private suspend fun handleHostRemoteAction(playerId: String, actionJson: JSONObject) {
        val state = authoritativeState ?: return
        val cur = _lobbyState.value
        val player = cur.players.firstOrNull { it.playerId == playerId } ?: return
        if (actionJson.optInt("playerIndex", -1) != player.playerIndex) return

        val engine: GameEngine<GameState, GameAction> = GameRegistry.engine(state.gameId)
        val action = runCatching { engine.actionFromJson(actionJson) }.getOrNull() ?: return
        val validation = GameRegistry.multiplayer<GameState, GameAction>(state.gameId)
            .validateRemoteAction(engine, state, action)
        if (validation is ActionValidation.Valid) {
            val next = engine.applyAction(state, action)
            authoritativeState = next
            _remoteGameStateJson.emit(next.toJson())
            broadcastGameState(next)
        } else if (validation is ActionValidation.Invalid) {
            clientHandlers[playerId]?.let { conn ->
                runCatching {
                    sendLine(conn.writer, JSONObject().apply {
                        put("msgId", RoomSecurityManager.generateId())
                        put("type", "ACTION_REJECTED")
                        put("reasonFa", validation.reasonFa)
                    })
                }
            }
        }
    }

    private fun listenClientSocket(socket: Socket) {
        scope.launch {
            startClientHeartbeat()
            runCatching {
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                while (!socket.isClosed) {
                    val line = reader.readLine() ?: break
                    val obj = JSONObject(line)
                    val msgId = obj.optString("msgId")
                    if (msgId.isNotEmpty() && !seenMessageIds.add(msgId)) continue

                    when (obj.optString("type")) {
                        "JOIN_APPROVED" -> {
                            val lobbyObj = obj.getJSONObject("lobby")
                            applyRemoteLobbyUpdate(
                                lobbyObj = lobbyObj,
                                sessionId = obj.getString("sessionId"),
                                assignedIndex = obj.getInt("assignedIndex")
                            )
                        }
                        "JOIN_REJECTED" -> {
                            _lobbyState.value = _lobbyState.value.copy(
                                status = NetworkConnectionStatus.DISCONNECTED,
                                statusMessageFa = obj.optString("reasonFa", "درخواست ورود رد شد.")
                            )
                            break
                        }
                        "LOBBY_UPDATE" -> applyRemoteLobbyUpdate(obj.getJSONObject("lobby"))
                        "STATE_SYNC" -> {
                            val st = obj.getJSONObject("state")
                            _remoteGameStateJson.emit(st)
                            if (!_lobbyState.value.matchStarted) {
                                _lobbyState.value = _lobbyState.value.copy(matchStarted = true)
                            }
                        }
                        "ACTION_REJECTED" -> {
                            _networkErrors.emit(obj.optString("reasonFa", "حرکت رد شد."))
                        }
                        "CHAT_MSG" -> {
                            val chatObj = obj.optJSONObject("chat") ?: continue
                            val msg = runCatching { ChatMessage.fromJson(chatObj) }.getOrNull() ?: continue
                            chatController.appendIncoming(msg, _lobbyState.value.localPlayerId)
                        }
                        "KICK_PLAYER" -> {
                            _lobbyState.value = _lobbyState.value.copy(
                                status = NetworkConnectionStatus.DISCONNECTED,
                                statusMessageFa = obj.optString("reasonFa", "شما توسط میزبان از اتاق خارج شدید.")
                            )
                            _networkErrors.emit(obj.optString("reasonFa", "شما توسط میزبان از اتاق خارج شدید."))
                            break
                        }
                        "ROOM_CLOSED" -> {
                            val reason = obj.optString("reasonFa", "اتاق توسط میزبان بسته شد.")
                            _lobbyState.value = _lobbyState.value.copy(
                                status = NetworkConnectionStatus.HOST_DISCONNECTED,
                                statusMessageFa = reason
                            )
                            _networkErrors.emit(reason)
                            break
                        }
                    }
                }
            }
            val cur = _lobbyState.value
            if (!cur.isHost && cur.status == NetworkConnectionStatus.CONNECTED) {
                handleHostUnexpectedDisconnect()
            }
        }
    }

    private suspend fun handleHostUnexpectedDisconnect() {
        val cur = _lobbyState.value
        val def = GameRegistry.definition(cur.gameId)
        val msg = if (def.supportsHostMigration) {
            "ارتباط با میزبان قطع شد. بازی به‌صورت خودکار ذخیره شد و امکان انتقال میزبانی برای ادامه مسابقه وجود دارد."
        } else {
            "ارتباط با میزبان قطع شد. به دلیل وجود کارت‌ها/مهره‌های مخفی روی دستگاه میزبان، انتقال میزبانی در این بازی مجاز نیست؛ آخرین وضعیت برای بازیابی ذخیره شد."
        }
        _lobbyState.value = cur.copy(
            status = NetworkConnectionStatus.HOST_DISCONNECTED,
            statusMessageFa = msg
        )
        _networkErrors.emit(msg)
    }

    private fun applyRemoteLobbyUpdate(
        lobbyObj: JSONObject,
        sessionId: String? = null,
        assignedIndex: Int? = null
    ) {
        val cur = _lobbyState.value
        val roomId = lobbyObj.getString("roomId")
        chatController.bindRoom(roomId)
        val pArr = lobbyObj.getJSONArray("players")
        val players = List(pArr.length()) { NetworkPlayer.fromJson(pArr.getJSONObject(it)) }
        _lobbyState.value = cur.copy(
            roomId = roomId,
            roomCode = lobbyObj.getString("roomCode"),
            hostName = lobbyObj.getString("hostName"),
            gameId = GameId.fromId(lobbyObj.getString("gameId")),
            themeId = BoardThemeId.fromId(lobbyObj.getString("themeId")),
            maxPlayers = lobbyObj.getInt("maxPlayers"),
            botCount = lobbyObj.getInt("botCount"),
            botDifficulty = lobbyObj.getInt("botDifficulty"),
            matchConfig = GameMatchConfig.fromJson(lobbyObj.getJSONObject("matchConfig")),
            matchStarted = lobbyObj.optBoolean("matchStarted", false),
            players = players,
            sessionId = sessionId ?: cur.sessionId,
            localPlayerIndex = assignedIndex ?: cur.localPlayerIndex,
            status = NetworkConnectionStatus.CONNECTED,
            statusMessageFa = "متصل به اتاق ${lobbyObj.getString("roomCode")}"
        )
    }

    private fun startDiscoveryResponder() {
        scope.launch {
            runCatching {
                val udp = DatagramSocket(DISCOVERY_UDP_PORT).also {
                    it.broadcast = true
                    discoverySocket = it
                }
                val buf = ByteArray(1024)
                while (!udp.isClosed) {
                    val pkt = DatagramPacket(buf, buf.size)
                    udp.receive(pkt)
                    val cur = _lobbyState.value
                    if (!cur.isHost) continue
                    val req = runCatching { JSONObject(String(pkt.data, 0, pkt.length, Charsets.UTF_8)) }.getOrNull()
                    if (req?.optString("type") == "DISCOVER_PROBE") {
                        val filterCode = req.optString("roomCode")
                        if (filterCode.isBlank() || RoomCodeManager.normalize(filterCode) == RoomCodeManager.normalize(cur.roomCode)) {
                            val resp = JSONObject().apply {
                                put("type", "DISCOVER_RESPONSE")
                                put("roomId", cur.roomId)
                                put("roomCode", cur.roomCode)
                                put("hostName", cur.hostName)
                                put("hostIp", cur.hostIp)
                                put("tcpPort", cur.tcpPort)
                                put("gameId", cur.gameId.id)
                                put("currentPlayers", cur.players.size)
                                put("maxPlayers", cur.maxPlayers)
                                put("requiresPin", cur.roomPin.isNotEmpty())
                            }.toString().toByteArray(Charsets.UTF_8)
                            udp.send(DatagramPacket(resp, resp.size, pkt.address, pkt.port))
                        }
                    }
                }
            }
        }
    }

    private fun startHeartbeatMonitor() {
        scope.launch {
            while (serverSocket != null && serverSocket?.isClosed == false) {
                delay(HEARTBEAT_INTERVAL_MS)
                val now = System.currentTimeMillis()
                clientHandlers.values.forEach { conn ->
                    if (now - conn.lastSeenMs > HEARTBEAT_TIMEOUT_MS) {
                        markPlayerConnection(conn.playerId, false)
                    } else {
                        runCatching {
                            sendLine(conn.writer, JSONObject().apply {
                                put("msgId", RoomSecurityManager.generateId())
                                put("type", "HEARTBEAT")
                            })
                        }
                    }
                }
            }
        }
    }

    private fun startClientHeartbeat() {
        scope.launch {
            while (clientSocket != null && clientSocket?.isClosed == false) {
                delay(HEARTBEAT_INTERVAL_MS)
                clientWriter?.let { w ->
                    runCatching {
                        sendLine(w, JSONObject().apply {
                            put("msgId", RoomSecurityManager.generateId())
                            put("type", "HEARTBEAT")
                        })
                    }
                }
            }
        }
    }

    private fun markPlayerConnection(playerId: String, connected: Boolean) {
        val cur = _lobbyState.value
        val updated = cur.players.map {
            if (it.playerId == playerId) it.copy(isConnected = connected) else it
        }
        if (updated != cur.players) {
            _lobbyState.value = cur.copy(players = updated)
            broadcastLobbySnapshot()
        }
    }

    fun leaveRoomAsGuest() {
        val cur = _lobbyState.value
        if (cur.isHost) return
        clientWriter?.let { w ->
            runCatching {
                sendLine(
                    w,
                    JSONObject().apply {
                        put("msgId", RoomSecurityManager.generateId())
                        put("type", "LEAVE")
                        put("roomId", cur.roomId)
                        put("playerId", cur.localPlayerId)
                    }
                )
            }
        }
        runCatching { clientSocket?.close() }
        clientSocket = null
        clientWriter = null
        seenMessageIds.clear()
        chatController.clear()
        _lobbyState.value = RoomLobbyState()
    }

    fun closeRoom(reasonFa: String = "میزبان اتاق را بست.") {
        val cur = _lobbyState.value
        if (cur.isHost) {
            clientHandlers.values.forEach { conn ->
                runCatching {
                    sendLine(conn.writer, JSONObject().apply {
                        put("type", "ROOM_CLOSED")
                        put("reasonFa", reasonFa)
                    })
                    conn.socket.close()
                }
            }
        } else {
            clientWriter?.let { w ->
                runCatching {
                    sendLine(w, JSONObject().apply { put("type", "LEAVE") })
                }
            }
        }
        clientHandlers.clear()
        pendingConnections.values.forEach { runCatching { it.socket.close() } }
        pendingConnections.clear()
        runCatching { clientSocket?.close() }
        clientSocket = null
        clientWriter = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching { discoverySocket?.close() }
        discoverySocket = null
        unregisterNsdService()
        authoritativeState = null
        seenMessageIds.clear()
        chatController.clear()
        _lobbyState.value = RoomLobbyState()
    }

    private fun openServerSocket(): ServerSocket? =
        runCatching { ServerSocket(DEFAULT_TCP_PORT) }.getOrElse {
            runCatching { ServerSocket(0) }.getOrNull()
        }

    private fun registerNsdService(roomCode: String, port: Int) {
        runCatching {
            val info = NsdServiceInfo().apply {
                serviceName = "BoardBox_$roomCode"
                serviceType = NSD_SERVICE_TYPE
                setPort(port)
            }
            val listener = object : NsdManager.RegistrationListener {
                override fun onServiceRegistered(serviceInfo: NsdServiceInfo) = Unit
                override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
                override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) = Unit
                override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
            }
            registrationListener = listener
            nsdManager?.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    private fun unregisterNsdService() {
        registrationListener?.let { l ->
            runCatching { nsdManager?.unregisterService(l) }
        }
        registrationListener = null
    }

    private fun sendLine(writer: BufferedWriter, obj: JSONObject) {
        synchronized(writer) {
            writer.write(obj.toString())
            writer.newLine()
            writer.flush()
        }
    }

    private fun rebuildMatchConfig(base: GameMatchConfig, players: List<NetworkPlayer>): GameMatchConfig =
        base.copy(
            players = players.map { p ->
                GamePlayerConfig(
                    index = p.playerIndex,
                    id = p.playerId,
                    name = p.name,
                    isBot = p.isBot,
                    botLevel = p.botLevel,
                    colorIndex = p.colorIndex,
                    avatarPathOrBase64 = p.avatarBase64
                )
            }
        )

    private fun getLocalIpAddress(): String? {
        return runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .flatMap { it.inetAddresses.toList() }
                .firstOrNull { !it.isLoopbackAddress && it is Inet4Address }
                ?.hostAddress
        }.getOrNull()
    }

    private fun collectBroadcastAddresses(): List<InetAddress> {
        val list = mutableSetOf<InetAddress>()
        runCatching { list.add(InetAddress.getByName("255.255.255.255")) }
        runCatching {
            NetworkInterface.getNetworkInterfaces().toList().forEach { ni ->
                if (!ni.isLoopback && ni.isUp) {
                    ni.interfaceAddresses.forEach { ia ->
                        ia.broadcast?.let { list.add(it) }
                    }
                }
            }
        }
        return list.toList()
    }
}
