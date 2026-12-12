package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.SoundCue
import com.example.audio.SoundEffectsEngine
import com.example.data.*
import com.example.data.saved.*
import com.example.engine.core.*
import com.example.engine.games.*
import com.example.network.*
import com.example.ui.theme.BoardThemeId
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class ActiveMatchUiState(
    val saveId: String,
    val gameId: GameId,
    val config: GameMatchConfig,
    val state: GameState,
    val elapsedMillis: Long = 0L,
    val isBotThinking: Boolean = false,
    val isNetworkMatch: Boolean = false,
    val localNetworkPlayerIndex: Int = 0,
    val bannerMessageFa: String? = null,
    val isPaused: Boolean = false,
    val isNetworkHost: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val rngSeed: Long = 0L,
    val lastSavedAtMillis: Long? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class BoardBoxViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsRepo = SettingsRepository(application)
    private val db = BoardBoxDatabase.getInstance(application)
    private val statsRepo = StatsAndSavesRepository(db.dao())

    private val savedGamesDir = File(application.filesDir, "boardbox_saves")
    val savedGamesRepository: SavedGameRepository = AtomicSavedGameRepository(savedGamesDir)
    private val saveGameUseCase = SaveGameUseCase(savedGamesRepository)
    private val loadGameUseCase = LoadGameUseCase(savedGamesRepository)
    private val deleteSavedGameUseCase = DeleteSavedGameUseCase(savedGamesRepository)
    private val listSavedGamesUseCase = ListSavedGamesUseCase(savedGamesRepository)

    val soundEngine = SoundEffectsEngine(application)
    val localNetwork = LocalMultiplayerNetwork(application)
    val wifiDirectManager = WifiDirectManager(application)

    val preferences: StateFlow<UserPreferences> = settingsRepo.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val matchHistory: StateFlow<List<MatchHistoryEntity>> = statsRepo.matchHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _savedGamesSortOrder = MutableStateFlow(SavedGameSortOrder.UPDATED_DESC)
    val savedGamesSortOrder: StateFlow<SavedGameSortOrder> = _savedGamesSortOrder.asStateFlow()

    val savedGames: StateFlow<List<SavedGameState>> = _savedGamesSortOrder
        .flatMapLatest { order -> listSavedGamesUseCase.observe(order) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lobbyState: StateFlow<RoomLobbyState> = localNetwork.lobbyState
    val discoveredRooms: StateFlow<List<DiscoveredRoom>> = localNetwork.discoveredRooms
    val wifiDirectState: StateFlow<WifiDirectState> = wifiDirectManager.state
    val chatMessages: StateFlow<List<ChatMessage>> = localNetwork.chatMessages
    val unreadChatCount: StateFlow<Int> = localNetwork.unreadChatCount

    private val _activeMatch = MutableStateFlow<ActiveMatchUiState?>(null)
    val activeMatch: StateFlow<ActiveMatchUiState?> = _activeMatch.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private var botJob: Job? = null
    private var timerJob: Job? = null
    private var loadSaveJob: Job? = null
    private var matchRecordedForCurrentGame = false

    init {
        viewModelScope.launch {
            preferences.collect { prefs ->
                soundEngine.soundEnabled = prefs.soundEnabled
                soundEngine.volume = prefs.soundVolume
                soundEngine.vibrationEnabled = prefs.vibrationEnabled
                soundEngine.activeTheme = prefs.selectedTheme
            }
        }
        viewModelScope.launch {
            localNetwork.remoteGameStateJson.collect { json ->
                handleIncomingRemoteState(json)
            }
        }
        viewModelScope.launch {
            localNetwork.networkErrors.collect { msg ->
                _toastMessage.emit(msg)
                soundEngine.play(SoundCue.ERROR)
            }
        }
    }

    // --- Settings & Profile ---
    fun setTheme(themeId: BoardThemeId) {
        soundEngine.play(SoundCue.CLICK)
        viewModelScope.launch { settingsRepo.setTheme(themeId) }
    }

    fun setPlayerName(name: String) {
        viewModelScope.launch { settingsRepo.setPlayerName(name) }
    }

    fun setDefaultBotLevel(level: Int) {
        viewModelScope.launch { settingsRepo.setDefaultBotLevel(level) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setSoundEnabled(enabled) }
    }

    fun setSoundVolume(vol: Float) {
        viewModelScope.launch { settingsRepo.setSoundVolume(vol) }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setVibrationEnabled(enabled) }
    }

    fun setReduceAnimations(reduce: Boolean) {
        viewModelScope.launch { settingsRepo.setReduceAnimations(reduce) }
    }

    fun setShareAvatar(share: Boolean) {
        viewModelScope.launch { settingsRepo.setShareAvatar(share) }
    }

    fun completeOnboarding() {
        viewModelScope.launch { settingsRepo.markOnboardingCompleted() }
    }

    fun updateGameOptions(gameId: GameId, config: GameOptionsConfig) {
        soundEngine.play(SoundCue.CLICK)
        viewModelScope.launch { settingsRepo.updateGameOptions(gameId, config) }
    }

    fun saveAvatarFromUri(uri: Uri) {
        viewModelScope.launch {
            val saved = settingsRepo.saveAvatarFromUri(uri)
            _toastMessage.emit(if (saved != null) "تصویر پروفایل ذخیره شد." else "خطا در ذخیره تصویر.")
        }
    }

    fun saveAvatarFromCameraFile(file: File) {
        viewModelScope.launch {
            val saved = settingsRepo.saveAvatarFile(file)
            _toastMessage.emit(if (saved != null) "سلفی شما با موفقیت ثبت شد." else "خطا در ثبت سلفی.")
        }
    }

    fun deleteAvatar() {
        viewModelScope.launch {
            settingsRepo.deleteAvatar()
            _toastMessage.emit("تصویر پروفایل حذف شد.")
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            statsRepo.clearAllHistory()
            _toastMessage.emit("تاریخچه مسابقات پاک شد.")
        }
    }

    fun setSavedGamesSortOrder(order: SavedGameSortOrder) {
        _savedGamesSortOrder.value = order
    }

    // --- Offline Match Lifecycle ---
    fun startNewLocalMatch(config: GameMatchConfig) {
        botJob?.cancel()
        timerJob?.cancel()
        matchRecordedForCurrentGame = false

        val seed = System.currentTimeMillis()
        val engine: GameEngine<GameState, GameAction> = GameRegistry.engine(config.gameId)
        val initial = engine.createInitialState(config, seed)
        val saveId = "save_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        _activeMatch.value = ActiveMatchUiState(
            saveId = saveId,
            gameId = config.gameId,
            config = config,
            state = initial,
            elapsedMillis = 0L,
            isNetworkMatch = false,
            isNetworkHost = true,
            createdAtMillis = seed,
            rngSeed = seed
        )
        soundEngine.play(SoundCue.TURN_CHANGE)
        startMatchLoop()
        scheduleBotIfNeeded()
    }

    fun resumeSavedGame(saved: SavedGameState) {
        botJob?.cancel()
        timerJob?.cancel()
        loadSaveJob?.cancel()
        matchRecordedForCurrentGame = false

        loadSaveJob = viewModelScope.launch {
            when (val res = loadGameUseCase(saved.saveId)) {
                is LoadGameResult.Success -> {
                    _activeMatch.value = ActiveMatchUiState(
                        saveId = res.saved.saveId,
                        gameId = res.gameState.gameId,
                        config = res.matchConfig,
                        state = res.gameState,
                        elapsedMillis = res.saved.elapsedMillis,
                        isNetworkMatch = false,
                        isNetworkHost = res.saved.isNetworkHost,
                        createdAtMillis = res.saved.createdAt,
                        rngSeed = res.saved.snapshot.rngSeed,
                        lastSavedAtMillis = res.saved.updatedAt
                    )
                    soundEngine.play(SoundCue.TURN_CHANGE)
                    startMatchLoop()
                    scheduleBotIfNeeded()
                }
                is LoadGameResult.Failure -> {
                    _toastMessage.emit(res.reasonFa)
                    soundEngine.play(SoundCue.ERROR)
                }
            }
        }
    }

    fun deleteSavedGame(saveId: String) {
        viewModelScope.launch {
            val ok = deleteSavedGameUseCase.deleteOne(saveId)
            if (ok) _toastMessage.emit("بازی ذخیره‌شده حذف شد.")
        }
    }

    fun deleteSelectedSavedGames(saveIds: Set<String>) {
        if (saveIds.isEmpty()) return
        viewModelScope.launch {
            val count = deleteSavedGameUseCase.deleteSelected(saveIds)
            _toastMessage.emit("$count بازی ذخیره‌شده حذف شد.")
        }
    }

    fun deleteAllSavedGames() {
        viewModelScope.launch {
            deleteSavedGameUseCase.deleteAll()
            _toastMessage.emit("تمام بازی‌های ذخیره‌شده پاک شدند.")
        }
    }

    fun setMatchPaused(paused: Boolean) {
        val cur = _activeMatch.value ?: return
        if (cur.isPaused != paused) {
            _activeMatch.value = cur.copy(isPaused = paused)
        }
    }

    fun togglePauseMatch() {
        val cur = _activeMatch.value ?: return
        _activeMatch.value = cur.copy(isPaused = !cur.isPaused)
    }

    /**
     * Explicit mid-game save WITHOUT exiting the match (Section 9.1 / 9.2).
     */
    fun saveCurrentMatchNow() {
        val match = _activeMatch.value ?: return
        if (match.isNetworkMatch && !match.isNetworkHost) {
            viewModelScope.launch { _toastMessage.emit("فقط میزبان می‌تواند بازی شبکه را ذخیره کند.") }
            return
        }
        viewModelScope.launch {
            val snapshot = SavedGameMetadataFactory.buildSnapshot(
                saveId = match.saveId,
                config = match.config,
                state = match.state,
                elapsedMillis = match.elapsedMillis,
                isNetworkMatch = match.isNetworkMatch,
                isNetworkHost = match.isNetworkHost,
                createdAt = match.createdAtMillis,
                updatedAt = System.currentTimeMillis(),
                rngSeed = match.rngSeed
            )
            when (val res = saveGameUseCase(snapshot)) {
                is StorageWriteResult.Success -> {
                    _activeMatch.value = _activeMatch.value?.copy(
                        lastSavedAtMillis = res.saved.updatedAt,
                        isPaused = false
                    )
                    soundEngine.play(SoundCue.CLICK)
                    _toastMessage.emit("بازی ذخیره شد")
                }
                is StorageWriteResult.Failure -> {
                    soundEngine.play(SoundCue.ERROR)
                    _toastMessage.emit(res.reasonFa)
                }
            }
        }
    }

    /**
     * Explicit Save & Exit (Section 9.1 / 10).
     */
    fun saveAndExitMatch() {
        botJob?.cancel()
        timerJob?.cancel()
        val cur = _activeMatch.value
        _activeMatch.value = null
        if (cur == null) return

        if (cur.isNetworkMatch && !cur.isNetworkHost) {
            localNetwork.leaveRoomAsGuest()
            return
        }

        if (cur.state.status == MatchStatus.FINISHED) {
            if (cur.isNetworkMatch) localNetwork.closeRoom("مسابقه پایان یافت.")
            return
        }

        viewModelScope.launch {
            val snapshot = SavedGameMetadataFactory.buildSnapshot(
                saveId = cur.saveId,
                config = cur.config,
                state = cur.state,
                elapsedMillis = cur.elapsedMillis,
                isNetworkMatch = cur.isNetworkMatch,
                isNetworkHost = cur.isNetworkHost,
                createdAt = cur.createdAtMillis,
                updatedAt = System.currentTimeMillis(),
                rngSeed = cur.rngSeed
            )
            when (val res = saveGameUseCase(snapshot)) {
                is StorageWriteResult.Success -> {
                    _toastMessage.emit("بازی ذخیره شد")
                    if (cur.isNetworkMatch) {
                        localNetwork.closeRoom("میزبان بازی را ذخیره کرد و نشست پایان یافت.")
                    }
                }
                is StorageWriteResult.Failure -> {
                    _toastMessage.emit(res.reasonFa)
                    if (cur.isNetworkMatch) {
                        localNetwork.closeRoom("میزبان نشست را پایان داد.")
                    }
                }
            }
        }
    }

    /**
     * Explicit Exit Without Save: discards unsaved changes, creates ZERO new saves,
     * and keeps any older saved snapshot with this saveId untouched on disk (Section 9.1 / 9.5).
     */
    fun exitMatchWithoutSaving() {
        botJob?.cancel()
        timerJob?.cancel()
        val cur = _activeMatch.value
        _activeMatch.value = null
        if (cur?.isNetworkMatch == true) {
            if (cur.isNetworkHost) {
                localNetwork.closeRoom("میزبان بدون ذخیره از مسابقه خارج شد و اتاق بسته شد.")
            } else {
                localNetwork.leaveRoomAsGuest()
            }
        }
    }

    fun exitMatch(saveIfUnfinished: Boolean = false) {
        if (saveIfUnfinished) saveAndExitMatch() else exitMatchWithoutSaving()
    }

    fun reconnectNetworkRoom() {
        localNetwork.reconnectLastSession()
    }

    fun dispatchPlayerAction(action: GameAction) {
        val match = _activeMatch.value ?: return
        if (match.isPaused || match.state.status == MatchStatus.FINISHED) return

        // Network Client forwards action to Host
        if (match.isNetworkMatch && !lobbyState.value.isHost) {
            if (action.playerIndex != match.localNetworkPlayerIndex) {
                viewModelScope.launch { _toastMessage.emit("این نوبت متعلق به شما نیست.") }
                return
            }
            localNetwork.clientSendAction(action)
            soundEngine.play(SoundCue.CLICK)
            return
        }

        val engine: GameEngine<GameState, GameAction> = GameRegistry.engine(match.gameId)
        val validation = engine.rules.validate(match.state, action)
        if (validation is ActionValidation.Invalid) {
            soundEngine.play(SoundCue.ERROR)
            viewModelScope.launch { _toastMessage.emit(validation.reasonFa) }
            return
        }

        val nextState = engine.applyAction(match.state, action)
        playAudioForAction(action, match.state, nextState)
        updateMatchState(nextState)
    }

    fun dispatchUndo() {
        val match = _activeMatch.value ?: return
        if (match.isPaused || match.isNetworkMatch) return
        val state = match.state
        when (state) {
            is LightConnectState -> {
                if (state.historyStack.isNotEmpty() && !state.levelCompleted) {
                    dispatchPlayerAction(LightConnectAction.Undo(0))
                }
            }
            is CheckersState -> {
                if (state.undoStack.isNotEmpty()) {
                    var next = GameRegistry.checkersEngine.applyAction(
                        state,
                        CheckersAction(state.currentPlayerIndex, 0, 0, isUndo = true)
                    )
                    val hasBot = next.players.any { it.isBot }
                    if (hasBot && next.players.getOrNull(next.currentPlayerIndex)?.isBot == true && next.undoStack.isNotEmpty()) {
                        next = GameRegistry.checkersEngine.applyAction(
                            next,
                            CheckersAction(next.currentPlayerIndex, 0, 0, isUndo = true)
                        )
                    }
                    botJob?.cancel()
                    soundEngine.play(SoundCue.CLICK)
                    updateMatchState(next)
                }
            }
            is ChessState -> {
                if (state.undoStack.isNotEmpty()) {
                    var next = GameRegistry.chessEngine.applyAction(
                        state,
                        ChessAction(state.currentPlayerIndex, 0, 0, isUndo = true)
                    )
                    val hasBot = next.players.any { it.isBot }
                    if (hasBot && next.players.getOrNull(next.currentPlayerIndex)?.isBot == true && next.undoStack.isNotEmpty()) {
                        next = GameRegistry.chessEngine.applyAction(
                            next,
                            ChessAction(next.currentPlayerIndex, 0, 0, isUndo = true)
                        )
                    }
                    botJob?.cancel()
                    soundEngine.play(SoundCue.CLICK)
                    updateMatchState(next)
                }
            }
        }
    }

    fun launchLightConnectLevel(level: Int) {
        val clamped = level.coerceIn(1, LightConnectLevels.levels.size)
        val cur = _activeMatch.value
        val best = preferences.value.lightConnectBestMoves[clamped]
        val players = cur?.config?.players ?: listOf(GamePlayerConfig(0, "p0", preferences.value.playerName))
        val newCfg = GameMatchConfig(
            gameId = GameId.LIGHT_CONNECT,
            players = players,
            lightConnectLevel = clamped,
            bestMovesForLevel = best
        )
        startNewLocalMatch(newCfg)
    }

    private fun updateMatchState(nextState: GameState) {
        val cur = _activeMatch.value ?: return
        val updated = cur.copy(state = nextState, isBotThinking = false, bannerMessageFa = null)
        _activeMatch.value = updated

        if (cur.isNetworkMatch && lobbyState.value.isHost) {
            localNetwork.hostUpdateAndBroadcastState(nextState)
        }

        if (nextState is LightConnectState && nextState.levelCompleted) {
            viewModelScope.launch {
                settingsRepo.recordLightConnectResult(nextState.levelNumber, nextState.moveCount)
            }
        }

        if (nextState.status == MatchStatus.FINISHED) {
            timerJob?.cancel()
            soundEngine.play(SoundCue.WIN)
            if (!matchRecordedForCurrentGame) {
                matchRecordedForCurrentGame = true
                recordFinishedMatch(updated)
            }
        } else {
            // Section 9.5: Automatic per-move saving is strictly DISABLED.
            // Saves occur ONLY when the user taps "ذخیره بازی" or "ذخیره بازی و خروج".
            scheduleBotIfNeeded()
        }
    }

    private fun scheduleBotIfNeeded() {
        botJob?.cancel()
        val match = _activeMatch.value ?: return
        if (match.state.status != MatchStatus.IN_PROGRESS || match.isPaused) return
        if (match.isNetworkMatch && !lobbyState.value.isHost) return

        val state = match.state
        if (state is MemoryMatchState && (state.peekPhase || state.flippedIndices.size == 2)) {
            if (state.flippedIndices.size == 2) {
                val versionAtSchedule = state.stateVersion
                botJob = viewModelScope.launch {
                    delay(950)
                    val latest = _activeMatch.value ?: return@launch
                    if (!latest.isPaused && latest.state.stateVersion == versionAtSchedule) {
                        dispatchPlayerAction(MemoryMatchAction.ResolveMismatch(latest.state.currentPlayerIndex))
                    }
                }
            }
            return
        }

        val currentPlayer = state.players.getOrNull(state.currentPlayerIndex) ?: return
        if (!currentPlayer.isBot) return

        val bot = GameRegistry.bot<GameState, GameAction>(match.gameId) ?: return
        _activeMatch.update { cur ->
            if (cur != null && cur.state.stateVersion == state.stateVersion) cur.copy(isBotThinking = true) else cur
        }

        botJob = viewModelScope.launch {
            val thinkingDelay = when {
                match.gameId == GameId.SNAKES_AND_LADDERS || match.gameId == GameId.LUDO -> 650L
                currentPlayer.botLevel <= 3 -> 400L
                else -> 520L
            }
            delay(thinkingDelay)
            val chosen = withContext(Dispatchers.Default) {
                bot.chooseAction(state, currentPlayer.index, currentPlayer.botLevel)
            }
            val latest = _activeMatch.value ?: return@launch
            if (latest.isPaused || latest.state.stateVersion != state.stateVersion || latest.state.status != MatchStatus.IN_PROGRESS) {
                return@launch
            }
            if (chosen != null) {
                val engine: GameEngine<GameState, GameAction> = GameRegistry.engine(latest.gameId)
                if (engine.rules.validate(latest.state, chosen) is ActionValidation.Valid) {
                    val next = engine.applyAction(latest.state, chosen)
                    playAudioForAction(chosen, latest.state, next)
                    updateMatchState(next)
                } else {
                    _activeMatch.update { cur -> cur?.copy(isBotThinking = false) }
                }
            } else {
                _activeMatch.update { cur -> cur?.copy(isBotThinking = false) }
            }
        }
    }

    private fun startMatchLoop() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                var finishedByTimeout: ActiveMatchUiState? = null
                _activeMatch.update { cur ->
                    if (cur == null || cur.isPaused || cur.state.status != MatchStatus.IN_PROGRESS) {
                        cur
                    } else {
                        var nextState = cur.state
                        if (nextState is ChessState && nextState.clockEnabled && (!cur.isNetworkMatch || lobbyState.value.isHost)) {
                            val isWhite = nextState.currentPlayerIndex == 0
                            val nextW = if (isWhite) (nextState.whiteTimeMillis - 1000L).coerceAtLeast(0L) else nextState.whiteTimeMillis
                            val nextB = if (!isWhite) (nextState.blackTimeMillis - 1000L).coerceAtLeast(0L) else nextState.blackTimeMillis
                            nextState = nextState.copy(whiteTimeMillis = nextW, blackTimeMillis = nextB)
                            if ((isWhite && nextW == 0L) || (!isWhite && nextB == 0L)) {
                                nextState = GameRegistry.chessEngine.applyAction(
                                    nextState,
                                    ChessAction(nextState.currentPlayerIndex, 0, 0, timeoutFlag = true)
                                )
                            }
                        }
                        val nextMatch = cur.copy(
                            state = nextState,
                            elapsedMillis = cur.elapsedMillis + 1000L
                        )
                        if (nextState.status == MatchStatus.FINISHED) {
                            finishedByTimeout = nextMatch
                        }
                        nextMatch
                    }
                }
                val finished = finishedByTimeout
                if (finished != null) {
                    if (finished.isNetworkMatch && lobbyState.value.isHost) {
                        localNetwork.hostUpdateAndBroadcastState(finished.state)
                    }
                    soundEngine.play(SoundCue.WIN)
                    if (!matchRecordedForCurrentGame) {
                        matchRecordedForCurrentGame = true
                        recordFinishedMatch(finished)
                    }
                    break
                }
                if (_activeMatch.value == null) break
            }
        }
    }

    private fun recordFinishedMatch(match: ActiveMatchUiState) {
        val result = match.state.result ?: return
        val winnerName = if (result.isDraw) "مساوی"
        else result.winnerIndices.joinToString("، ") { match.state.players[it].name }

        val firstHuman = match.state.players.firstOrNull { !it.isBot }
        val humanWon = firstHuman != null && firstHuman.index in result.winnerIndices
        val humanScore = if (firstHuman != null) result.scores[firstHuman.index] ?: 0 else 0
        val maxBotLvl = match.state.players.filter { it.isBot }.maxOfOrNull { it.botLevel } ?: 0
        val modeLabel = when {
            match.isNetworkMatch -> "چندنفره شبکه محلی"
            match.state.players.any { it.isBot } -> "تک‌نفره با بات"
            match.state.players.size == 1 -> "معمای تک‌نفره"
            else -> "چندنفره آفلاین"
        }

        viewModelScope.launch {
            deleteSavedGameUseCase.deleteOne(match.saveId)
            statsRepo.recordMatch(
                MatchHistoryEntity(
                    gameId = match.gameId.id,
                    modeLabelFa = modeLabel,
                    playersSummaryFa = match.state.players.joinToString(" در برابر ") { it.name },
                    winnerName = winnerName,
                    isLocalHumanWin = humanWon,
                    isDraw = result.isDraw,
                    score = humanScore,
                    durationMillis = match.elapsedMillis,
                    botLevel = maxBotLvl
                )
            )
        }
    }

    // --- Local Multiplayer Room Actions ---
    suspend fun createNetworkRoom(
        gameId: GameId,
        themeId: BoardThemeId,
        maxPlayers: Int,
        botCount: Int,
        botDifficulty: Int,
        customCode: String?,
        roomPin: String,
        baseConfig: GameMatchConfig,
        transport: ConnectionTransport
    ): RoomCodeValidation {
        val prefs = preferences.value
        val avatarB64 = withContext(Dispatchers.IO) {
            if (prefs.shareAvatarInMultiplayer) {
                settingsRepo.getCompressedAvatarBase64(prefs.avatarPath)
            } else null
        }
        val validation = localNetwork.createRoom(
            hostName = prefs.playerName,
            hostAvatarBase64 = avatarB64,
            gameId = gameId,
            themeId = themeId,
            maxPlayers = maxPlayers,
            botCount = botCount,
            botDifficulty = botDifficulty,
            customCodeOrNull = customCode,
            roomPin = roomPin,
            matchConfig = baseConfig,
            transport = transport
        )
        if (validation is RoomCodeValidation.Valid) {
            soundEngine.play(SoundCue.TURN_CHANGE)
        }
        return validation
    }

    fun joinNetworkRoom(code: String, pin: String, manualIp: String? = null) {
        val prefs = preferences.value
        viewModelScope.launch {
            val avatarB64 = if (prefs.shareAvatarInMultiplayer) {
                settingsRepo.getCompressedAvatarBase64(prefs.avatarPath)
            } else null
            localNetwork.joinRoomByCode(
                rawCode = code,
                playerName = prefs.playerName,
                avatarBase64 = avatarB64,
                pin = pin,
                manualHostIp = manualIp
            )
        }
    }

    fun sendChatMessage(rawText: String, type: ChatMessageType = ChatMessageType.TEXT): ChatSendValidation {
        val result = localNetwork.sendChatMessage(rawText, type)
        if (result is ChatSendValidation.Valid) {
            soundEngine.play(SoundCue.CLICK)
        }
        return result
    }

    fun setChatPanelOpen(open: Boolean) {
        localNetwork.chatController.setPanelOpen(open)
    }

    fun hostKickPlayer(playerId: String) {
        localNetwork.hostKickPlayer(playerId)
    }

    fun startNetworkMatchFromLobby() {
        val lobby = lobbyState.value
        if (!lobby.isHost) return
        val seed = System.currentTimeMillis()
        val engine: GameEngine<GameState, GameAction> = GameRegistry.engine(lobby.gameId)
        val initial = engine.createInitialState(lobby.matchConfig, seed)
        matchRecordedForCurrentGame = false
        _activeMatch.value = ActiveMatchUiState(
            saveId = "save_${UUID.randomUUID().toString().replace("-", "").take(16)}",
            gameId = lobby.gameId,
            config = lobby.matchConfig,
            state = initial,
            isNetworkMatch = true,
            localNetworkPlayerIndex = lobby.localPlayerIndex,
            isNetworkHost = true,
            createdAtMillis = seed,
            rngSeed = seed
        )
        localNetwork.hostStartMatch(initial)
        startMatchLoop()
        scheduleBotIfNeeded()
    }

    private fun handleIncomingRemoteState(json: JSONObject) {
        val lobby = lobbyState.value
        val gameId = GameId.fromId(json.getString("gameId"))
        val engine: GameEngine<GameState, GameAction> = GameRegistry.engine(gameId)
        val state = engine.stateFromJson(json)

        val cur = _activeMatch.value
        if (cur == null || cur.gameId != gameId || !cur.isNetworkMatch) {
            matchRecordedForCurrentGame = false
            _activeMatch.value = ActiveMatchUiState(
                saveId = "save_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                gameId = gameId,
                config = lobby.matchConfig,
                state = state,
                isNetworkMatch = true,
                localNetworkPlayerIndex = lobby.localPlayerIndex,
                isNetworkHost = lobby.isHost
            )
            startMatchLoop()
        } else {
            _activeMatch.value = cur.copy(state = state, isBotThinking = false)
            if (state.status == MatchStatus.FINISHED && !matchRecordedForCurrentGame) {
                matchRecordedForCurrentGame = true
                soundEngine.play(SoundCue.WIN)
                recordFinishedMatch(_activeMatch.value!!)
            } else {
                soundEngine.play(SoundCue.MOVE)
            }
        }
    }

    private fun playAudioForAction(action: GameAction, prev: GameState, next: GameState) {
        when (action) {
            is LudoAction.RollDice, is SnakesAndLaddersAction -> soundEngine.play(SoundCue.DICE_ROLL)
            is LudoAction.MoveToken -> {
                val captured = prev is LudoState && next is LudoState && prev.tokens.indices.any { p ->
                    p != action.playerIndex && prev.tokens[p].count { it == -1 } < next.tokens[p].count { it == -1 }
                }
                soundEngine.play(if (captured) SoundCue.CAPTURE else SoundCue.MOVE)
            }
            is ChessAction -> {
                val cap = next is ChessState && next.moveHistory.lastOrNull()?.notation?.contains("x") == true
                soundEngine.play(if (cap) SoundCue.CAPTURE else SoundCue.MOVE)
            }
            is CheckersAction -> soundEngine.play(if (action.isCapture) SoundCue.CAPTURE else SoundCue.MOVE)
            is DotsAndBoxesAction -> {
                val scored = prev is DotsAndBoxesState && next is DotsAndBoxesState && next.scores.sum() > prev.scores.sum()
                soundEngine.play(if (scored) SoundCue.CAPTURE else SoundCue.MOVE)
            }
            else -> soundEngine.play(SoundCue.MOVE)
        }
    }

    override fun onCleared() {
        super.onCleared()
        localNetwork.closeRoom()
        wifiDirectManager.shutdown()
    }
}
