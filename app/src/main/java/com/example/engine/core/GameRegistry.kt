package com.example.engine.core

import com.example.engine.games.*

object GameRegistry {
    val definitions: List<GameDefinition> = listOf(
        GameDefinition(
            id = GameId.LUDO,
            titleFa = "منچ",
            titleEn = "Ludo",
            categoryFa = "تاس و مسابقه",
            summaryFa = "۲ تا ۴ بازیکن، ۴ مهره، خانه‌های امن و زدن مهره حریف",
            minPlayers = 2,
            maxPlayers = 4,
            maxBotLevels = 3,
            supportsBots = true,
            supportsLocalMultiplayer = true,
            supportsHostMigration = true,
            hasHiddenInformation = false
        ),
        GameDefinition(
            id = GameId.SNAKES_AND_LADDERS,
            titleFa = "مار و پله",
            titleEn = "Snakes & Ladders",
            categoryFa = "تاس و سرگرمی",
            summaryFa = "۲ تا ۴ بازیکن با تاس کاملاً عادلانه، نردبان‌ها و مارها",
            minPlayers = 2,
            maxPlayers = 4,
            maxBotLevels = 3,
            supportsBots = true,
            supportsLocalMultiplayer = true,
            supportsHostMigration = true,
            hasHiddenInformation = false
        ),
        GameDefinition(
            id = GameId.TIC_TAC_TOE,
            titleFa = "دوز",
            titleEn = "Tic-Tac-Toe",
            categoryFa = "فکری سریع",
            summaryFa = "صفحه ۳×۳ کلاسیک با بات ۱۲ سطحی شکست‌ناپذیر",
            minPlayers = 2,
            maxPlayers = 2,
            maxBotLevels = 12,
            supportsBots = true,
            supportsLocalMultiplayer = true,
            supportsHostMigration = true,
            hasHiddenInformation = false
        ),
        GameDefinition(
            id = GameId.DOTS_AND_BOXES,
            titleFa = "نقطه و خط",
            titleEn = "Dots & Boxes",
            categoryFa = "استراتژیک",
            summaryFa = "اندازه صفحه قابل انتخاب، تشکیل مربع و بات ۱۲ سطحی",
            minPlayers = 2,
            maxPlayers = 4,
            maxBotLevels = 12,
            supportsBots = true,
            supportsLocalMultiplayer = true,
            supportsHostMigration = true,
            hasHiddenInformation = false
        ),
        GameDefinition(
            id = GameId.CHESS,
            titleFa = "شطرنج",
            titleEn = "Chess",
            categoryFa = "استراتژی کلاسیک",
            summaryFa = "قوانین کامل، قلعه، آن‌پاسان، ساعت اختیاری و مرور حرکات",
            minPlayers = 2,
            maxPlayers = 2,
            maxBotLevels = 12,
            supportsBots = true,
            supportsLocalMultiplayer = true,
            supportsHostMigration = true,
            hasHiddenInformation = false
        ),
        GameDefinition(
            id = GameId.CHECKERS,
            titleFa = "چکرز",
            titleEn = "Checkers",
            categoryFa = "استراتژی",
            summaryFa = "صفحه ۸×۸، زدن اجباری و چندگانه، شاه‌شدن و بات ۱۲ سطحی",
            minPlayers = 2,
            maxPlayers = 2,
            maxBotLevels = 12,
            supportsBots = true,
            supportsLocalMultiplayer = true,
            supportsHostMigration = true,
            hasHiddenInformation = false
        ),
        GameDefinition(
            id = GameId.REVERSI,
            titleFa = "ریورسی",
            titleEn = "Reversi / Othello",
            categoryFa = "استراتژی",
            summaryFa = "محاصره و برگرداندن مهره‌ها روی صفحه ۸×۸ با بات ۱۲ سطحی",
            minPlayers = 2,
            maxPlayers = 2,
            maxBotLevels = 12,
            supportsBots = true,
            supportsLocalMultiplayer = true,
            supportsHostMigration = true,
            hasHiddenInformation = false
        ),
        GameDefinition(
            id = GameId.ROCK_PAPER_SCISSORS,
            titleFa = "سنگ، کاغذ، قیچی",
            titleEn = "Rock Paper Scissors",
            categoryFa = "واکنش و پیش‌بینی",
            summaryFa = "انتخاب مخفی هم‌زمان، مسابقه چنددوری و بات تحلیل‌گر ۱۲ سطحی",
            minPlayers = 2,
            maxPlayers = 2,
            maxBotLevels = 12,
            supportsBots = true,
            supportsLocalMultiplayer = true,
            supportsHostMigration = false,
            hasHiddenInformation = true
        ),
        GameDefinition(
            id = GameId.MEMORY_MATCH,
            titleFa = "بازی حافظه",
            titleEn = "Memory Match",
            categoryFa = "تمرکز و حافظه",
            summaryFa = "نمایش اولیه کارت‌ها، پیدا کردن جفت‌ها، زمان‌سنج و رقابت با بات",
            minPlayers = 1,
            maxPlayers = 4,
            maxBotLevels = 3,
            supportsBots = true,
            supportsLocalMultiplayer = true,
            supportsHostMigration = false,
            hasHiddenInformation = true
        ),
        GameDefinition(
            id = GameId.LIGHT_CONNECT,
            titleFa = "اتصال لامپ‌ها",
            titleEn = "Light Connect",
            categoryFa = "معمای مسیر و منطق",
            summaryFa = "وصل کردن جفت‌های هم‌رنگ با مسیرهای پیوسته بدون تقاطع در ۱۲ مرحله",
            minPlayers = 1,
            maxPlayers = 1,
            maxBotLevels = 0,
            supportsBots = false,
            supportsLocalMultiplayer = false,
            supportsHostMigration = false,
            hasHiddenInformation = false
        )
    )

    private val definitionMap = definitions.associateBy { it.id }

    val ludoEngine = LudoEngine()
    val snakesEngine = SnakesAndLaddersEngine()
    val ticTacToeEngine = TicTacToeEngine()
    val dotsEngine = DotsAndBoxesEngine()
    val chessEngine = ChessEngine()
    val checkersEngine = CheckersEngine()
    val reversiEngine = ReversiEngine()
    val rpsEngine = RockPaperScissorsEngine()
    val memoryEngine = MemoryMatchEngine()
    val lightConnectEngine = LightConnectEngine()

    private val engines: Map<GameId, GameEngine<*, *>> = mapOf(
        GameId.LUDO to ludoEngine,
        GameId.SNAKES_AND_LADDERS to snakesEngine,
        GameId.TIC_TAC_TOE to ticTacToeEngine,
        GameId.DOTS_AND_BOXES to dotsEngine,
        GameId.CHESS to chessEngine,
        GameId.CHECKERS to checkersEngine,
        GameId.REVERSI to reversiEngine,
        GameId.ROCK_PAPER_SCISSORS to rpsEngine,
        GameId.MEMORY_MATCH to memoryEngine,
        GameId.LIGHT_CONNECT to lightConnectEngine
    )

    private val bots: Map<GameId, BotController<*, *>> = mapOf(
        GameId.LUDO to LudoBotController(),
        GameId.SNAKES_AND_LADDERS to SnakesAndLaddersBotController(),
        GameId.TIC_TAC_TOE to TicTacToeBotController(),
        GameId.DOTS_AND_BOXES to DotsAndBoxesBotController(),
        GameId.CHESS to ChessBotController(chessEngine),
        GameId.CHECKERS to CheckersBotController(checkersEngine),
        GameId.REVERSI to ReversiBotController(),
        GameId.ROCK_PAPER_SCISSORS to RockPaperScissorsBotController(),
        GameId.MEMORY_MATCH to MemoryMatchBotController()
    )

    fun definition(id: GameId): GameDefinition = definitionMap.getValue(id)

    @Suppress("UNCHECKED_CAST")
    fun <S : GameState, A : GameAction> engine(id: GameId): GameEngine<S, A> =
        engines.getValue(id) as GameEngine<S, A>

    @Suppress("UNCHECKED_CAST")
    fun <S : GameState, A : GameAction> bot(id: GameId): BotController<S, A>? =
        bots[id] as? BotController<S, A>

    fun tutorial(id: GameId): TutorialController = GameTutorials.forGame(id)

    @Suppress("UNCHECKED_CAST")
    fun <S : GameState, A : GameAction> multiplayer(id: GameId): MultiplayerController<S, A> =
        DefaultMultiplayerController(id, definition(id).supportsHostMigration)
}
