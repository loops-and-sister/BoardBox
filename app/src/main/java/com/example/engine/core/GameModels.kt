package com.example.engine.core

import org.json.JSONArray
import org.json.JSONObject

enum class GameId(val id: String) {
    LUDO("ludo"),
    SNAKES_AND_LADDERS("snakes_and_ladders"),
    TIC_TAC_TOE("tic_tac_toe"),
    DOTS_AND_BOXES("dots_and_boxes"),
    CHESS("chess"),
    CHECKERS("checkers"),
    REVERSI("reversi"),
    ROCK_PAPER_SCISSORS("rock_paper_scissors"),
    MEMORY_MATCH("memory_match"),
    LIGHT_CONNECT("light_connect");

    companion object {
        fun fromId(id: String): GameId = entries.first { it.id == id }
    }
}

enum class MatchStatus {
    IN_PROGRESS,
    PAUSED,
    FINISHED
}

data class GamePlayerConfig(
    val index: Int,
    val id: String,
    val name: String,
    val isBot: Boolean = false,
    val botLevel: Int = 1,
    val colorIndex: Int = index,
    val avatarPathOrBase64: String? = null
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("index", index)
        put("id", id)
        put("name", name)
        put("isBot", isBot)
        put("botLevel", botLevel)
        put("colorIndex", colorIndex)
        if (avatarPathOrBase64 != null) put("avatar", avatarPathOrBase64)
    }

    companion object {
        fun fromJson(obj: JSONObject): GamePlayerConfig = GamePlayerConfig(
            index = obj.getInt("index"),
            id = obj.getString("id"),
            name = obj.getString("name"),
            isBot = obj.optBoolean("isBot", false),
            botLevel = obj.optInt("botLevel", 1),
            colorIndex = obj.optInt("colorIndex", obj.getInt("index")),
            avatarPathOrBase64 = if (obj.has("avatar")) obj.getString("avatar") else null
        )
    }
}

data class GameMatchConfig(
    val gameId: GameId,
    val players: List<GamePlayerConfig>,
    val boardSize: Int = 4, // Dots & Boxes (3,4,5), Memory (4,5,6)
    val chessClockSeconds: Int = 0, // 0 = no clock
    val chessIncrementSeconds: Int = 0,
    val lightConnectLevel: Int = 1, // 1..12
    val bestMovesForLevel: Int? = null,
    val targetRoundsOrScore: Int = 5, // RPS rounds (3,5,7,9)
    val snakesExactFinish: Boolean = true,
    val checkersForcedCaptures: Boolean = true,
    val checkersAllowDraws: Boolean = true
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("gameId", gameId.id)
        put("players", JSONArray().apply { players.forEach { put(it.toJson()) } })
        put("boardSize", boardSize)
        put("chessClockSeconds", chessClockSeconds)
        put("chessIncrementSeconds", chessIncrementSeconds)
        put("lightConnectLevel", lightConnectLevel)
        if (bestMovesForLevel != null) put("bestMovesForLevel", bestMovesForLevel)
        put("targetRoundsOrScore", targetRoundsOrScore)
        put("snakesExactFinish", snakesExactFinish)
        put("checkersForcedCaptures", checkersForcedCaptures)
        put("checkersAllowDraws", checkersAllowDraws)
    }

    companion object {
        fun fromJson(obj: JSONObject): GameMatchConfig {
            val arr = obj.getJSONArray("players")
            val players = List(arr.length()) { i -> GamePlayerConfig.fromJson(arr.getJSONObject(i)) }
            return GameMatchConfig(
                gameId = GameId.fromId(obj.getString("gameId")),
                players = players,
                boardSize = obj.optInt("boardSize", 4),
                chessClockSeconds = obj.optInt("chessClockSeconds", 0),
                chessIncrementSeconds = obj.optInt("chessIncrementSeconds", 0),
                lightConnectLevel = obj.optInt("lightConnectLevel", 1),
                bestMovesForLevel = if (obj.has("bestMovesForLevel")) obj.getInt("bestMovesForLevel") else null,
                targetRoundsOrScore = obj.optInt("targetRoundsOrScore", 5),
                snakesExactFinish = obj.optBoolean("snakesExactFinish", true),
                checkersForcedCaptures = obj.optBoolean("checkersForcedCaptures", true),
                checkersAllowDraws = obj.optBoolean("checkersAllowDraws", true)
            )
        }
    }
}

data class GameDefinition(
    val id: GameId,
    val titleFa: String,
    val titleEn: String,
    val categoryFa: String,
    val summaryFa: String,
    val minPlayers: Int,
    val maxPlayers: Int,
    val maxBotLevels: Int,
    val supportsBots: Boolean,
    val supportsLocalMultiplayer: Boolean,
    val supportsHostMigration: Boolean,
    val hasHiddenInformation: Boolean
)

data class GameResult(
    val winnerIndices: List<Int>,
    val isDraw: Boolean,
    val scores: Map<Int, Int>,
    val reasonFa: String
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("winners", JSONArray(winnerIndices))
        put("isDraw", isDraw)
        put("scores", JSONObject().apply {
            scores.forEach { (k, v) -> put(k.toString(), v) }
        })
        put("reasonFa", reasonFa)
    }

    companion object {
        fun fromJson(obj: JSONObject): GameResult {
            val wArr = obj.getJSONArray("winners")
            val winners = List(wArr.length()) { wArr.getInt(it) }
            val sObj = obj.getJSONObject("scores")
            val scores = mutableMapOf<Int, Int>()
            sObj.keys().forEach { k -> scores[k.toInt()] = sObj.getInt(k) }
            return GameResult(
                winnerIndices = winners,
                isDraw = obj.optBoolean("isDraw", false),
                scores = scores,
                reasonFa = obj.optString("reasonFa", "")
            )
        }
    }
}

interface GameAction {
    val playerIndex: Int
    fun toJson(): JSONObject
}

interface GameState {
    val gameId: GameId
    val players: List<GamePlayerConfig>
    val currentPlayerIndex: Int
    val turnId: Long
    val stateVersion: Long
    val status: MatchStatus
    val result: GameResult?
    val moveCount: Int

    fun maskForPlayer(viewerIndex: Int): GameState = this
    fun toJson(): JSONObject
}

sealed class ActionValidation {
    data object Valid : ActionValidation()
    data class Invalid(val reasonFa: String) : ActionValidation()
}

interface GameRules<S : GameState, A : GameAction> {
    fun validate(state: S, action: A): ActionValidation
    fun legalActions(state: S, playerIndex: Int): List<A>
    fun isTerminal(state: S): Boolean
    fun computeResult(state: S): GameResult?
}

interface GameEngine<S : GameState, A : GameAction> {
    val gameId: GameId
    val rules: GameRules<S, A>
    fun createInitialState(config: GameMatchConfig, seed: Long = System.currentTimeMillis()): S
    fun applyAction(state: S, action: A): S
    fun stateFromJson(json: JSONObject): S
    fun actionFromJson(json: JSONObject): A
}

interface BotController<S : GameState, A : GameAction> {
    suspend fun chooseAction(state: S, playerIndex: Int, level: Int): A?
}

data class TutorialStep(
    val sectionTitleFa: String,
    val titleFa: String,
    val bodyFa: String,
    val exampleBoardNoteFa: String,
    val interactivePromptFa: String? = null
)

interface TutorialController {
    val gameId: GameId
    val steps: List<TutorialStep>
}

interface MultiplayerController<S : GameState, A : GameAction> {
    val gameId: GameId
    val supportsHostMigration: Boolean
    fun sanitizeStateForClient(state: S, clientPlayerIndex: Int): JSONObject =
        state.maskForPlayer(clientPlayerIndex).toJson()
    fun validateRemoteAction(engine: GameEngine<S, A>, state: S, action: A): ActionValidation =
        engine.rules.validate(state, action)
}

class DefaultMultiplayerController<S : GameState, A : GameAction>(
    override val gameId: GameId,
    override val supportsHostMigration: Boolean
) : MultiplayerController<S, A>
