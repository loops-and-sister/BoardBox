package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.example.engine.core.GameAction
import com.example.engine.core.GameEngine
import com.example.engine.core.GameId
import com.example.engine.core.GameMatchConfig
import com.example.engine.core.GamePlayerConfig
import com.example.engine.core.GameRegistry
import com.example.engine.core.GameState
import com.example.engine.games.ChessColor
import com.example.engine.games.ChessPiece
import com.example.engine.games.ChessPieceType
import com.example.network.ChatMessage
import com.example.network.ChatMessageType
import com.example.network.ChatSendValidation
import com.example.data.UserPreferences
import com.example.ui.boards.ChessPieceArt
import com.example.ui.boards.titleFa
import com.example.ui.components.Dice3D
import com.example.ui.components.LocalChatPanel
import com.example.ui.screens.GameArenaScreen
import com.example.ui.screens.GameOptionsScreen
import com.example.ui.screens.MatchSetupScreen
import com.example.ui.screens.TutorialScreen
import com.example.ui.theme.BoardBoxTheme
import com.example.ui.theme.BoardThemeId
import com.example.ui.theme.LocalBoardBoxTokens
import com.example.ui.viewmodel.ActiveMatchUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VisualQaRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun all_10_games_across_all_11_light_themes_render_without_crash() {
        val players2 = listOf(
            GamePlayerConfig(0, "p0", "سارا", isBot = false, colorIndex = 0),
            GamePlayerConfig(1, "p1", "بات", isBot = true, botLevel = 2, colorIndex = 1)
        )
        val players1 = listOf(
            GamePlayerConfig(0, "p0", "سارا", isBot = false, colorIndex = 0)
        )

        val pairs = buildList {
            for (theme in BoardThemeId.entries) {
                for (game in GameId.entries) {
                    add(theme to game)
                }
            }
        }
        assertEquals(110, pairs.size)

        val prebuiltMatches = GameId.entries.associateWith { gameId ->
            val engine: GameEngine<GameState, GameAction> = GameRegistry.engine(gameId)
            val cfg = GameMatchConfig(
                gameId = gameId,
                players = if (gameId == GameId.LIGHT_CONNECT) players1 else players2
            )
            ActiveMatchUiState(
                saveId = "qa_${gameId.id}",
                gameId = gameId,
                config = cfg,
                state = engine.createInitialState(cfg, seed = 17L),
                isNetworkMatch = true,
                localNetworkPlayerIndex = 0
            )
        }

        var index by mutableIntStateOf(0)
        composeTestRule.setContent {
            val (theme, gameId) = pairs[index]
            val match = prebuiltMatches.getValue(gameId)
            BoardBoxTheme(themeId = theme, reduceMotion = true) {
                GameArenaScreen(
                    match = match,
                    chatMessages = emptyList(),
                    unreadChatCount = 1,
                    localNetworkPlayerId = "p0",
                    onAction = {},
                    onTogglePause = {},
                    onRestartMatch = {},
                    onOpenTutorial = {},
                    onOpenSettings = {},
                    onExitMatch = {}
                )
            }
        }

        for (i in pairs.indices) {
            composeTestRule.runOnUiThread { index = i }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("game_arena_root").assertIsDisplayed()
            composeTestRule.onNodeWithTag("arena_inline_chat_input").assertIsDisplayed()
            composeTestRule.onNodeWithTag("arena_chat_fab").assertIsDisplayed()
        }
    }

    @Test
    fun dice3d_and_all_chess_piece_vectors_render_cleanly() {
        composeTestRule.setContent {
            BoardBoxTheme(themeId = BoardThemeId.GIRLS_FANTASY, reduceMotion = true) {
                val visual = LocalBoardBoxTokens.current.forGame(GameId.CHESS)
                Column {
                    Row {
                        (1..6).forEach { face ->
                            Dice3D(
                                value = face,
                                rollTrigger = face,
                                enabled = true,
                                accentColor = Color(0xFF8C56E8),
                                size = 56.dp,
                                testTagName = "qa_dice_$face",
                                onRoll = {}
                            )
                        }
                    }
                    ChessColor.entries.forEach { color ->
                        Row {
                            ChessPieceType.entries.forEach { pieceType ->
                                Surface(modifier = Modifier.size(36.dp)) {
                                    ChessPieceArt(
                                        piece = ChessPiece(color, pieceType),
                                        visualTokens = visual
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        (1..6).forEach { face ->
            composeTestRule.onNodeWithTag("qa_dice_$face").assertIsDisplayed()
        }
        ChessPieceType.entries.forEach { type ->
            composeTestRule.onNodeWithContentDescription("${type.titleFa()} سفید").assertIsDisplayed()
            composeTestRule.onNodeWithContentDescription("${type.titleFa()} سیاه").assertIsDisplayed()
        }
    }

    @Test
    fun local_chat_panel_renders_messages_and_input() {
        val sampleMsgs = listOf(
            ChatMessage(
                msgId = "m1",
                roomId = "r1",
                senderId = "p2",
                senderName = "نیما",
                type = ChatMessageType.TEXT,
                content = "آماده‌اید؟"
            )
        )
        composeTestRule.setContent {
            BoardBoxTheme(themeId = BoardThemeId.BOYS_FANTASY, reduceMotion = true) {
                LocalChatPanel(
                    messages = sampleMsgs,
                    localPlayerId = "p1",
                    onSendMessage = { txt, _ -> ChatSendValidation.Valid(txt) },
                    modifier = Modifier.size(width = 360.dp, height = 420.dp)
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chat_messages_list").assertIsDisplayed()
        composeTestRule.onNodeWithText("آماده‌اید؟").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_input_field").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_send_btn").assertIsDisplayed()
    }

    @Test
    fun interactive_tutorial_renders_3d_dice_practice_card() {
        composeTestRule.setContent {
            BoardBoxTheme(themeId = BoardThemeId.CLASSIC, reduceMotion = true) {
                TutorialScreen(initialGameId = GameId.LUDO, onBack = {})
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tutorial_practice_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("tutorial_dice_3d").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun match_setup_and_game_options_screens_render_all_reference_controls() {
        composeTestRule.setContent {
            BoardBoxTheme(themeId = BoardThemeId.CLASSIC, reduceMotion = true) {
                MatchSetupScreen(
                    initialGameId = GameId.SNAKES_AND_LADDERS,
                    soloMode = false,
                    prefs = UserPreferences(),
                    matchHistory = emptyList(),
                    onBack = {},
                    onOpenGameOptions = {},
                    onStartMatch = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("match_setup_list").performScrollToNode(hasTestTag("start_match_button"))
        composeTestRule.onNodeWithTag("start_match_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("open_game_options_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("match_setup_list").performScrollToNode(hasTestTag("win_statistics_table"))
        composeTestRule.onNodeWithTag("win_statistics_table").assertIsDisplayed()
    }

    @Test
    fun game_options_screen_renders_board_and_piece_style_pickers() {
        composeTestRule.setContent {
            BoardBoxTheme(themeId = BoardThemeId.CLASSIC, reduceMotion = true) {
                GameOptionsScreen(
                    gameId = GameId.CHECKERS,
                    prefs = UserPreferences(),
                    onSaveOptions = { _, _ -> },
                    onToggleSound = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("game_options_list").assertIsDisplayed()
        composeTestRule.onNodeWithTag("board_style_preview").assertIsDisplayed()
        composeTestRule.onNodeWithTag("piece_style_preview").assertIsDisplayed()
    }
}
