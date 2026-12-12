package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import androidx.test.core.app.ApplicationProvider
import com.example.data.UserPreferences
import com.example.data.saved.SavedGameMetadataFactory
import com.example.data.saved.SavedGameSortOrder
import com.example.data.saved.SavedGameState
import com.example.engine.core.*
import com.example.engine.games.TicTacToeAction
import com.example.network.NetworkConnectionStatus
import com.example.ui.screens.GameArenaScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SavedGamesScreen
import com.example.ui.theme.*
import com.example.ui.viewmodel.ActiveMatchUiState
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FontAndPauseUiRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun samplePlayers() = listOf(
        GamePlayerConfig(0, "p0", "پژمان", isBot = false, colorIndex = 0),
        GamePlayerConfig(1, "p1", "گیتی", isBot = true, botLevel = 7, colorIndex = 1)
    )

    private fun sampleSavedState(saveId: String = "save_demo_1", gameId: GameId = GameId.CHESS): SavedGameState {
        val cfg = GameMatchConfig(gameId = gameId, players = samplePlayers())
        val state = GameRegistry.engine<GameState, GameAction>(gameId).createInitialState(cfg, 42L)
        val snap = SavedGameMetadataFactory.buildSnapshot(
            saveId = saveId,
            config = cfg,
            state = state,
            elapsedMillis = 45_000L,
            isNetworkMatch = false,
            isNetworkHost = true
        )
        return SavedGameState(
            metadata = snap.metadata,
            matchConfig = cfg,
            stateJson = snap.stateJson,
            snapshot = snap
        )
    }

    @Test
    fun bundled_persian_and_english_font_resources_load_cleanly_offline() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val titleTf = ResourcesCompat.getFont(context, R.font.digi_craft_ultra_black)
        val displayAltTf = ResourcesCompat.getFont(context, R.font.baloo_bhaijaan_2)
        val bodyTf = ResourcesCompat.getFont(context, R.font.vazirmatn)
        val numTf = ResourcesCompat.getFont(context, R.font.nunito)

        assertNotNull("Digi Craft Ultra Black font must load locally", titleTf)
        assertNotNull("Baloo Bhaijaan 2 font must load locally", displayAltTf)
        assertNotNull("Vazirmatn font must load locally", bodyTf)
        assertNotNull("Nunito font must load locally", numTf)

        assertEquals(DigiCraftUltraBlackFontFamily, BoardBoxTypography.headlineLarge.fontFamily)
        assertEquals(VazirmatnFontFamily, BoardBoxTypography.bodyLarge.fontFamily)
        assertEquals(VazirmatnFontFamily, BoardBoxTypography.labelLarge.fontFamily)
        assertTrue(BoardBoxTypography.bodyLarge.lineHeight > BoardBoxTypography.bodyLarge.fontSize)
    }

    @Test
    fun persian_glyphs_zwnj_numbers_english_and_tutorials_render_without_clipping() {
        val zwnjAndGlyphs = "پژوهش و چیدمان گنجینه‌های ذخیره‌شده — می‌خواهم بازی چندنفره ۱۲۳۴۵۶۷۸۹۰ / BoardBox 2026"
        val longTutorial = "برای حرکت مهره در شطرنج یا چکرز، می‌توانید از بازگشت حرکت، ساعت بازی و سطوح هوش مصنوعی تا ۱۲ سطح استفاده کنید."

        composeTestRule.setContent {
            BoardBoxTheme(themeId = BoardThemeId.CLASSIC, reduceMotion = true) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(modifier = Modifier.size(width = 360.dp, height = 640.dp)) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Text(
                                text = "میزِ بازی | گالری پژواک چمن",
                                style = MaterialTheme.typography.headlineLarge
                            )
                            Text(
                                text = zwnjAndGlyphs,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = longTutorial,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "BoardBox • 12 Levels • 48:15",
                                fontFamily = NunitoFontFamily,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("میزِ بازی | گالری پژواک چمن").assertIsDisplayed()
        composeTestRule.onNodeWithText(zwnjAndGlyphs).assertIsDisplayed()
        composeTestRule.onNodeWithText(longTutorial).assertIsDisplayed()
        composeTestRule.onNodeWithText("BoardBox • 12 Levels • 48:15").assertIsDisplayed()
    }

    @Test
    fun arena_pause_menu_displays_all_4_options_and_discard_confirmation_offline() {
        val cfg = GameMatchConfig(GameId.TIC_TAC_TOE, samplePlayers())
        val state = GameRegistry.ticTacToeEngine.applyAction(
            GameRegistry.ticTacToeEngine.createInitialState(cfg, 1L),
            TicTacToeAction(0, 4)
        )
        val match = ActiveMatchUiState(
            saveId = "pause_test_1",
            gameId = GameId.TIC_TAC_TOE,
            config = cfg,
            state = state,
            isNetworkMatch = false
        )
        var saveOnlyClicks = 0
        var saveExitClicks = 0
        var exitNoSaveClicks = 0

        composeTestRule.setContent {
            BoardBoxTheme(themeId = BoardThemeId.CLASSIC, reduceMotion = true) {
                GameArenaScreen(
                    match = match,
                    onAction = {},
                    onTogglePause = {},
                    onSaveMatchOnly = { saveOnlyClicks++ },
                    onSaveAndExitMatch = { saveExitClicks++ },
                    onExitWithoutSaving = { exitNoSaveClicks++ },
                    onRestartMatch = {},
                    onOpenTutorial = {},
                    onOpenSettings = {},
                    onExitMatch = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("arena_pause_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("pause_menu_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pause_continue_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pause_save_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pause_save_exit_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pause_exit_no_save_btn").assertIsDisplayed()

        // Test Save Only
        composeTestRule.onNodeWithTag("pause_save_btn").performClick()
        assertEquals(1, saveOnlyClicks)

        // Re-open Pause Menu and test Exit Without Saving -> Discard Confirm Dialog
        composeTestRule.onNodeWithTag("arena_pause_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("pause_exit_no_save_btn").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("discard_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("تغییرات ذخیره‌نشده این بازی از بین خواهند رفت. آیا مطمئن هستید؟").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_stay_in_game_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_exit_without_save_btn").performClick()
        assertEquals(1, exitNoSaveClicks)
        assertEquals(0, saveExitClicks)
    }

    @Test
    fun network_guest_pause_menu_shows_only_continue_and_leave_and_reconnect_banner_when_disconnected() {
        val cfg = GameMatchConfig(GameId.TIC_TAC_TOE, samplePlayers())
        val state = GameRegistry.ticTacToeEngine.createInitialState(cfg, 2L)
        val guestMatch = ActiveMatchUiState(
            saveId = "guest_match_1",
            gameId = GameId.TIC_TAC_TOE,
            config = cfg,
            state = state,
            isNetworkMatch = true,
            localNetworkPlayerIndex = 1,
            isNetworkHost = false
        )

        composeTestRule.setContent {
            BoardBoxTheme(themeId = BoardThemeId.CLASSIC, reduceMotion = true) {
                GameArenaScreen(
                    match = guestMatch,
                    networkStatus = NetworkConnectionStatus.HOST_DISCONNECTED,
                    networkStatusMessageFa = "ارتباط با میزبان قطع شد.",
                    onAction = {},
                    onTogglePause = {},
                    onRestartMatch = {},
                    onOpenTutorial = {},
                    onOpenSettings = {},
                    onExitMatch = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("arena_disconnect_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("arena_reconnect_btn").assertIsDisplayed()

        composeTestRule.onNodeWithTag("arena_pause_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("pause_continue_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pause_leave_match_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pause_save_btn").assertDoesNotExist()
        composeTestRule.onNodeWithTag("pause_save_exit_btn").assertDoesNotExist()
    }

    @Test
    fun home_screen_displays_clean_saved_games_empty_state() {
        composeTestRule.setContent {
            BoardBoxTheme(themeId = BoardThemeId.CLASSIC, reduceMotion = true) {
                HomeScreen(
                    prefs = UserPreferences(),
                    savedGames = emptyList(),
                    onOpenProfile = {},
                    onSelectGameSetup = { _, _ -> },
                    onOpenMultiplayerHub = {},
                    onOpenCreateRoom = {},
                    onOpenJoinRoom = {},
                    onOpenSavedGames = {},
                    onOpenTutorials = {},
                    onOpenThemes = {},
                    onOpenStats = {},
                    onOpenSettings = {},
                    onOpenAbout = {},
                    onOpenSupport = {},
                    onResumeSaved = {},
                    onDeleteSaved = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_list")
            .performScrollToNode(hasTestTag("home_saved_games_section"))
        composeTestRule.onNodeWithTag("home_saved_empty_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_saved_empty_text", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun saved_games_screen_handles_metadata_sort_and_delete_confirmations() {
        val sample = sampleSavedState("save_chess_9", GameId.CHESS)
        var deletedId: String? = null
        var deletedAll = false

        composeTestRule.setContent {
            BoardBoxTheme(themeId = BoardThemeId.CLASSIC, reduceMotion = true) {
                SavedGamesScreen(
                    savedGames = listOf(sample),
                    sortOrder = SavedGameSortOrder.UPDATED_DESC,
                    onChangeSortOrder = {},
                    onResumeSaved = {},
                    onDeleteSaved = { deletedId = it },
                    onDeleteSelected = {},
                    onDeleteAll = { deletedAll = true },
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("saved_games_sort_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("saved_game_card_save_chess_9").assertIsDisplayed()
        composeTestRule.onNodeWithTag("delete_saved_save_chess_9").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("delete_single_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("آیا از حذف این بازی ذخیره‌شده مطمئن هستید؟ این عملیات قابل بازگشت نیست.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_delete_saved_btn").performClick()
        assertEquals("save_chess_9", deletedId)

        composeTestRule.onNodeWithTag("saved_games_delete_all_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("delete_all_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_delete_all_saved_btn").performClick()
        assertTrue(deletedAll)
    }
}
