package com.example

import android.content.Context
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.engine.core.GameId
import com.example.ui.screens.SUPPORT_APPRECIATION_TEXT_FA
import com.example.ui.screens.SUPPORT_DEVELOPER_URL
import com.example.ui.screens.SupportDeveloperScreen
import com.example.ui.screens.ThemesScreen
import com.example.ui.theme.BoardBoxTheme
import com.example.ui.theme.BoardThemeId
import com.example.ui.theme.ThemeController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BoardBoxRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun app_name_matches_persian_title_and_10_games_only() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("میزِ بازی", context.getString(R.string.app_name))
        assertEquals(10, GameId.entries.size)
        assertTrue(GameId.entries.contains(GameId.LIGHT_CONNECT))
    }

    @Test
    fun all_11_themes_are_bright_light_schemes() {
        assertEquals(11, BoardThemeId.entries.size)
        BoardThemeId.entries.forEach { theme ->
            val tokens = ThemeController.activeTokens(theme)
            assertTrue(
                "Theme ${theme.id} background must be light",
                tokens.colorScheme.background.luminance() > 0.65f
            )
            assertTrue(
                "Theme ${theme.id} surface must be light",
                tokens.colorScheme.surface.luminance() > 0.70f
            )
            assertTrue(
                "Theme ${theme.id} onBackground must be dark & readable",
                tokens.colorScheme.onBackground.luminance() < 0.25f
            )
        }
    }

    @Test
    fun support_developer_screen_displays_exact_reymit_url_and_button() {
        composeTestRule.setContent {
            BoardBoxTheme(themeId = BoardThemeId.CLASSIC) {
                SupportDeveloperScreen(onBack = {})
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodesWithText("حمایت از سازنده")[0].assertIsDisplayed()
        composeTestRule.onNodeWithText(SUPPORT_APPRECIATION_TEXT_FA).assertIsDisplayed()
        composeTestRule.onNodeWithText("اهدای هدیه داوطلبانه").assertIsDisplayed()
        composeTestRule.onNodeWithTag("support_url_text").assertTextEquals(SUPPORT_DEVELOPER_URL)
        composeTestRule.onNodeWithTag("support_donate_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("support_copy_url_button").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("لینک رسمی قدردانی در حافظه کپی شد.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun themes_screen_renders_and_scrolls_all_11_themes() {
        composeTestRule.setContent {
            BoardBoxTheme(themeId = BoardThemeId.RELIGIOUS) {
                ThemesScreen(
                    selectedTheme = BoardThemeId.RELIGIOUS,
                    onSelectTheme = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        assertEquals(11, BoardThemeId.entries.size)
        BoardThemeId.entries.forEach { theme ->
            composeTestRule.onNodeWithTag("themes_list")
                .performScrollToNode(hasTestTag("theme_item_${theme.id}"))
            composeTestRule.onNodeWithTag("theme_item_${theme.id}").assertIsDisplayed()
        }
    }
}
