package com.example.engine.games

import com.example.engine.core.*
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

/**
 * Ludo (منچ):
 * Each player (up to 4) has 4 tokens.
 * Token progress value `p`:
 *   -1 = in yard (home base)
 *   0..50 = steps along main 52-cell track from player's start offset
 *   51..55 = 5-cell colored home column (safe!)
 *   56 = reached center home (finished!)
 *
 * Player start offsets on 52-cell outer track: [0, 13, 26, 39]
 * Safe squares on outer track: 0, 8, 13, 21, 26, 34, 39, 47 (start squares + star squares)
 */
data class LudoState(
    override val players: List<GamePlayerConfig>,
    override val currentPlayerIndex: Int = 0,
    override val turnId: Long = 1L,
    override val stateVersion: Long = 1L,
    override val status: MatchStatus = MatchStatus.IN_PROGRESS,
    override val result: GameResult? = null,
    override val moveCount: Int = 0,
    val tokens: List<List<Int>> = List(players.size) { listOf(-1, -1, -1, -1) },
    val diceValue: Int? = null,
    val awaitingRoll: Boolean = true,
    val consecutiveSixes: Int = 0,
    val lastEventFa: String = "نوبت انداختن تاس است."
) : GameState {
    override val gameId: GameId = GameId.LUDO

    override fun toJson(): JSONObject = JSONObject().apply {
        put("gameId", gameId.id)
        put("players", JSONArray().apply { players.forEach { put(it.toJson()) } })
        put("currentPlayerIndex", currentPlayerIndex)
        put("turnId", turnId)
        put("stateVersion", stateVersion)
        put("status", status.name)
        if (result != null) put("result", result.toJson())
        put("moveCount", moveCount)
        put("tokens", JSONArray().apply { tokens.forEach { put(JSONArray(it)) } })
        if (diceValue != null) put("diceValue", diceValue)
        put("awaitingRoll", awaitingRoll)
        put("consecutiveSixes", consecutiveSixes)
        put("lastEventFa", lastEventFa)
    }
}

sealed interface LudoAction : GameAction {
    data class RollDice(override val playerIndex: Int, val fixedDice: Int? = null) : LudoAction {
        override fun toJson(): JSONObject = JSONObject().apply {
            put("type", "roll")
            put("playerIndex", playerIndex)
            if (fixedDice != null) put("fixedDice", fixedDice)
        }
    }

    data class MoveToken(override val playerIndex: Int, val tokenIndex: Int) : LudoAction {
        override fun toJson(): JSONObject = JSONObject().apply {
            put("type", "move")
            put("playerIndex", playerIndex)
            put("tokenIndex", tokenIndex)
        }
    }
}

class LudoRules : GameRules<LudoState, LudoAction> {
    companion object {
        val START_OFFSETS = listOf(0, 13, 26, 39)
        val SAFE_TRACK_INDICES = setOf(0, 8, 13, 21, 26, 34, 39, 47)

        fun toGlobalTrackIndex(playerCount: Int, playerIndex: Int, progress: Int): Int? {
            if (progress !in 0..50) return null
            // Use opposite corners for 2-player games (0 and 26) so players sit across from each other
            val offset = if (playerCount == 2 && playerIndex == 1) 26 else START_OFFSETS[playerIndex]
            return (offset + progress) % 52
        }

        fun canMoveToken(progress: Int, dice: Int): Boolean {
            if (progress == 56) return false
            if (progress == -1) return dice == 6
            return progress + dice <= 56
        }
    }

    override fun validate(state: LudoState, action: LudoAction): ActionValidation {
        if (state.status != MatchStatus.IN_PROGRESS) return ActionValidation.Invalid("بازی پایان یافته است.")
        if (action.playerIndex != state.currentPlayerIndex) return ActionValidation.Invalid("نوبت شما نیست.")
        return when (action) {
            is LudoAction.RollDice -> {
                if (!state.awaitingRoll) ActionValidation.Invalid("ابتدا مهره خود را حرکت دهید.")
                else ActionValidation.Valid
            }
            is LudoAction.MoveToken -> {
                if (state.awaitingRoll || state.diceValue == null) {
                    return ActionValidation.Invalid("ابتدا تاس بیندازید.")
                }
                val list = state.tokens[action.playerIndex]
                if (action.tokenIndex !in list.indices) return ActionValidation.Invalid("مهره نامعتبر است.")
                if (!canMoveToken(list[action.tokenIndex], state.diceValue)) {
                    return ActionValidation.Invalid("این مهره با عدد تاس ${state.diceValue} مجاز به حرکت نیست.")
                }
                ActionValidation.Valid
            }
        }
    }

    override fun legalActions(state: LudoState, playerIndex: Int): List<LudoAction> {
        if (state.status != MatchStatus.IN_PROGRESS || state.currentPlayerIndex != playerIndex) return emptyList()
        if (state.awaitingRoll) return listOf(LudoAction.RollDice(playerIndex))
        val dice = state.diceValue ?: return emptyList()
        return state.tokens[playerIndex].indices
            .filter { canMoveToken(state.tokens[playerIndex][it], dice) }
            .map { LudoAction.MoveToken(playerIndex, it) }
    }

    override fun isTerminal(state: LudoState): Boolean =
        state.tokens.any { list -> list.all { it == 56 } }

    override fun computeResult(state: LudoState): GameResult? {
        val winner = state.tokens.indexOfFirst { list -> list.all { it == 56 } }
        if (winner == -1) return null
        val scores = state.tokens.mapIndexed { idx, list -> idx to list.count { it == 56 } * 25 }.toMap()
        return GameResult(
            winnerIndices = listOf(winner),
            isDraw = false,
            scores = scores,
            reasonFa = "${state.players[winner].name} هر ۴ مهره را به خانه رساند و برنده شد!"
        )
    }
}

class LudoEngine : GameEngine<LudoState, LudoAction> {
    override val gameId: GameId = GameId.LUDO
    override val rules = LudoRules()

    override fun createInitialState(config: GameMatchConfig, seed: Long): LudoState {
        return LudoState(players = config.players)
    }

    override fun applyAction(state: LudoState, action: LudoAction): LudoState {
        require(rules.validate(state, action) is ActionValidation.Valid)
        return when (action) {
            is LudoAction.RollDice -> {
                val roll = (action.fixedDice ?: Random.nextInt(1, 7)).coerceIn(1, 6)
                val sixCount = if (roll == 6) state.consecutiveSixes + 1 else 0
                if (sixCount >= 3) {
                    // 3 consecutive sixes forfeits turn
                    val nextPlayer = (state.currentPlayerIndex + 1) % state.players.size
                    return state.copy(
                        diceValue = roll,
                        awaitingRoll = true,
                        consecutiveSixes = 0,
                        currentPlayerIndex = nextPlayer,
                        moveCount = state.moveCount + 1,
                        turnId = state.turnId + 1,
                        stateVersion = state.stateVersion + 1,
                        lastEventFa = "${state.players[action.playerIndex].name} سه بار پیاپی ۶ آورد و نوبتش سوخت!"
                    )
                }

                val canAnyMove = state.tokens[action.playerIndex].any { LudoRules.canMoveToken(it, roll) }
                if (!canAnyMove) {
                    val nextPlayer = if (roll == 6) state.currentPlayerIndex else (state.currentPlayerIndex + 1) % state.players.size
                    return state.copy(
                        diceValue = roll,
                        awaitingRoll = true,
                        consecutiveSixes = if (roll == 6) sixCount else 0,
                        currentPlayerIndex = nextPlayer,
                        moveCount = state.moveCount + 1,
                        turnId = state.turnId + 1,
                        stateVersion = state.stateVersion + 1,
                        lastEventFa = "${state.players[action.playerIndex].name} عدد $roll آورد ولی حرکتی ندارد."
                    )
                }

                state.copy(
                    diceValue = roll,
                    awaitingRoll = false,
                    consecutiveSixes = sixCount,
                    moveCount = state.moveCount + 1,
                    turnId = state.turnId + 1,
                    stateVersion = state.stateVersion + 1,
                    lastEventFa = "${state.players[action.playerIndex].name} عدد $roll آورد. یک مهره انتخاب کنید."
                )
            }

            is LudoAction.MoveToken -> {
                val dice = state.diceValue!!
                val nextTokens = state.tokens.map { it.toMutableList() }.toMutableList()
                val oldProgress = nextTokens[action.playerIndex][action.tokenIndex]
                val newProgress = if (oldProgress == -1) 0 else oldProgress + dice
                nextTokens[action.playerIndex][action.tokenIndex] = newProgress

                var capturedSomeone = false
                val targetGlobal = LudoRules.toGlobalTrackIndex(state.players.size, action.playerIndex, newProgress)
                if (targetGlobal != null && targetGlobal !in LudoRules.SAFE_TRACK_INDICES) {
                    for (otherP in nextTokens.indices) {
                        if (otherP == action.playerIndex) continue
                        for (tIdx in 0..3) {
                            val otherGlobal = LudoRules.toGlobalTrackIndex(state.players.size, otherP, nextTokens[otherP][tIdx])
                            if (otherGlobal == targetGlobal) {
                                nextTokens[otherP][tIdx] = -1
                                capturedSomeone = true
                            }
                        }
                    }
                }

                val reachedHome = newProgress == 56
                val bonusTurn = dice == 6 || capturedSomeone || reachedHome
                val nextPlayer = if (bonusTurn) state.currentPlayerIndex else (state.currentPlayerIndex + 1) % state.players.size
                val eventMsg = when {
                    reachedHome -> "${state.players[action.playerIndex].name} یک مهره را به خانه رساند و جایزه گرفت!"
                    capturedSomeone -> "${state.players[action.playerIndex].name} مهره حریف را زد و یک نوبت جایزه گرفت!"
                    dice == 6 -> "${state.players[action.playerIndex].name} با ۶ حرکت کرد و دوباره تاس می‌اندازد."
                    else -> "${state.players[action.playerIndex].name} حرکت کرد."
                }

                val intermediate = state.copy(
                    tokens = nextTokens,
                    awaitingRoll = true,
                    diceValue = if (bonusTurn) dice else null,
                    consecutiveSixes = if (bonusTurn) state.consecutiveSixes else 0,
                    currentPlayerIndex = nextPlayer,
                    moveCount = state.moveCount + 1,
                    turnId = state.turnId + 1,
                    stateVersion = state.stateVersion + 1,
                    lastEventFa = eventMsg
                )
                val result = rules.computeResult(intermediate)
                if (result != null) intermediate.copy(status = MatchStatus.FINISHED, result = result)
                else intermediate
            }
        }
    }

    override fun stateFromJson(json: JSONObject): LudoState {
        val pArr = json.getJSONArray("players")
        val players = List(pArr.length()) { GamePlayerConfig.fromJson(pArr.getJSONObject(it)) }
        val tArr = json.getJSONArray("tokens")
        val tokens = List(tArr.length()) { p ->
            val inner = tArr.getJSONArray(p)
            List(inner.length()) { inner.getInt(it) }
        }
        return LudoState(
            players = players,
            currentPlayerIndex = json.getInt("currentPlayerIndex"),
            turnId = json.getLong("turnId"),
            stateVersion = json.getLong("stateVersion"),
            status = MatchStatus.valueOf(json.getString("status")),
            result = if (json.has("result")) GameResult.fromJson(json.getJSONObject("result")) else null,
            moveCount = json.getInt("moveCount"),
            tokens = tokens,
            diceValue = if (json.has("diceValue")) json.getInt("diceValue") else null,
            awaitingRoll = json.getBoolean("awaitingRoll"),
            consecutiveSixes = json.optInt("consecutiveSixes", 0),
            lastEventFa = json.optString("lastEventFa", "")
        )
    }

    override fun actionFromJson(json: JSONObject): LudoAction {
        val p = json.getInt("playerIndex")
        return if (json.getString("type") == "roll") {
            LudoAction.RollDice(p, if (json.has("fixedDice")) json.getInt("fixedDice") else null)
        } else {
            LudoAction.MoveToken(p, json.getInt("tokenIndex"))
        }
    }
}

class LudoBotController(
    private val rules: LudoRules = LudoRules()
) : BotController<LudoState, LudoAction> {

    override suspend fun chooseAction(state: LudoState, playerIndex: Int, level: Int): LudoAction? {
        val legal = rules.legalActions(state, playerIndex)
        if (legal.isEmpty()) return null
        if (state.awaitingRoll) return LudoAction.RollDice(playerIndex)

        val moves = legal.filterIsInstance<LudoAction.MoveToken>()
        val dice = state.diceValue ?: return moves.firstOrNull()
        val lvl = level.coerceIn(1, 3)

        if (lvl == 1) return moves.random()

        // Level 2 & 3 evaluate capture, exiting yard, entering safe square, reaching home, and escaping threats
        return moves.maxByOrNull { act ->
            val oldP = state.tokens[playerIndex][act.tokenIndex]
            val newP = if (oldP == -1) 0 else oldP + dice
            var score = 0
            if (oldP == -1) score += 60
            if (newP == 56) score += 120
            if (newP in 51..55 && oldP <= 50) score += 70

            val targetGlobal = LudoRules.toGlobalTrackIndex(state.players.size, playerIndex, newP)
            if (targetGlobal != null) {
                if (targetGlobal in LudoRules.SAFE_TRACK_INDICES) score += 35
                // Check capture opportunity
                for (otherP in state.tokens.indices) {
                    if (otherP == playerIndex) continue
                    for (t in state.tokens[otherP]) {
                        val og = LudoRules.toGlobalTrackIndex(state.players.size, otherP, t)
                        if (og == targetGlobal && targetGlobal !in LudoRules.SAFE_TRACK_INDICES) {
                            score += 110
                        }
                    }
                }
            }
            if (lvl == 3) {
                score += newP // advance furthest piece slightly preferred if safe
                val oldGlobal = LudoRules.toGlobalTrackIndex(state.players.size, playerIndex, oldP)
                if (oldGlobal != null && oldGlobal in LudoRules.SAFE_TRACK_INDICES) {
                    score -= 15 // hesitate slightly to leave a safe star unless capturing or entering home
                }
            }
            score
        }
    }
}
