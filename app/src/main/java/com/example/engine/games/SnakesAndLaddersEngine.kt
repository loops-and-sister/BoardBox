package com.example.engine.games

import com.example.engine.core.*
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

/**
 * Snakes and Ladders (مار و پله):
 * 1..100 board (0 = off-board start).
 * Fair random dice 1..6 ONLY — bots NEVER manipulate dice rolls!
 */
data class SnakesAndLaddersState(
    override val players: List<GamePlayerConfig>,
    override val currentPlayerIndex: Int = 0,
    override val turnId: Long = 1L,
    override val stateVersion: Long = 1L,
    override val status: MatchStatus = MatchStatus.IN_PROGRESS,
    override val result: GameResult? = null,
    override val moveCount: Int = 0,
    val positions: List<Int> = List(players.size) { 0 },
    val exactFinish: Boolean = true,
    val lastDice: Int? = null,
    val lastTrail: List<Int> = emptyList(),
    val lastEventFa: String = "برای شروع تاس بیندازید."
) : GameState {
    override val gameId: GameId = GameId.SNAKES_AND_LADDERS

    override fun toJson(): JSONObject = JSONObject().apply {
        put("gameId", gameId.id)
        put("players", JSONArray().apply { players.forEach { put(it.toJson()) } })
        put("currentPlayerIndex", currentPlayerIndex)
        put("turnId", turnId)
        put("stateVersion", stateVersion)
        put("status", status.name)
        if (result != null) put("result", result.toJson())
        put("moveCount", moveCount)
        put("positions", JSONArray(positions))
        put("exactFinish", exactFinish)
        if (lastDice != null) put("lastDice", lastDice)
        put("lastTrail", JSONArray(lastTrail))
        put("lastEventFa", lastEventFa)
    }
}

data class SnakesAndLaddersAction(
    override val playerIndex: Int,
    val fixedDice: Int? = null
) : GameAction {
    override fun toJson(): JSONObject = JSONObject().apply {
        put("playerIndex", playerIndex)
        if (fixedDice != null) put("fixedDice", fixedDice)
    }
}

class SnakesAndLaddersRules : GameRules<SnakesAndLaddersState, SnakesAndLaddersAction> {
    companion object {
        val LADDERS = mapOf(
            4 to 25,
            13 to 46,
            33 to 49,
            42 to 63,
            50 to 69,
            62 to 81,
            74 to 92,
            80 to 99
        )
        val SNAKES = mapOf(
            27 to 5,
            40 to 3,
            43 to 18,
            54 to 31,
            66 to 45,
            76 to 58,
            89 to 53,
            97 to 78
        )
    }

    override fun validate(state: SnakesAndLaddersState, action: SnakesAndLaddersAction): ActionValidation {
        if (state.status != MatchStatus.IN_PROGRESS) return ActionValidation.Invalid("بازی پایان یافته است.")
        if (action.playerIndex != state.currentPlayerIndex) return ActionValidation.Invalid("نوبت شما نیست.")
        return ActionValidation.Valid
    }

    override fun legalActions(state: SnakesAndLaddersState, playerIndex: Int): List<SnakesAndLaddersAction> {
        if (state.status != MatchStatus.IN_PROGRESS || state.currentPlayerIndex != playerIndex) return emptyList()
        return listOf(SnakesAndLaddersAction(playerIndex))
    }

    override fun isTerminal(state: SnakesAndLaddersState): Boolean = state.positions.any { it == 100 }

    override fun computeResult(state: SnakesAndLaddersState): GameResult? {
        val winner = state.positions.indexOfFirst { it == 100 }
        if (winner == -1) return null
        val scores = state.positions.mapIndexed { idx, pos -> idx to pos }.toMap()
        return GameResult(
            winnerIndices = listOf(winner),
            isDraw = false,
            scores = scores,
            reasonFa = "${state.players[winner].name} به خانه ۱۰۰ رسید و برنده شد!"
        )
    }
}

class SnakesAndLaddersEngine : GameEngine<SnakesAndLaddersState, SnakesAndLaddersAction> {
    override val gameId: GameId = GameId.SNAKES_AND_LADDERS
    override val rules = SnakesAndLaddersRules()

    override fun createInitialState(config: GameMatchConfig, seed: Long): SnakesAndLaddersState {
        return SnakesAndLaddersState(
            players = config.players,
            exactFinish = config.snakesExactFinish
        )
    }

    override fun applyAction(state: SnakesAndLaddersState, action: SnakesAndLaddersAction): SnakesAndLaddersState {
        require(rules.validate(state, action) is ActionValidation.Valid)
        // Strictly fair random 1..6 dice
        val dice = (action.fixedDice ?: Random.nextInt(1, 7)).coerceIn(1, 6)
        val curPos = state.positions[action.playerIndex]
        val candidate = curPos + dice

        val trail = mutableListOf<Int>()
        var landed = curPos
        val eventText: String
        if (candidate > 100) {
            if (state.exactFinish) {
                landed = curPos
                eventText = "${state.players[action.playerIndex].name} عدد $dice آورد ولی برای ۱۰۰ عدد دقیق لازم است."
            } else {
                landed = 100 - (candidate - 100)
                trail.addAll((curPos + 1)..100)
                trail.addAll((99 downTo landed))
                eventText = "${state.players[action.playerIndex].name} عدد $dice آورد و به خانه $landed برگشت."
            }
        } else {
            landed = candidate
            trail.addAll((curPos + 1)..landed)
            eventText = "${state.players[action.playerIndex].name} با تاس $dice به خانه $landed رفت."
        }

        var finalPos = landed
        var finalEvent = eventText
        SnakesAndLaddersRules.LADDERS[landed]?.let { top ->
            finalPos = top
            trail.add(top)
            finalEvent = "${state.players[action.playerIndex].name} با نردبان از $landed به $top صعود کرد!"
        }
        SnakesAndLaddersRules.SNAKES[landed]?.let { tail ->
            finalPos = tail
            trail.add(tail)
            finalEvent = "${state.players[action.playerIndex].name} نیش مار را خورد و از $landed به $tail سقوط کرد!"
        }

        val nextPositions = state.positions.toMutableList().apply { this[action.playerIndex] = finalPos }
        val bonusRoll = dice == 6 && finalPos < 100
        val nextPlayer = if (bonusRoll) state.currentPlayerIndex else (state.currentPlayerIndex + 1) % state.players.size

        val intermediate = state.copy(
            positions = nextPositions,
            currentPlayerIndex = nextPlayer,
            lastDice = dice,
            lastTrail = trail,
            lastEventFa = if (bonusRoll) "$finalEvent (جایزه ۶: تاس مجدد)" else finalEvent,
            moveCount = state.moveCount + 1,
            turnId = state.turnId + 1,
            stateVersion = state.stateVersion + 1
        )
        val result = rules.computeResult(intermediate)
        return if (result != null) intermediate.copy(status = MatchStatus.FINISHED, result = result)
        else intermediate
    }

    override fun stateFromJson(json: JSONObject): SnakesAndLaddersState {
        val pArr = json.getJSONArray("players")
        val players = List(pArr.length()) { GamePlayerConfig.fromJson(pArr.getJSONObject(it)) }
        val posArr = json.getJSONArray("positions")
        val tArr = json.getJSONArray("lastTrail")
        return SnakesAndLaddersState(
            players = players,
            currentPlayerIndex = json.getInt("currentPlayerIndex"),
            turnId = json.getLong("turnId"),
            stateVersion = json.getLong("stateVersion"),
            status = MatchStatus.valueOf(json.getString("status")),
            result = if (json.has("result")) GameResult.fromJson(json.getJSONObject("result")) else null,
            moveCount = json.getInt("moveCount"),
            positions = List(posArr.length()) { posArr.getInt(it) },
            exactFinish = json.optBoolean("exactFinish", true),
            lastDice = if (json.has("lastDice")) json.getInt("lastDice") else null,
            lastTrail = List(tArr.length()) { tArr.getInt(it) },
            lastEventFa = json.optString("lastEventFa", "")
        )
    }

    override fun actionFromJson(json: JSONObject): SnakesAndLaddersAction =
        SnakesAndLaddersAction(
            playerIndex = json.getInt("playerIndex"),
            fixedDice = if (json.has("fixedDice")) json.getInt("fixedDice") else null
        )
}

class SnakesAndLaddersBotController : BotController<SnakesAndLaddersState, SnakesAndLaddersAction> {
    /**
     * Strictly uses fair random dice roll (no dice manipulation at any level!).
     */
    override suspend fun chooseAction(
        state: SnakesAndLaddersState,
        playerIndex: Int,
        level: Int
    ): SnakesAndLaddersAction? {
        if (state.status != MatchStatus.IN_PROGRESS || state.currentPlayerIndex != playerIndex) return null
        return SnakesAndLaddersAction(playerIndex = playerIndex, fixedDice = null)
    }
}
