package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.engine.core.GameId
import com.example.ui.screens.*
import com.example.ui.theme.BoardBoxTheme
import com.example.ui.viewmodel.BoardBoxViewModel

object BoardBoxRoutes {
    const val HOME = "home"
    const val PROFILE = "profile"
    const val SETUP = "setup/{gameId}/{solo}"
    const val ARENA = "arena"
    const val MULTI_HUB = "multi_hub"
    const val CREATE_ROOM = "create_room"
    const val JOIN_ROOM = "join_room"
    const val ROOM_LOBBY = "room_lobby"
    const val TUTORIALS = "tutorials?gameId={gameId}"
    const val THEMES = "themes"
    const val STATS = "stats"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
    const val SUPPORT = "support"
    const val SAVED_GAMES = "saved_games"
    const val GAME_OPTIONS = "game_options/{gameId}"

    fun setup(gameId: GameId, solo: Boolean) = "setup/${gameId.id}/$solo"
    fun tutorial(gameId: GameId?) = if (gameId != null) "tutorials?gameId=${gameId.id}" else "tutorials"
    fun gameOptions(gameId: GameId) = "game_options/${gameId.id}"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: BoardBoxViewModel = viewModel()
            val prefs by vm.preferences.collectAsStateWithLifecycle()
            val savedGames by vm.savedGames.collectAsStateWithLifecycle()
            val savedSortOrder by vm.savedGamesSortOrder.collectAsStateWithLifecycle()
            val history by vm.matchHistory.collectAsStateWithLifecycle()
            val activeMatch by vm.activeMatch.collectAsStateWithLifecycle()
            val lobbyState by vm.lobbyState.collectAsStateWithLifecycle()
            val discoveredRooms by vm.discoveredRooms.collectAsStateWithLifecycle()
            val wifiDirectState by vm.wifiDirectState.collectAsStateWithLifecycle()
            val chatMessages by vm.chatMessages.collectAsStateWithLifecycle()
            val unreadChatCount by vm.unreadChatCount.collectAsStateWithLifecycle()

            val navController = rememberNavController()
            val snackbarHostState = remember { SnackbarHostState() }

            LaunchedEffect(Unit) {
                vm.toastMessage.collect { msg ->
                    snackbarHostState.showSnackbar(msg)
                }
            }

            // Auto-navigate to Arena when a network match begins
            LaunchedEffect(activeMatch?.isNetworkMatch, activeMatch?.saveId) {
                val match = activeMatch
                if (match != null && match.isNetworkMatch) {
                    val curRoute = navController.currentBackStackEntry?.destination?.route
                    if (curRoute != BoardBoxRoutes.ARENA) {
                        navController.navigate(BoardBoxRoutes.ARENA) {
                            launchSingleTop = true
                        }
                    }
                }
            }

            // Sync theme when playing in a multiplayer room
            val effectiveTheme = if (lobbyState.matchStarted && activeMatch?.isNetworkMatch == true) {
                lobbyState.themeId
            } else {
                prefs.selectedTheme
            }

            BoardBoxTheme(
                themeId = effectiveTheme,
                reduceMotion = prefs.reduceAnimations
            ) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    snackbarHost = { SnackbarHost(snackbarHostState) }
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize().padding(bottom = innerPadding.calculateBottomPadding())) {
                        val startDestination = if (!prefs.onboardingCompleted) {
                            BoardBoxRoutes.PROFILE
                        } else {
                            BoardBoxRoutes.HOME
                        }

                        NavHost(
                            navController = navController,
                            startDestination = startDestination
                        ) {
                            composable(BoardBoxRoutes.HOME) {
                                HomeScreen(
                                    prefs = prefs,
                                    savedGames = savedGames,
                                    onOpenProfile = { navController.navigate(BoardBoxRoutes.PROFILE) },
                                    onSelectGameSetup = { gId, solo ->
                                        navController.navigate(BoardBoxRoutes.setup(gId, solo))
                                    },
                                    onOpenMultiplayerHub = { navController.navigate(BoardBoxRoutes.MULTI_HUB) },
                                    onOpenCreateRoom = { navController.navigate(BoardBoxRoutes.CREATE_ROOM) },
                                    onOpenJoinRoom = { navController.navigate(BoardBoxRoutes.JOIN_ROOM) },
                                    onOpenSavedGames = { navController.navigate(BoardBoxRoutes.SAVED_GAMES) },
                                    onOpenTutorials = { gId -> navController.navigate(BoardBoxRoutes.tutorial(gId)) },
                                    onOpenThemes = { navController.navigate(BoardBoxRoutes.THEMES) },
                                    onOpenStats = { navController.navigate(BoardBoxRoutes.STATS) },
                                    onOpenSettings = { navController.navigate(BoardBoxRoutes.SETTINGS) },
                                    onOpenAbout = { navController.navigate(BoardBoxRoutes.ABOUT) },
                                    onOpenSupport = { navController.navigate(BoardBoxRoutes.SUPPORT) },
                                    onResumeSaved = { saved ->
                                        vm.resumeSavedGame(saved)
                                        navController.navigate(BoardBoxRoutes.ARENA)
                                    },
                                    onDeleteSaved = { vm.deleteSavedGame(it) }
                                )
                            }

                            composable(BoardBoxRoutes.SAVED_GAMES) {
                                SavedGamesScreen(
                                    savedGames = savedGames,
                                    sortOrder = savedSortOrder,
                                    onChangeSortOrder = vm::setSavedGamesSortOrder,
                                    onResumeSaved = { saved ->
                                        vm.resumeSavedGame(saved)
                                        navController.navigate(BoardBoxRoutes.ARENA)
                                    },
                                    onDeleteSaved = vm::deleteSavedGame,
                                    onDeleteSelected = vm::deleteSelectedSavedGames,
                                    onDeleteAll = vm::deleteAllSavedGames,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(BoardBoxRoutes.PROFILE) {
                                val isOnboarding = !prefs.onboardingCompleted
                                ProfileSelfieScreen(
                                    prefs = prefs,
                                    isFirstLaunchOnboarding = isOnboarding,
                                    onSaveName = vm::setPlayerName,
                                    onSaveCameraFile = vm::saveAvatarFromCameraFile,
                                    onSaveGalleryUri = vm::saveAvatarFromUri,
                                    onDeleteAvatar = vm::deleteAvatar,
                                    onToggleShareAvatar = vm::setShareAvatar,
                                    onFinish = {
                                        if (isOnboarding) {
                                            vm.completeOnboarding()
                                            navController.navigate(BoardBoxRoutes.HOME) {
                                                popUpTo(BoardBoxRoutes.PROFILE) { inclusive = true }
                                            }
                                        } else {
                                            navController.popBackStack()
                                        }
                                    }
                                )
                            }

                            composable(
                                route = BoardBoxRoutes.SETUP,
                                arguments = listOf(
                                    navArgument("gameId") { type = NavType.StringType },
                                    navArgument("solo") { type = NavType.BoolType }
                                )
                            ) { backStack ->
                                val gId = GameId.fromId(backStack.arguments?.getString("gameId") ?: GameId.CHESS.id)
                                val solo = backStack.arguments?.getBoolean("solo") ?: true
                                MatchSetupScreen(
                                    initialGameId = gId,
                                    soloMode = solo,
                                    prefs = prefs,
                                    matchHistory = history,
                                    onBack = { navController.popBackStack() },
                                    onOpenGameOptions = { targetGame ->
                                        navController.navigate(BoardBoxRoutes.gameOptions(targetGame))
                                    },
                                    onStartMatch = { cfg ->
                                        vm.startNewLocalMatch(cfg)
                                        navController.navigate(BoardBoxRoutes.ARENA)
                                    }
                                )
                            }

                            composable(
                                route = BoardBoxRoutes.GAME_OPTIONS,
                                arguments = listOf(navArgument("gameId") { type = NavType.StringType })
                            ) { backStack ->
                                val gId = GameId.fromId(backStack.arguments?.getString("gameId") ?: GameId.CHECKERS.id)
                                GameOptionsScreen(
                                    gameId = gId,
                                    prefs = prefs,
                                    onSaveOptions = vm::updateGameOptions,
                                    onToggleSound = vm::setSoundEnabled,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(BoardBoxRoutes.ARENA) {
                                val match = activeMatch
                                if (match == null) {
                                    LaunchedEffect(Unit) { navController.popBackStack(BoardBoxRoutes.HOME, false) }
                                } else {
                                    GameArenaScreen(
                                        match = match,
                                        options = prefs.optionsFor(match.gameId),
                                        chatMessages = chatMessages,
                                        unreadChatCount = unreadChatCount,
                                        localNetworkPlayerId = lobbyState.localPlayerId,
                                        networkStatus = lobbyState.status,
                                        networkStatusMessageFa = lobbyState.statusMessageFa,
                                        onSendChatMessage = vm::sendChatMessage,
                                        onSetChatOpen = vm::setChatPanelOpen,
                                        onAction = vm::dispatchPlayerAction,
                                        onUndo = vm::dispatchUndo,
                                        onSelectLightConnectLevel = vm::launchLightConnectLevel,
                                        onTogglePause = vm::togglePauseMatch,
                                        onSetPaused = vm::setMatchPaused,
                                        onSaveMatchOnly = vm::saveCurrentMatchNow,
                                        onSaveAndExitMatch = vm::saveAndExitMatch,
                                        onExitWithoutSaving = vm::exitMatchWithoutSaving,
                                        onReconnectNetwork = vm::reconnectNetworkRoom,
                                        onRestartMatch = { vm.startNewLocalMatch(match.config) },
                                        onOpenTutorial = { gId -> navController.navigate(BoardBoxRoutes.tutorial(gId)) },
                                        onOpenGameOptions = { navController.navigate(BoardBoxRoutes.gameOptions(match.gameId)) },
                                        onOpenSettings = { navController.navigate(BoardBoxRoutes.SETTINGS) },
                                        onExitMatch = {
                                            navController.popBackStack(BoardBoxRoutes.HOME, false)
                                        }
                                    )
                                }
                            }

                            composable(BoardBoxRoutes.MULTI_HUB) {
                                MultiplayerHubScreen(
                                    wifiDirectState = wifiDirectState,
                                    onCreateRoom = { navController.navigate(BoardBoxRoutes.CREATE_ROOM) },
                                    onJoinRoom = { navController.navigate(BoardBoxRoutes.JOIN_ROOM) },
                                    onLocalPassAndPlay = {
                                        navController.navigate(BoardBoxRoutes.setup(GameId.LUDO, false))
                                    },
                                    onWifiDirectCreateGroup = { vm.wifiDirectManager.createGroupAsHost() },
                                    onWifiDirectDiscover = { vm.wifiDirectManager.discoverPeers() },
                                    onWifiDirectConnectPeer = { addr -> vm.wifiDirectManager.connectToPeer(addr) },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(BoardBoxRoutes.CREATE_ROOM) {
                                CreateRoomScreen(
                                    defaultTheme = prefs.selectedTheme,
                                    defaultBotLevel = prefs.defaultBotLevel,
                                    onBack = { navController.popBackStack() },
                                    onCreateRoom = vm::createNetworkRoom,
                                    onRoomCreatedNavigateLobby = {
                                        navController.navigate(BoardBoxRoutes.ROOM_LOBBY) {
                                            popUpTo(BoardBoxRoutes.CREATE_ROOM) { inclusive = true }
                                        }
                                    }
                                )
                            }

                            composable(BoardBoxRoutes.JOIN_ROOM) {
                                JoinRoomScreen(
                                    lobbyState = lobbyState,
                                    discoveredRooms = discoveredRooms,
                                    wifiDirectGroupOwnerIp = wifiDirectState.groupOwnerAddress,
                                    onScanNetwork = { filter -> vm.localNetwork.scanLocalNetwork(filter) },
                                    onJoinByCode = { code, pin, ip -> vm.joinNetworkRoom(code, pin, ip) },
                                    onJoinedLobby = {
                                        navController.navigate(BoardBoxRoutes.ROOM_LOBBY) {
                                            popUpTo(BoardBoxRoutes.JOIN_ROOM) { inclusive = true }
                                        }
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(BoardBoxRoutes.ROOM_LOBBY) {
                                RoomLobbyScreen(
                                    lobby = lobbyState,
                                    chatMessages = chatMessages,
                                    unreadChatCount = unreadChatCount,
                                    onSendChatMessage = vm::sendChatMessage,
                                    onSetChatOpen = vm::setChatPanelOpen,
                                    onKickPlayer = vm::hostKickPlayer,
                                    onApproveRequest = { vm.localNetwork.approveJoinRequest(it) },
                                    onRejectRequest = { vm.localNetwork.rejectJoinRequest(it) },
                                    onToggleReady = { vm.localNetwork.toggleLocalReady() },
                                    onUpdateRoomCode = { vm.localNetwork.updateCustomRoomCodeBeforeStart(it) },
                                    onStartMatch = { vm.startNetworkMatchFromLobby() },
                                    onLeaveRoom = {
                                        vm.localNetwork.closeRoom()
                                        navController.popBackStack()
                                    }
                                )
                            }

                            composable(
                                route = BoardBoxRoutes.TUTORIALS,
                                arguments = listOf(
                                    navArgument("gameId") {
                                        type = NavType.StringType
                                        nullable = true
                                        defaultValue = null
                                    }
                                )
                            ) { backStack ->
                                val rawId = backStack.arguments?.getString("gameId")
                                val gId = rawId?.let { runCatching { GameId.fromId(it) }.getOrNull() }
                                TutorialScreen(
                                    initialGameId = gId,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(BoardBoxRoutes.THEMES) {
                                ThemesScreen(
                                    selectedTheme = prefs.selectedTheme,
                                    onSelectTheme = vm::setTheme,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(BoardBoxRoutes.STATS) {
                                StatsScreen(
                                    history = history,
                                    onClearHistory = vm::clearHistory,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(BoardBoxRoutes.SETTINGS) {
                                SettingsScreen(
                                    prefs = prefs,
                                    onToggleSound = vm::setSoundEnabled,
                                    onVolumeChange = vm::setSoundVolume,
                                    onToggleVibration = vm::setVibrationEnabled,
                                    onToggleReduceAnimations = vm::setReduceAnimations,
                                    onDefaultBotLevelChange = vm::setDefaultBotLevel,
                                    onOpenProfile = { navController.navigate(BoardBoxRoutes.PROFILE) },
                                    onOpenThemes = { navController.navigate(BoardBoxRoutes.THEMES) },
                                    onOpenSupport = { navController.navigate(BoardBoxRoutes.SUPPORT) },
                                    onOpenAbout = { navController.navigate(BoardBoxRoutes.ABOUT) },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(BoardBoxRoutes.ABOUT) {
                                AboutScreen(
                                    onOpenSupport = { navController.navigate(BoardBoxRoutes.SUPPORT) },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(BoardBoxRoutes.SUPPORT) {
                                SupportDeveloperScreen(onBack = { navController.popBackStack() })
                            }
                        }
                    }
                }
            }
        }
    }
}
