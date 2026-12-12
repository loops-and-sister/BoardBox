package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameOptionsConfig
import com.example.engine.core.*
import com.example.engine.games.*
import com.example.network.ChatMessage
import com.example.network.ChatMessageType
import com.example.network.ChatSendValidation
import com.example.network.NetworkConnectionStatus
import com.example.ui.boards.*
import com.example.ui.components.*
import com.example.ui.motion.AnimatedTurnPulse
import com.example.ui.motion.CelebrationConfettiOverlay
import com.example.ui.theme.LocalBoardBoxTokens
import com.example.ui.theme.NunitoFontFamily
import com.example.ui.viewmodel.ActiveMatchUiState

@Composable
fun GameArenaScreen(
    match: ActiveMatchUiState,
    options: GameOptionsConfig = GameOptionsConfig(),
    chatMessages: List<ChatMessage> = emptyList(),
    unreadChatCount: Int = 0,
    localNetworkPlayerId: String = "",
    networkStatus: NetworkConnectionStatus = NetworkConnectionStatus.CONNECTED,
    networkStatusMessageFa: String = "",
    onSendChatMessage: (String, ChatMessageType) -> ChatSendValidation = { _, _ ->
        ChatSendValidation.Rejected("چت فقط در اتاق چندنفره محلی فعال است.")
    },
    onSetChatOpen: (Boolean) -> Unit = {},
    onAction: (GameAction) -> Unit,
    onUndo: () -> Unit = {},
    onSelectLightConnectLevel: (Int) -> Unit = {},
    onTogglePause: () -> Unit,
    onSetPaused: ((Boolean) -> Unit)? = null,
    onSaveMatchOnly: () -> Unit = {},
    onSaveAndExitMatch: () -> Unit = {},
    onExitWithoutSaving: () -> Unit = {},
    onReconnectNetwork: () -> Unit = {},
    onRestartMatch: () -> Unit,
    onOpenTutorial: (GameId) -> Unit,
    onOpenGameOptions: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onExitMatch: () -> Unit
) {
    val def = GameRegistry.definition(match.gameId)
    val state = match.state
    val tokens = LocalBoardBoxTokens.current
    var localPauseMenuOpen by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var showGuestLeaveConfirm by remember { mutableStateOf(false) }
    var showChatSheet by remember { mutableStateOf(false) }

    val isPauseMenuVisible = match.isPaused || localPauseMenuOpen
    val openPauseMenu: () -> Unit = {
        localPauseMenuOpen = true
        onSetPaused?.invoke(true)
    }
    val closePauseMenu: () -> Unit = {
        localPauseMenuOpen = false
        if (onSetPaused != null) {
            onSetPaused.invoke(false)
        } else if (match.isPaused) {
            onTogglePause()
        }
    }
    val triggerDiscardExit: () -> Unit = {
        localPauseMenuOpen = false
        showDiscardConfirm = false
        onExitWithoutSaving()
        onExitMatch()
    }

    LaunchedEffect(showChatSheet) {
        onSetChatOpen(showChatSheet)
    }

    BackHandler {
        when {
            showDiscardConfirm -> showDiscardConfirm = false
            showGuestLeaveConfirm -> showGuestLeaveConfirm = false
            showChatSheet -> showChatSheet = false
            isPauseMenuVisible -> closePauseMenu()
            state.status == MatchStatus.FINISHED -> {
                onExitWithoutSaving()
                onExitMatch()
            }
            else -> openPauseMenu()
        }
    }

    val currentPlayer = state.players.getOrNull(state.currentPlayerIndex)
    val isLocalTurnAllowed = when {
        state.status != MatchStatus.IN_PROGRESS || match.isPaused -> false
        match.isNetworkMatch -> {
            if (state.gameId == GameId.ROCK_PAPER_SCISSORS) true
            else state.currentPlayerIndex == match.localNetworkPlayerIndex
        }
        currentPlayer?.isBot == true -> false
        else -> true
    }

    BoardBoxBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .testTag("game_arena_root")
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                val isLandscape = maxWidth > maxHeight * 1.15f
                if (isLandscape) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.36f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CompactArenaHeader(
                                titleFa = def.titleFa,
                                moveCount = state.moveCount,
                                elapsedMillis = match.elapsedMillis,
                                isPaused = isPauseMenuVisible,
                                onBack = {
                                    if (state.status == MatchStatus.FINISHED) {
                                        onExitWithoutSaving()
                                        onExitMatch()
                                    } else {
                                        openPauseMenu()
                                    }
                                },
                                onTutorial = { onOpenTutorial(match.gameId) },
                                onGameOptions = onOpenGameOptions,
                                onTogglePause = {
                                    if (onSetPaused != null) openPauseMenu()
                                    else {
                                        localPauseMenuOpen = !localPauseMenuOpen
                                        onTogglePause()
                                    }
                                },
                                onSettings = onOpenSettings
                            )
                            if (options.showMatchStatusBar && state !is LightConnectState) {
                                ArenaPlayersStrip(
                                    state = state,
                                    isBotThinking = match.isBotThinking,
                                    isLandscape = true
                                )
                            }
                            if (state.status == MatchStatus.FINISHED && state.result != null) {
                                ArenaResultCard(
                                    reasonFa = state.result!!.reasonFa,
                                    isNetworkMatch = match.isNetworkMatch,
                                    onRestartMatch = onRestartMatch,
                                    onExitMatch = onExitMatch
                                )
                            }
                            if (match.isNetworkMatch) {
                                InlineArenaChatBar(
                                    unreadCount = unreadChatCount,
                                    onSendText = { txt -> onSendChatMessage(txt, ChatMessageType.TEXT) },
                                    onExpandSheet = { showChatSheet = true }
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(0.64f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            ActiveGameBoardHost(
                                state = state,
                                isLocalTurnAllowed = isLocalTurnAllowed,
                                localNetworkPlayerIndex = match.localNetworkPlayerIndex,
                                isNetworkMatch = match.isNetworkMatch,
                                options = options,
                                onUndo = onUndo,
                                onSelectLightConnectLevel = onSelectLightConnectLevel,
                                onAction = onAction,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CompactArenaHeader(
                            titleFa = def.titleFa,
                            moveCount = state.moveCount,
                            elapsedMillis = match.elapsedMillis,
                            isPaused = isPauseMenuVisible,
                            onBack = {
                                if (state.status == MatchStatus.FINISHED) {
                                    onExitWithoutSaving()
                                    onExitMatch()
                                } else {
                                    openPauseMenu()
                                }
                            },
                            onTutorial = { onOpenTutorial(match.gameId) },
                            onGameOptions = onOpenGameOptions,
                            onTogglePause = {
                                if (onSetPaused != null) openPauseMenu()
                                else {
                                    localPauseMenuOpen = !localPauseMenuOpen
                                    onTogglePause()
                                }
                            },
                            onSettings = onOpenSettings
                        )

                        if (match.isNetworkMatch && networkStatus == NetworkConnectionStatus.HOST_DISCONNECTED) {
                            NetworkDisconnectBanner(
                                messageFa = networkStatusMessageFa.ifBlank { "ارتباط با میزبان قطع شد." },
                                isGuest = !match.isNetworkHost,
                                onReconnect = onReconnectNetwork,
                                onLeave = triggerDiscardExit,
                                modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp)
                            )
                        }

                        if (options.showMatchStatusBar && state !is LightConnectState) {
                            ArenaPlayersStrip(
                                state = state,
                                isBotThinking = match.isBotThinking,
                                isLandscape = false
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(horizontal = 2.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 560.dp)
                                    .verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ActiveGameBoardHost(
                                    state = state,
                                    isLocalTurnAllowed = isLocalTurnAllowed,
                                    localNetworkPlayerIndex = match.localNetworkPlayerIndex,
                                    isNetworkMatch = match.isNetworkMatch,
                                    options = options,
                                    onUndo = onUndo,
                                    onSelectLightConnectLevel = onSelectLightConnectLevel,
                                    onAction = onAction,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                if (state.status == MatchStatus.FINISHED && state.result != null) {
                                    ArenaResultCard(
                                        reasonFa = state.result!!.reasonFa,
                                        isNetworkMatch = match.isNetworkMatch,
                                        onRestartMatch = onRestartMatch,
                                        onExitMatch = onExitMatch
                                    )
                                }
                            }
                        }

                        // Inline bottom chat bar for multiplayer rooms
                        if (match.isNetworkMatch) {
                            InlineArenaChatBar(
                                unreadCount = unreadChatCount,
                                onSendText = { txt -> onSendChatMessage(txt, ChatMessageType.TEXT) },
                                onExpandSheet = { showChatSheet = true },
                                modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp)
                            )
                        }
                    }
                }
            }

            // Celebration Confetti Overlay on decisive win
            CelebrationConfettiOverlay(
                visible = state.status == MatchStatus.FINISHED && state.result?.isDraw == false,
                colors = tokens.playerColors
            )
        }
    }

    if (showChatSheet && match.isNetworkMatch) {
        LocalChatBottomSheet(
            messages = chatMessages,
            localPlayerId = localNetworkPlayerId,
            onSendMessage = onSendChatMessage,
            onDismiss = { showChatSheet = false }
        )
    }

    if (isPauseMenuVisible) {
        val isGuestInNetwork = match.isNetworkMatch && !match.isNetworkHost
        AlertDialog(
            onDismissRequest = closePauseMenu,
            modifier = Modifier.testTag("pause_menu_dialog"),
            title = {
                Text(
                    text = "توقف بازی • ${def.titleFa}",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = when {
                            isGuestInNetwork -> "شما به‌عنوان مهمان در اتاق شبکه حضور دارید. با ترک مسابقه، اتاق برای میزبان و بقیه باز می‌ماند."
                            match.isNetworkMatch -> "به‌عنوان میزبان می‌توانید مسابقه را ادامه دهید یا نشست را ذخیره کرده و پایان دهید."
                            else -> "بازی متوقف شده است. فقط با زدن گزینه ذخیره، وضعیت فعلی روی دستگاه نگهداری می‌شود."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    BoardBox3DButton(
                        onClick = closePauseMenu,
                        modifier = Modifier.fillMaxWidth().testTag("pause_continue_btn")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ادامه بازی")
                    }

                    if (!isGuestInNetwork) {
                        BoardBox3DTonalButton(
                            onClick = {
                                onSaveMatchOnly()
                                localPauseMenuOpen = false
                            },
                            modifier = Modifier.fillMaxWidth().testTag("pause_save_btn")
                        ) {
                            Icon(Icons.Default.BookmarkAdded, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ذخیره بازی")
                        }

                        BoardBox3DOutlinedButton(
                            onClick = {
                                localPauseMenuOpen = false
                                onSaveAndExitMatch()
                                onExitMatch()
                            },
                            modifier = Modifier.fillMaxWidth().testTag("pause_save_exit_btn")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ذخیره بازی و خروج")
                        }

                        BoardBox3DOutlinedButton(
                            onClick = { showDiscardConfirm = true },
                            contentColor = MaterialTheme.colorScheme.error,
                            borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth().testTag("pause_exit_no_save_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("خروج بدون ذخیره")
                        }
                    } else {
                        BoardBox3DOutlinedButton(
                            onClick = { showGuestLeaveConfirm = true },
                            contentColor = MaterialTheme.colorScheme.error,
                            borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth().testTag("pause_leave_match_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ترک مسابقه")
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            modifier = Modifier.testTag("discard_confirm_dialog"),
            title = { Text("خروج بدون ذخیره") },
            text = { Text("تغییرات ذخیره‌نشده این بازی از بین خواهند رفت. آیا مطمئن هستید؟") },
            confirmButton = {
                BoardBox3DButton(
                    onClick = triggerDiscardExit,
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                    modifier = Modifier.testTag("confirm_exit_without_save_btn")
                ) {
                    Text("خروج بدون ذخیره")
                }
            },
            dismissButton = {
                BoardBox3DOutlinedButton(
                    onClick = { showDiscardConfirm = false },
                    modifier = Modifier.testTag("confirm_stay_in_game_btn")
                ) {
                    Text("بازگشت به بازی")
                }
            }
        )
    }

    if (showGuestLeaveConfirm) {
        AlertDialog(
            onDismissRequest = { showGuestLeaveConfirm = false },
            modifier = Modifier.testTag("guest_leave_confirm_dialog"),
            title = { Text("ترک مسابقه") },
            text = { Text("آیا از ترک این مسابقه مطمئن هستید؟") },
            confirmButton = {
                BoardBox3DButton(
                    onClick = {
                        showGuestLeaveConfirm = false
                        triggerDiscardExit()
                    },
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                    modifier = Modifier.testTag("confirm_leave_match_btn")
                ) {
                    Text("ترک مسابقه")
                }
            },
            dismissButton = {
                BoardBox3DOutlinedButton(onClick = { showGuestLeaveConfirm = false }) {
                    Text("بازگشت به بازی")
                }
            }
        )
    }
}

@Composable
private fun NetworkDisconnectBanner(
    messageFa: String,
    isGuest: Boolean,
    onReconnect: () -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
        modifier = modifier.testTag("arena_disconnect_banner")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = messageFa,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isGuest) {
                    BoardBox3DButton(
                        onClick = onReconnect,
                        modifier = Modifier.weight(1f).testTag("arena_reconnect_btn")
                    ) {
                        Text("تلاش برای اتصال مجدد")
                    }
                }
                BoardBox3DOutlinedButton(
                    onClick = onLeave,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("بازگشت به خانه")
                }
            }
        }
    }
}

@Composable
private fun CompactArenaHeader(
    titleFa: String,
    moveCount: Int,
    elapsedMillis: Long,
    isPaused: Boolean,
    onBack: () -> Unit,
    onTutorial: () -> Unit,
    onGameOptions: () -> Unit,
    onTogglePause: () -> Unit,
    onSettings: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            BoardBox3DIconButton(
                onClick = onBack,
                contentDescription = "بازگشت",
                size = 48.dp,
                modifier = Modifier.testTag("nav_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت")
            }
            Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(
                    text = titleFa,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "حرکت $moveCount •",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    LtrText(
                        text = formatDurationFa(elapsedMillis),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = NunitoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            BoardBox3DIconButton(
                onClick = onGameOptions,
                contentDescription = "تنظیمات بازی",
                size = 48.dp,
                modifier = Modifier.testTag("arena_game_options_btn")
            ) {
                Icon(Icons.Default.Tune, contentDescription = "تنظیمات بازی", modifier = Modifier.size(20.dp))
            }
            BoardBox3DIconButton(
                onClick = onTutorial,
                contentDescription = "آموزش",
                size = 48.dp
            ) {
                Icon(Icons.Default.HelpOutline, contentDescription = "آموزش", modifier = Modifier.size(20.dp))
            }
            BoardBox3DIconButton(
                onClick = onTogglePause,
                contentDescription = "توقف / منوی بازی",
                size = 48.dp,
                containerColor = if (isPaused) MaterialTheme.colorScheme.primaryContainer else LocalBoardBoxTokens.current.cardGradientStart,
                contentColor = if (isPaused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("arena_pause_button")
            ) {
                Icon(
                    imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                    contentDescription = "توقف / منوی بازی",
                    modifier = Modifier.size(20.dp)
                )
            }
            BoardBox3DIconButton(
                onClick = onSettings,
                contentDescription = "تنظیمات",
                size = 48.dp
            ) {
                Icon(Icons.Default.Settings, contentDescription = "تنظیمات", modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun ArenaPlayersStrip(
    state: GameState,
    isBotThinking: Boolean,
    isLandscape: Boolean
) {
    if (!isLandscape && state.players.size == 2) {
        TwoPlayerVersusHud(
            state = state,
            isBotThinking = isBotThinking,
            modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp)
        )
    } else if (isLandscape) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            state.players.forEach { p ->
                ArenaPlayerChip(state = state, player = p, isBotThinking = isBotThinking, modifier = Modifier.fillMaxWidth())
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            state.players.forEach { p ->
                ArenaPlayerChip(state = state, player = p, isBotThinking = isBotThinking, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun TwoPlayerVersusHud(
    state: GameState,
    isBotThinking: Boolean,
    modifier: Modifier = Modifier
) {
    val tokens = LocalBoardBoxTokens.current
    val p0 = state.players[0]
    val p1 = state.players[1]
    val p0Turn = state.status == MatchStatus.IN_PROGRESS && state.currentPlayerIndex == 0
    val p1Turn = state.status == MatchStatus.IN_PROGRESS && state.currentPlayerIndex == 1
    val s0 = extractPlayerScore(state, 0)
    val s1 = extractPlayerScore(state, 1)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = tokens.cardGradientStart,
        border = BorderStroke(1.5.dp, tokens.boardBorder.copy(alpha = 0.25f)),
        shadowElevation = 2.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            HudPlayerEnd(
                player = p0,
                isTurn = p0Turn,
                isBotThinking = isBotThinking && p0Turn,
                alignEnd = false,
                modifier = Modifier.weight(1f)
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 8.dp)
            ) {
                if (s0 != null && s1 != null) {
                    // Explicit Row inheriting layoutDirection so s0 stays aligned beside p0
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LtrText(
                            text = "$s0",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = NunitoFontFamily,
                                fontSize = 18.sp
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "--",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = NunitoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LtrText(
                            text = "$s1",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = NunitoFontFamily,
                                fontSize = 18.sp
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    LtrText(
                        text = "VS",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = NunitoFontFamily,
                            fontSize = 18.sp
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Box(
                    modifier = Modifier
                        .width(68.dp)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    val activeIdx = state.currentPlayerIndex.coerceIn(0, 1)
                    val activeColor = tokens.playerColors[state.players[activeIdx].colorIndex % tokens.playerColors.size]
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(if (state.status == MatchStatus.IN_PROGRESS) 0.65f else 1f)
                            .align(if (activeIdx == 0) Alignment.CenterStart else Alignment.CenterEnd)
                            .clip(CircleShape)
                            .background(activeColor)
                    )
                }
            }

            HudPlayerEnd(
                player = p1,
                isTurn = p1Turn,
                isBotThinking = isBotThinking && p1Turn,
                alignEnd = true,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun HudPlayerEnd(
    player: GamePlayerConfig,
    isTurn: Boolean,
    isBotThinking: Boolean,
    alignEnd: Boolean,
    modifier: Modifier = Modifier
) {
    val tokens = LocalBoardBoxTokens.current
    val pColor = tokens.playerColors[player.colorIndex % tokens.playerColors.size]

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (alignEnd) Arrangement.End else Arrangement.Start
    ) {
        if (!alignEnd) {
            PlayerAvatarBadge(
                name = player.name,
                avatarPathOrBase64 = player.avatarPathOrBase64,
                colorIndex = player.colorIndex,
                isBot = player.isBot,
                size = 38.dp,
                isHighlighted = isTurn
            )
            Spacer(Modifier.width(8.dp))
        }

        Column(
            horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = player.name,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (isTurn) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isBotThinking) pColor.copy(alpha = 0.22f) else Color(0xFF4CAF50)
                ) {
                    Text(
                        text = if (isBotThinking) "در حال فکر..." else "نوبت شما",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isBotThinking) pColor else Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            } else {
                Text(
                    text = if (player.isBot) "بات سطح ${player.botLevel}" else "آماده",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }

        if (alignEnd) {
            Spacer(Modifier.width(8.dp))
            PlayerAvatarBadge(
                name = player.name,
                avatarPathOrBase64 = player.avatarPathOrBase64,
                colorIndex = player.colorIndex,
                isBot = player.isBot,
                size = 38.dp,
                isHighlighted = isTurn
            )
        }
    }
}

@Composable
private fun ArenaPlayerChip(
    state: GameState,
    player: GamePlayerConfig,
    isBotThinking: Boolean,
    modifier: Modifier = Modifier
) {
    val isTurn = state.status == MatchStatus.IN_PROGRESS && state.currentPlayerIndex == player.index
    val scoreVal = extractPlayerScore(state, player.index)
    AnimatedTurnPulse(active = isTurn, modifier = modifier) {
        ThemeSurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            highlighted = isTurn
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PlayerAvatarBadge(
                    name = player.name,
                    avatarPathOrBase64 = player.avatarPathOrBase64,
                    colorIndex = player.colorIndex,
                    isBot = player.isBot,
                    size = 30.dp,
                    isHighlighted = isTurn
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = player.name,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            isTurn && isBotThinking -> "در حال فکر..."
                            isTurn -> "نوبت فعال"
                            scoreVal != null -> "امتیاز: $scoreVal"
                            else -> if (player.isBot) "بات سطح ${player.botLevel}" else "آماده"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isTurn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun InlineArenaChatBar(
    unreadCount: Int,
    onSendText: (String) -> ChatSendValidation,
    onExpandSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    var draft by remember { mutableStateOf("") }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
        tonalElevation = 2.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (draft.isEmpty()) {
                    Text(
                        text = "سلام کن...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                BasicTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 160) draft = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                    modifier = Modifier.fillMaxWidth().testTag("arena_inline_chat_input")
                )
            }

            BoardBox3DIconButton(
                onClick = {
                    val trimmed = draft.trim()
                    if (trimmed.isNotEmpty()) {
                        val res = onSendText(trimmed)
                        if (res is ChatSendValidation.Valid) draft = ""
                    }
                },
                enabled = draft.isNotBlank(),
                contentDescription = "ارسال پیام",
                size = 48.dp,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("arena_inline_chat_send")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "ارسال پیام", modifier = Modifier.size(18.dp))
            }

            BoardBox3DIconButton(
                onClick = onExpandSheet,
                contentDescription = "تاریخچه چت",
                size = 48.dp,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.testTag("arena_chat_fab")
            ) {
                BadgedBox(
                    badge = {
                        if (unreadCount > 0) {
                            Badge { Text("$unreadCount") }
                        }
                    }
                ) {
                    Icon(Icons.Default.ChatBubbleOutline, contentDescription = "تاریخچه چت", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun ActiveGameBoardHost(
    state: GameState,
    isLocalTurnAllowed: Boolean,
    localNetworkPlayerIndex: Int,
    isNetworkMatch: Boolean,
    options: GameOptionsConfig,
    onUndo: () -> Unit,
    onSelectLightConnectLevel: (Int) -> Unit,
    onAction: (GameAction) -> Unit,
    modifier: Modifier = Modifier
) {
    when (state) {
        is TicTacToeState -> TicTacToeBoard(state, isLocalTurnAllowed, options, onAction, modifier)
        is DotsAndBoxesState -> DotsAndBoxesBoard(state, isLocalTurnAllowed, options, onAction, modifier)
        is ReversiState -> ReversiBoard(state, isLocalTurnAllowed, options, onAction, modifier)
        is CheckersState -> CheckersBoard(state, isLocalTurnAllowed, options, onUndo, onAction, modifier)
        is ChessState -> ChessBoard(state, isLocalTurnAllowed, options, onUndo, onAction, modifier)
        is LudoState -> LudoBoard(
            state = state,
            canInteract = isLocalTurnAllowed,
            options = options,
            onAction = onAction,
            modifier = modifier
        )
        is SnakesAndLaddersState -> SnakesAndLaddersBoard(
            state = state,
            canInteract = isLocalTurnAllowed,
            options = options,
            onAction = onAction,
            modifier = modifier
        )
        is RockPaperScissorsState -> RockPaperScissorsBoard(
            state = state,
            canInteract = isLocalTurnAllowed,
            localPlayerIndex = localNetworkPlayerIndex,
            isNetworkMatch = isNetworkMatch,
            options = options,
            onAction = onAction,
            modifier = modifier
        )
        is MemoryMatchState -> MemoryMatchBoard(state, isLocalTurnAllowed, options, onAction, modifier)
        is LightConnectState -> LightConnectBoard(
            state = state,
            canInteract = isLocalTurnAllowed,
            options = options,
            onAction = onAction,
            onSelectLevel = onSelectLightConnectLevel,
            modifier = modifier
        )
    }
}

@Composable
private fun ArenaResultCard(
    reasonFa: String,
    isNetworkMatch: Boolean,
    onRestartMatch: () -> Unit,
    onExitMatch: () -> Unit
) {
    ThemeSurfaceCard(
        highlighted = true,
        modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp).testTag("match_result_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.EmojiEvents,
                contentDescription = "نتیجه",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = reasonFa,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!isNetworkMatch) {
                    BoardBox3DButton(
                        onClick = onRestartMatch,
                        modifier = Modifier.weight(1f).testTag("rematch_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("بازی مجدد")
                    }
                }
                BoardBox3DOutlinedButton(
                    onClick = onExitMatch,
                    modifier = Modifier.weight(1f).testTag("finish_exit_button")
                ) {
                    Text("بازگشت به خانه")
                }
            }
        }
    }
}

private fun extractPlayerScore(state: GameState, playerIndex: Int): Int? = when (state) {
    is DotsAndBoxesState -> state.scores.getOrNull(playerIndex)
    is ReversiState -> state.countDisks(playerIndex)
    is RockPaperScissorsState -> state.scores.getOrNull(playerIndex)
    is MemoryMatchState -> state.scores.getOrNull(playerIndex)
    is SnakesAndLaddersState -> state.positions.getOrNull(playerIndex)
    else -> null
}
