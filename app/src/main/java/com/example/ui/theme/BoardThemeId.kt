package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.engine.core.GameId

enum class BoardThemeId(
    val id: String,
    val titleFa: String,
    val titleEn: String,
    val subtitleFa: String,
    val soundPitchMultiplier: Float
) {
    CLASSIC(
        id = "classic",
        titleFa = "کلاسیک روشن",
        titleEn = "Classic Light",
        subtitleFa = "چوب عسلی روشن، عاج گرم و سبز باغ فانتزی",
        soundPitchMultiplier = 1.0f
    ),
    CYBERPUNK(
        id = "cyberpunk",
        titleFa = "سایبرپانک روشن",
        titleEn = "Cyberpunk Light",
        subtitleFa = "پاستل فیروزه‌ای، سرخابی شاد و سفید یخی",
        soundPitchMultiplier = 1.18f
    ),
    NOSTALGIA(
        id = "nostalgia",
        titleFa = "نوستالژی",
        titleEn = "Nostalgia",
        subtitleFa = "کاغذ کرم گرم، نارنجی شیرین و فیروزه‌ای کلاسیک",
        soundPitchMultiplier = 0.94f
    ),
    SPACE(
        id = "space",
        titleFa = "فانتزی فضایی",
        titleEn = "Space Fantasy",
        subtitleFa = "آسمان یخی ابری، یاسی کیهانی روشن و ستاره طلایی",
        soundPitchMultiplier = 1.22f
    ),
    WESTERN(
        id = "western",
        titleFa = "وسترن آفتابی",
        titleEn = "Western / Wild West",
        subtitleFa = "شن طلایی، کارامل روشن و کاکتوس شاداب",
        soundPitchMultiplier = 0.90f
    ),
    RELIGIOUS(
        id = "religious",
        titleFa = "معنوی و آرامش",
        titleEn = "Religious / Spiritual",
        subtitleFa = "فیروزه‌ای اصیل، عاج لطیف و طلایی آرامش‌بخش",
        soundPitchMultiplier = 0.92f
    ),
    MILITARY(
        id = "military",
        titleFa = "نقشه تاکتیکی روشن",
        titleEn = "Military Light",
        subtitleFa = "کاغذ نقشه، سبز زیتونی روشن و کهربایی لطیف",
        soundPitchMultiplier = 0.86f
    ),
    POST_APOCALYPTIC(
        id = "post_apocalyptic",
        titleFa = "کویر آفتابی",
        titleEn = "Sunlit Wasteland",
        subtitleFa = "پاستل شنزار، مس روشن و آفتاب گرم",
        soundPitchMultiplier = 0.84f
    ),
    GIRLS_FANTASY(
        id = "girls_fantasy",
        titleFa = "فانتزی رؤیایی",
        titleEn = "Girls Fantasy",
        subtitleFa = "صورتی پاستلی، یاسی ابری و درخشش مرواریدی",
        soundPitchMultiplier = 1.15f
    ),
    BOYS_FANTASY(
        id = "boys_fantasy",
        titleFa = "فانتزی قهرمانی",
        titleEn = "Boys Fantasy",
        subtitleFa = "آبی اژدها، فیروزه‌ای قلعه و طلایی شوالیه",
        soundPitchMultiplier = 1.08f
    ),
    TITAN(
        id = "titan",
        titleFa = "تایتان و قهرمان",
        titleEn = "Testosterone / Titan",
        subtitleFa = "مرمر روشن، یاقوتی پرانرژی و طلای قهرمانی",
        soundPitchMultiplier = 0.82f
    );

    companion object {
        fun fromId(id: String?): BoardThemeId =
            entries.firstOrNull { it.id == id } ?: CLASSIC
    }
}

data class GameBoardVisualTokens(
    val boardFrame: Color,
    val boardInnerSurface: Color,
    val cellLight: Color,
    val cellDark: Color,
    val borderAccent: Color,
    val diceBody: Color,
    val dicePip: Color,
    val cardBackPrimary: Color,
    val cardBackAccent: Color,
    val ladderWood: Color,
    val snakePalette: List<Color>,
    val chessWhiteFill: Color,
    val chessWhiteStroke: Color,
    val chessBlackFill: Color,
    val chessBlackStroke: Color
) {
    fun applyBoardStyle(styleIndex: Int): GameBoardVisualTokens = when (styleIndex.coerceIn(0, 2)) {
        1 -> copy(
            boardFrame = Color(0xFF2B7A78),
            boardInnerSurface = Color(0xFFF3FBFA),
            cellLight = Color(0xFFF6FCFB),
            cellDark = Color(0xFF7BC2BE)
        )
        2 -> copy(
            boardFrame = Color(0xFF9C6644),
            boardInnerSurface = Color(0xFFFFF8EE),
            cellLight = Color(0xFFFFFBF2),
            cellDark = Color(0xFFDAB488)
        )
        else -> this
    }
}

data class BoardBoxTokens(
    val themeId: BoardThemeId,
    val colorScheme: ColorScheme,
    val backgroundGradientStart: Color,
    val backgroundGradientEnd: Color,
    val cardGradientStart: Color,
    val cardGradientEnd: Color,
    val boardSurface: Color,
    val boardCellLight: Color,
    val boardCellDark: Color,
    val boardBorder: Color,
    val glowAccent: Color,
    val playerColors: List<Color>,
    val cardCornerRadius: Dp,
    val buttonCornerRadius: Dp,
    val frameBorderWidth: Dp
) {
    fun forGame(gameId: GameId): GameBoardVisualTokens = ThemeController.gameTokens(this, gameId)
}

object ThemeController {
    fun activeTokens(themeId: BoardThemeId): BoardBoxTokens = themeId.toTokens()

    fun gameTokens(base: BoardBoxTokens, gameId: GameId): GameBoardVisualTokens = when (gameId) {
        GameId.CHESS -> GameBoardVisualTokens(
            boardFrame = base.boardBorder,
            boardInnerSurface = base.boardSurface,
            cellLight = base.boardCellLight,
            cellDark = base.boardCellDark,
            borderAccent = base.colorScheme.primary,
            diceBody = Color(0xFFFFFDF8),
            dicePip = Color(0xFF232533),
            cardBackPrimary = base.colorScheme.primaryContainer,
            cardBackAccent = base.colorScheme.primary,
            ladderWood = Color(0xFFB8743B),
            snakePalette = listOf(Color(0xFF43AA8B), Color(0xFFF3722C), Color(0xFF9B5DE5), Color(0xFFE63946)),
            // Guaranteed crisp White vs Black chess piece contrast in all 11 light themes
            chessWhiteFill = Color(0xFFFFFDF6),
            chessWhiteStroke = Color(0xFF473728),
            chessBlackFill = Color(0xFF252A38),
            chessBlackStroke = Color(0xFFF7F2E7)
        )
        GameId.LUDO -> GameBoardVisualTokens(
            boardFrame = base.boardBorder,
            boardInnerSurface = Color(0xFFFFFCF6),
            cellLight = Color(0xFFFFFAF2),
            cellDark = base.boardCellLight,
            borderAccent = base.glowAccent,
            diceBody = Color(0xFFFFFEFA),
            dicePip = base.colorScheme.onSurface,
            cardBackPrimary = base.colorScheme.primaryContainer,
            cardBackAccent = base.colorScheme.secondary,
            ladderWood = Color(0xFFB8743B),
            snakePalette = listOf(Color(0xFF43AA8B), Color(0xFFF3722C), Color(0xFF9B5DE5), Color(0xFFE63946)),
            chessWhiteFill = Color(0xFFFFFDF6),
            chessWhiteStroke = Color(0xFF473728),
            chessBlackFill = Color(0xFF252A38),
            chessBlackStroke = Color(0xFFF7F2E7)
        )
        GameId.SNAKES_AND_LADDERS -> GameBoardVisualTokens(
            boardFrame = base.boardBorder,
            boardInnerSurface = Color(0xFFFFFCF5),
            cellLight = base.cardGradientStart,
            cellDark = base.colorScheme.primaryContainer.copy(alpha = 0.45f),
            borderAccent = base.glowAccent,
            diceBody = Color(0xFFFFFEFA),
            dicePip = Color(0xFF25293A),
            cardBackPrimary = base.colorScheme.primaryContainer,
            cardBackAccent = base.colorScheme.primary,
            ladderWood = Color(0xFFC27D38),
            snakePalette = listOf(
                Color(0xFF2FA87A),
                Color(0xFFE85D75),
                Color(0xFF845EC2),
                Color(0xFFF08A24),
                Color(0xFF2D8BBA)
            ),
            chessWhiteFill = Color(0xFFFFFDF6),
            chessWhiteStroke = Color(0xFF473728),
            chessBlackFill = Color(0xFF252A38),
            chessBlackStroke = Color(0xFFF7F2E7)
        )
        else -> GameBoardVisualTokens(
            boardFrame = base.boardBorder,
            boardInnerSurface = base.boardSurface,
            cellLight = base.boardCellLight,
            cellDark = base.boardCellDark,
            borderAccent = base.glowAccent,
            diceBody = Color(0xFFFFFEFA),
            dicePip = Color(0xFF25293A),
            cardBackPrimary = base.colorScheme.primaryContainer,
            cardBackAccent = base.colorScheme.primary,
            ladderWood = Color(0xFFC27D38),
            snakePalette = listOf(Color(0xFF2FA87A), Color(0xFFE85D75), Color(0xFF845EC2), Color(0xFFF08A24)),
            chessWhiteFill = Color(0xFFFFFDF6),
            chessWhiteStroke = Color(0xFF473728),
            chessBlackFill = Color(0xFF252A38),
            chessBlackStroke = Color(0xFFF7F2E7)
        )
    }
}

fun BoardThemeId.toTokens(): BoardBoxTokens = when (this) {
    BoardThemeId.CLASSIC -> BoardBoxTokens(
        themeId = this,
        colorScheme = lightColorScheme(
            primary = Color(0xFF1F7A52),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFD2F4E1),
            onPrimaryContainer = Color(0xFF0A3320),
            secondary = Color(0xFFC76D2C),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFFFE5CF),
            onSecondaryContainer = Color(0xFF452006),
            tertiary = Color(0xFFD99B26),
            onTertiary = Color(0xFF2B1C00),
            background = Color(0xFFFAF5EA),
            onBackground = Color(0xFF241E16),
            surface = Color(0xFFFFFCF5),
            onSurface = Color(0xFF241E16),
            surfaceVariant = Color(0xFFF1E7D5),
            onSurfaceVariant = Color(0xFF5C5040),
            outline = Color(0xFFCBB89D),
            error = Color(0xFFC93434)
        ),
        backgroundGradientStart = Color(0xFFFDF8EE),
        backgroundGradientEnd = Color(0xFFF2E7D3),
        cardGradientStart = Color(0xFFFFFFFF),
        cardGradientEnd = Color(0xFFF9F0DF),
        boardSurface = Color(0xFFFFFAF0),
        boardCellLight = Color(0xFFFDF3DF),
        boardCellDark = Color(0xFFD5B083),
        boardBorder = Color(0xFF9C6B3B),
        glowAccent = Color(0xFFE09F2D),
        playerColors = listOf(Color(0xFFE5484D), Color(0xFF2574DB), Color(0xFF24995C), Color(0xFFE59B1B)),
        cardCornerRadius = 20.dp,
        buttonCornerRadius = 14.dp,
        frameBorderWidth = 2.5.dp
    )

    BoardThemeId.CYBERPUNK -> BoardBoxTokens(
        themeId = this,
        colorScheme = lightColorScheme(
            primary = Color(0xFF008FB8),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFCFF6FF),
            onPrimaryContainer = Color(0xFF003242),
            secondary = Color(0xFFD92B7A),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFFFD9EC),
            onSecondaryContainer = Color(0xFF4E082A),
            tertiary = Color(0xFF6B4CE6),
            onTertiary = Color(0xFFFFFFFF),
            background = Color(0xFFF1FAFF),
            onBackground = Color(0xFF132236),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF132236),
            surfaceVariant = Color(0xFFE2F2FA),
            onSurfaceVariant = Color(0xFF3E566E),
            outline = Color(0xFF97C5DB),
            error = Color(0xFFD13254)
        ),
        backgroundGradientStart = Color(0xFFF4FBFF),
        backgroundGradientEnd = Color(0xFFE4F0FF),
        cardGradientStart = Color(0xFFFFFFFF),
        cardGradientEnd = Color(0xFFEEF7FF),
        boardSurface = Color(0xFFF9FDFF),
        boardCellLight = Color(0xFFEBF9FF),
        boardCellDark = Color(0xFF9BD9EB),
        boardBorder = Color(0xFF199DC2),
        glowAccent = Color(0xFFFF4092),
        playerColors = listOf(Color(0xFF0099C7), Color(0xFFE63783), Color(0xFF7B4CE0), Color(0xFF19A974)),
        cardCornerRadius = 20.dp,
        buttonCornerRadius = 14.dp,
        frameBorderWidth = 2.5.dp
    )

    BoardThemeId.NOSTALGIA -> BoardBoxTokens(
        themeId = this,
        colorScheme = lightColorScheme(
            primary = Color(0xFFD45D36),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFFFE0D3),
            onPrimaryContainer = Color(0xFF461706),
            secondary = Color(0xFF287C82),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFCDECEF),
            onSecondaryContainer = Color(0xFF072D30),
            tertiary = Color(0xFFDEA226),
            onTertiary = Color(0xFF2B1C00),
            background = Color(0xFFFDF6E5),
            onBackground = Color(0xFF2F261D),
            surface = Color(0xFFFFFBF2),
            onSurface = Color(0xFF2F261D),
            surfaceVariant = Color(0xFFF3E5C8),
            onSurfaceVariant = Color(0xFF615342),
            outline = Color(0xFFD1BD99),
            error = Color(0xFFC4332B)
        ),
        backgroundGradientStart = Color(0xFFFFFAEC),
        backgroundGradientEnd = Color(0xFFF4E4C6),
        cardGradientStart = Color(0xFFFFFCF6),
        cardGradientEnd = Color(0xFFFAF0D8),
        boardSurface = Color(0xFFFFF8EA),
        boardCellLight = Color(0xFFFFFBF0),
        boardCellDark = Color(0xFFD6B484),
        boardBorder = Color(0xFF8C663D),
        glowAccent = Color(0xFFD45D36),
        playerColors = listOf(Color(0xFFD94A38), Color(0xFF2B7A78), Color(0xFFE5A022), Color(0xFF3E68C7)),
        cardCornerRadius = 18.dp,
        buttonCornerRadius = 12.dp,
        frameBorderWidth = 2.5.dp
    )

    BoardThemeId.SPACE -> BoardBoxTokens(
        themeId = this,
        colorScheme = lightColorScheme(
            primary = Color(0xFF3B73E0),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFDCE8FF),
            onPrimaryContainer = Color(0xFF0D2861),
            secondary = Color(0xFF7D56D9),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFECE3FF),
            onSecondaryContainer = Color(0xFF2B1663),
            tertiary = Color(0xFF169E8C),
            onTertiary = Color(0xFFFFFFFF),
            background = Color(0xFFF2F6FF),
            onBackground = Color(0xFF19223B),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF19223B),
            surfaceVariant = Color(0xFFE4ECFA),
            onSurfaceVariant = Color(0xFF475675),
            outline = Color(0xFFA7BBE0),
            error = Color(0xFFD43952)
        ),
        backgroundGradientStart = Color(0xFFF4F8FF),
        backgroundGradientEnd = Color(0xFFE5EBFF),
        cardGradientStart = Color(0xFFFFFFFF),
        cardGradientEnd = Color(0xFFF0F4FF),
        boardSurface = Color(0xFFF8FAFF),
        boardCellLight = Color(0xFFEDF3FF),
        boardCellDark = Color(0xFFB4C8F2),
        boardBorder = Color(0xFF5881D8),
        glowAccent = Color(0xFF7D56D9),
        playerColors = listOf(Color(0xFF3B73E0), Color(0xFFE55377), Color(0xFF169E8C), Color(0xFFE09F1F)),
        cardCornerRadius = 22.dp,
        buttonCornerRadius = 16.dp,
        frameBorderWidth = 2.5.dp
    )

    BoardThemeId.WESTERN -> BoardBoxTokens(
        themeId = this,
        colorScheme = lightColorScheme(
            primary = Color(0xFFA8511C),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFFCE0CB),
            onPrimaryContainer = Color(0xFF3B1702),
            secondary = Color(0xFFC98324),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFFFEAC9),
            onSecondaryContainer = Color(0xFF3E2400),
            tertiary = Color(0xFF3E7D5C),
            onTertiary = Color(0xFFFFFFFF),
            background = Color(0xFFFAF0E1),
            onBackground = Color(0xFF2D1E13),
            surface = Color(0xFFFFF8EE),
            onSurface = Color(0xFF2D1E13),
            surfaceVariant = Color(0xFFF0DEC5),
            onSurfaceVariant = Color(0xFF614732),
            outline = Color(0xFFC29E7A),
            error = Color(0xFFBD2D2D)
        ),
        backgroundGradientStart = Color(0xFFFBF3E6),
        backgroundGradientEnd = Color(0xFFEED9BC),
        cardGradientStart = Color(0xFFFFFAF2),
        cardGradientEnd = Color(0xFFF6E7D1),
        boardSurface = Color(0xFFFFF5E8),
        boardCellLight = Color(0xFFF9E5CA),
        boardCellDark = Color(0xFFC68A59),
        boardBorder = Color(0xFF8C532B),
        glowAccent = Color(0xFFD68D2C),
        playerColors = listOf(Color(0xFFC93B2B), Color(0xFF2A6F97), Color(0xFF3A7D44), Color(0xFFD98A1A)),
        cardCornerRadius = 16.dp,
        buttonCornerRadius = 12.dp,
        frameBorderWidth = 2.5.dp
    )

    BoardThemeId.RELIGIOUS -> BoardBoxTokens(
        themeId = this,
        colorScheme = lightColorScheme(
            primary = Color(0xFF0E7A7A),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFCFF2F0),
            onPrimaryContainer = Color(0xFF042D2D),
            secondary = Color(0xFFB88D32),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFFAEECC),
            onSecondaryContainer = Color(0xFF342404),
            tertiary = Color(0xFF2E6295),
            onTertiary = Color(0xFFFFFFFF),
            background = Color(0xFFF4FAF8),
            onBackground = Color(0xFF142826),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF142826),
            surfaceVariant = Color(0xFFE2F0EC),
            onSurfaceVariant = Color(0xFF3E5753),
            outline = Color(0xFF9AC0B9),
            error = Color(0xFFBA2B24)
        ),
        backgroundGradientStart = Color(0xFFF6FBFA),
        backgroundGradientEnd = Color(0xFFE2F2EE),
        cardGradientStart = Color(0xFFFFFFFF),
        cardGradientEnd = Color(0xFFEEF7F4),
        boardSurface = Color(0xFFFAFEFD),
        boardCellLight = Color(0xFFF2F9F7),
        boardCellDark = Color(0xFF6AB5B3),
        boardBorder = Color(0xFFB88D32),
        glowAccent = Color(0xFFB88D32),
        playerColors = listOf(Color(0xFF0E7C7B), Color(0xFFC2922B), Color(0xFF2E5A88), Color(0xFF2A8C55)),
        cardCornerRadius = 22.dp,
        buttonCornerRadius = 16.dp,
        frameBorderWidth = 2.5.dp
    )

    BoardThemeId.MILITARY -> BoardBoxTokens(
        themeId = this,
        colorScheme = lightColorScheme(
            primary = Color(0xFF4D6B2A),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFE0EDC9),
            onPrimaryContainer = Color(0xFF1D2C0B),
            secondary = Color(0xFFC87F1E),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFFFE7C2),
            onSecondaryContainer = Color(0xFF3B2200),
            tertiary = Color(0xFF2F7D6E),
            onTertiary = Color(0xFFFFFFFF),
            background = Color(0xFFF4F6EE),
            onBackground = Color(0xFF22291A),
            surface = Color(0xFFFCFDF8),
            onSurface = Color(0xFF22291A),
            surfaceVariant = Color(0xFFE5EAD9),
            onSurfaceVariant = Color(0xFF4F5943),
            outline = Color(0xFFA9B596),
            error = Color(0xFFC43A2F)
        ),
        backgroundGradientStart = Color(0xFFF7F9F1),
        backgroundGradientEnd = Color(0xFFE7EDE0),
        cardGradientStart = Color(0xFFFFFFFF),
        cardGradientEnd = Color(0xFFF1F4E8),
        boardSurface = Color(0xFFF9FBF3),
        boardCellLight = Color(0xFFEDF2E1),
        boardCellDark = Color(0xFF9EB37E),
        boardBorder = Color(0xFF567332),
        glowAccent = Color(0xFFD68A24),
        playerColors = listOf(Color(0xFF4D6B2A), Color(0xFFD68A24), Color(0xFF2E79B5), Color(0xFFC9443A)),
        cardCornerRadius = 16.dp,
        buttonCornerRadius = 12.dp,
        frameBorderWidth = 2.5.dp
    )

    BoardThemeId.POST_APOCALYPTIC -> BoardBoxTokens(
        themeId = this,
        colorScheme = lightColorScheme(
            primary = Color(0xFFD65E24),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFFFE0D1),
            onPrimaryContainer = Color(0xFF471904),
            secondary = Color(0xFF54737D),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFD8E6EA),
            onSecondaryContainer = Color(0xFF17272C),
            tertiary = Color(0xFFC4982D),
            onTertiary = Color(0xFF2E2200),
            background = Color(0xFFFAF3EC),
            onBackground = Color(0xFF2E221A),
            surface = Color(0xFFFFFAF5),
            onSurface = Color(0xFF2E221A),
            surfaceVariant = Color(0xFFF0E2D4),
            onSurfaceVariant = Color(0xFF634E3F),
            outline = Color(0xFFC7AA92),
            error = Color(0xFFC93434)
        ),
        backgroundGradientStart = Color(0xFFFCF6EE),
        backgroundGradientEnd = Color(0xFFF0DFCE),
        cardGradientStart = Color(0xFFFFFCF7),
        cardGradientEnd = Color(0xFFF5E9DC),
        boardSurface = Color(0xFFFFF8F0),
        boardCellLight = Color(0xFFF9EBDC),
        boardCellDark = Color(0xFFCE9E79),
        boardBorder = Color(0xFFB35728),
        glowAccent = Color(0xFFD65E24),
        playerColors = listOf(Color(0xFFD65E24), Color(0xFF39839C), Color(0xFFC4982D), Color(0xFF3E8E5A)),
        cardCornerRadius = 16.dp,
        buttonCornerRadius = 12.dp,
        frameBorderWidth = 2.5.dp
    )

    BoardThemeId.GIRLS_FANTASY -> BoardBoxTokens(
        themeId = this,
        colorScheme = lightColorScheme(
            primary = Color(0xFFC93B8E),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFFFDAF0),
            onPrimaryContainer = Color(0xFF47062C),
            secondary = Color(0xFF7E52CF),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFEDE0FF),
            onSecondaryContainer = Color(0xFF2B105C),
            tertiary = Color(0xFF269B9B),
            onTertiary = Color(0xFFFFFFFF),
            background = Color(0xFFFFF5FA),
            onBackground = Color(0xFF2D1727),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF2D1727),
            surfaceVariant = Color(0xFFFBE6F3),
            onSurfaceVariant = Color(0xFF69485E),
            outline = Color(0xFFDCB0CD),
            error = Color(0xFFC22152)
        ),
        backgroundGradientStart = Color(0xFFFFF7FB),
        backgroundGradientEnd = Color(0xFFFBE6F6),
        cardGradientStart = Color(0xFFFFFFFF),
        cardGradientEnd = Color(0xFFFDF0F8),
        boardSurface = Color(0xFFFFFAFD),
        boardCellLight = Color(0xFFFFF2FA),
        boardCellDark = Color(0xFFE6A5CF),
        boardBorder = Color(0xFFC94B97),
        glowAccent = Color(0xFF8B5CD9),
        playerColors = listOf(Color(0xFFE03E92), Color(0xFF7E52CF), Color(0xFF22A699), Color(0xFFF09937)),
        cardCornerRadius = 24.dp,
        buttonCornerRadius = 18.dp,
        frameBorderWidth = 2.5.dp
    )

    BoardThemeId.BOYS_FANTASY -> BoardBoxTokens(
        themeId = this,
        colorScheme = lightColorScheme(
            primary = Color(0xFF1D74D9),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFD6EAFF),
            onPrimaryContainer = Color(0xFF062952),
            secondary = Color(0xFFE08D19),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFFFE9C4),
            onSecondaryContainer = Color(0xFF3D2300),
            tertiary = Color(0xFF1B9E6E),
            onTertiary = Color(0xFFFFFFFF),
            background = Color(0xFFF2F8FF),
            onBackground = Color(0xFF142238),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF142238),
            surfaceVariant = Color(0xFFE2EEFC),
            onSurfaceVariant = Color(0xFF425675),
            outline = Color(0xFF9EC0EB),
            error = Color(0xFFD6384A)
        ),
        backgroundGradientStart = Color(0xFFF5FAFF),
        backgroundGradientEnd = Color(0xFFE3EFFF),
        cardGradientStart = Color(0xFFFFFFFF),
        cardGradientEnd = Color(0xFFEEF5FF),
        boardSurface = Color(0xFFFAFCFF),
        boardCellLight = Color(0xFFECF4FF),
        boardCellDark = Color(0xFF96BDF0),
        boardBorder = Color(0xFF2B7CE0),
        glowAccent = Color(0xFFF09B24),
        playerColors = listOf(Color(0xFF1D74D9), Color(0xFFE58C17), Color(0xFFE54858), Color(0xFF1B9E6E)),
        cardCornerRadius = 22.dp,
        buttonCornerRadius = 16.dp,
        frameBorderWidth = 2.5.dp
    )

    BoardThemeId.TITAN -> BoardBoxTokens(
        themeId = this,
        colorScheme = lightColorScheme(
            primary = Color(0xFFC92C3A),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFFFDAD9),
            onPrimaryContainer = Color(0xFF45060C),
            secondary = Color(0xFFC78916),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFFFEAC2),
            onSecondaryContainer = Color(0xFF382300),
            tertiary = Color(0xFF2B6FA3),
            onTertiary = Color(0xFFFFFFFF),
            background = Color(0xFFF6F6FA),
            onBackground = Color(0xFF1D202B),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF1D202B),
            surfaceVariant = Color(0xFFE9EAF2),
            onSurfaceVariant = Color(0xFF4D5166),
            outline = Color(0xFFB3B7C9),
            error = Color(0xFFBA1A1A)
        ),
        backgroundGradientStart = Color(0xFFF9F9FC),
        backgroundGradientEnd = Color(0xFFEBECEF),
        cardGradientStart = Color(0xFFFFFFFF),
        cardGradientEnd = Color(0xFFF3F4F8),
        boardSurface = Color(0xFFFAFAFC),
        boardCellLight = Color(0xFFF2F3F8),
        boardCellDark = Color(0xFFB5BACD),
        boardBorder = Color(0xFFC92C3A),
        glowAccent = Color(0xFFD6941B),
        playerColors = listOf(Color(0xFFC92C3A), Color(0xFFD6941B), Color(0xFF2B6FA3), Color(0xFF279965)),
        cardCornerRadius = 18.dp,
        buttonCornerRadius = 12.dp,
        frameBorderWidth = 2.5.dp
    )
}
