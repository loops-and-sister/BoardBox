package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

val LocalBoardBoxTokens = staticCompositionLocalOf {
    BoardThemeId.CLASSIC.toTokens()
}

val LocalReduceMotion = staticCompositionLocalOf { false }

@Composable
fun BoardBoxTheme(
    themeId: BoardThemeId = BoardThemeId.CLASSIC,
    reduceMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val tokens = themeId.toTokens()
    val shapes = Shapes(
        small = RoundedCornerShape(tokens.buttonCornerRadius),
        medium = RoundedCornerShape(tokens.cardCornerRadius),
        large = RoundedCornerShape(tokens.cardCornerRadius + 4.dp)
    )

    CompositionLocalProvider(
        LocalBoardBoxTokens provides tokens,
        LocalReduceMotion provides reduceMotion,
        LocalLayoutDirection provides LayoutDirection.Rtl
    ) {
        MaterialTheme(
            colorScheme = tokens.colorScheme,
            typography = BoardBoxTypography,
            shapes = shapes,
            content = content
        )
    }
}
