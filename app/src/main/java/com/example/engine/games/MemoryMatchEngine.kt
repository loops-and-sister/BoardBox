package com.example.engine.games

import com.example.engine.core.*
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

/**
 * Memory Match (بازی حافظه):
 * Phase 1 (previewRemaining): cards shown face-up for memorization!
 * Phase 2: players flip 2 cards; matching pair keeps them open + grants +1 score & bonus turn!
 * Tracks revealedIndicesSeen (which cards have actually been revealed during the game) so bots
 * only use genuinely observed public flips (never cheat by reading hidden symbols!).
 */
data class MemoryMatchState(
    override val players: List<GamePlayerConfig>,
    override val currentPlayerIndex: Int = 0,
    override val turnId: Long = 1L,
    override val stateVersion: Long = 1L,
    override val status: MatchStatus = MatchStatus.IN_PROGRESS,
    override val result: GameResult? = null,
    override val moveCount: Int = 0,
    val symbols: List<Int> = emptyList(), // length 16, 20, or 24
    val matched: List<Boolean> = emptyList(),
    val flippedIndices: List<Int> = emptyList(), // 0, 1, or 2 currently flipped
    val peekPhase: Boolean = true,
    val scores: List<Int> = List(players.size) { 0 },
    val attempts: List<Int> = List(players.size) { 0 },
    val observedMemory: Map<Int, Int> = emptyMap() // cardIndex -> symbolId observed during play
) : GameState {
    override val gameId: GameId = GameId.MEMORY_MATCH

    override fun maskForPlayer(viewerIndex: Int): GameState {
        // Hide unflipped & unmatched symbols during remote sync unless in peekPhase
        val maskedSymbols = symbols.mapIndexed { idx, sym ->
            if (peekPhase || matched[idx] || idx in flippedIndices) sym else -1
        }
        return copy(symbols = maskedSymbols)
    }

    override fun toJson(): JSONObject = JSONObject().apply {
        put("gameId", gameId.id)
        put("players", JSONArray().apply { players.forEach { put(it.toJson()) } })
        put("currentPlayerIndex", currentPlayerIndex)
        put("turnId", turnId)
        put("stateVersion", stateVersion)
        put("status", status.name)
        if (result != null) put("result", result.toJson())
        put("moveCount", moveCount)
        put("symbols", JSONArray(symbols))
        put("matched", JSONArray(matched))
        put("flippedIndices", JSONArray(flippedIndices))
        put("peekPhase", peekPhase)
        put("scores", JSONArray(scores))
        put("attempts", JSONArray(attempts))
        put("observedMemory", JSONObject().apply { observedMemory.forEach { (k, v) -> put(k.toString(), v) } })
    }
}

sealed interface MemoryMatchAction : GameAction {
    data class FinishPeek(override val playerIndex: Int) : MemoryMatchAction {
        override fun toJson(): JSONObject = JSONObject().apply {
            put("type", "finish_peek")
            put("playerIndex", playerIndex)
        }
    }

    data class FlipCard(override val playerIndex: Int, val cardIndex: Int) : MemoryMatchAction {
        override fun toJson(): JSONObject = JSONObject().apply {
            put("type", "flip")
            put("playerIndex", playerIndex)
            put("cardIndex", cardIndex)
        }
    }

    data class ResolveMismatch(override val playerIndex: Int) : MemoryMatchAction {
        override fun toJson(): JSONObject = JSONObject().apply {
            put("type", "resolve")
            put("playerIndex", playerIndex)
        }
    }
}

class MemoryMatchRules : GameRules<MemoryMatchState, MemoryMatchAction> {
    override fun validate(state: MemoryMatchState, action: MemoryMatchAction): ActionValidation {
        if (state.status != MatchStatus.IN_PROGRESS) return ActionValidation.Invalid("بازی پایان یافته است.")
        return when (action) {
            is MemoryMatchAction.FinishPeek -> {
                if (!state.peekPhase) ActionValidation.Invalid("زمان مرور تمام شده است.") else ActionValidation.Valid
            }
            is MemoryMatchAction.ResolveMismatch -> {
                if (state.flippedIndices.size != 2) ActionValidation.Invalid("کارت‌های ناسازگاری باز نیستند.") else ActionValidation.Valid
            }
            is MemoryMatchAction.FlipCard -> {
                if (state.peekPhase) return ActionValidation.Invalid("در حال نمایش اولیه کارت‌ها هستید.")
                if (action.playerIndex != state.currentPlayerIndex) return ActionValidation.Invalid("نوبت شما نیست.")
                if (state.flippedIndices.size >= 2) return ActionValidation.Invalid("منتظر بسته شدن دو کارت قبلی بمانید.")
                if (action.cardIndex !in state.symbols.indices) return ActionValidation.Invalid("کارت نامعتبر است.")
                if (state.matched[action.cardIndex] || action.cardIndex in state.flippedIndices) {
                    return ActionValidation.Invalid("این کارت قبلاً باز شده است.")
                }
                ActionValidation.Valid
            }
        }
    }

    override fun legalActions(state: MemoryMatchState, playerIndex: Int): List<MemoryMatchAction> {
        if (state.status != MatchStatus.IN_PROGRESS) return emptyList()
        if (state.peekPhase) return listOf(MemoryMatchAction.FinishPeek(playerIndex))
        if (state.flippedIndices.size == 2) return listOf(MemoryMatchAction.ResolveMismatch(state.currentPlayerIndex))
        if (state.currentPlayerIndex != playerIndex) return emptyList()
        return state.symbols.indices
            .filter { !state.matched[it] && it !in state.flippedIndices }
            .map { MemoryMatchAction.FlipCard(playerIndex, it) }
    }

    override fun isTerminal(state: MemoryMatchState): Boolean = state.matched.isNotEmpty() && state.matched.all { it }

    override fun computeResult(state: MemoryMatchState): GameResult? {
        if (!isTerminal(state)) return null
        val maxScore = state.scores.maxOrNull() ?: 0
        val winners = state.scores.indices.filter { state.scores[it] == maxScore }
        val scoreMap = state.scores.mapIndexed { idx, s -> idx to s }.toMap()
        val isDraw = winners.size > 1
        val reason = if (state.players.size == 1) {
            "تمام جفت‌ها در ${state.attempts[0]} حرکت پیدا شدند!"
        } else if (isDraw) {
            "بازی حافظه با امتیاز برابر $maxScore مساوی شد!"
        } else {
            "${state.players[winners.first()].name} با $maxScore جفت برنده شد!"
        }
        return GameResult(winners, isDraw, scoreMap, reason)
    }
}

class MemoryMatchEngine : GameEngine<MemoryMatchState, MemoryMatchAction> {
    override val gameId: GameId = GameId.MEMORY_MATCH
    override val rules = MemoryMatchRules()

    override fun createInitialState(config: GameMatchConfig, seed: Long): MemoryMatchState {
        val pairCount = when (config.boardSize) {
            4 -> 8
            5 -> 10
            else -> 12
        }
        val rng = Random(seed)
        val deck = ((0 until pairCount) + (0 until pairCount)).shuffled(rng)
        return MemoryMatchState(
            players = config.players,
            symbols = deck,
            matched = List(deck.size) { false },
            peekPhase = true
        )
    }

    override fun applyAction(state: MemoryMatchState, action: MemoryMatchAction): MemoryMatchState {
        require(rules.validate(state, action) is ActionValidation.Valid)
        return when (action) {
            is MemoryMatchAction.FinishPeek -> state.copy(
                peekPhase = false,
                turnId = state.turnId + 1,
                stateVersion = state.stateVersion + 1
            )

            is MemoryMatchAction.ResolveMismatch -> {
                val nextPlayer = (state.currentPlayerIndex + 1) % state.players.size
                state.copy(
                    flippedIndices = emptyList(),
                    currentPlayerIndex = nextPlayer,
                    turnId = state.turnId + 1,
                    stateVersion = state.stateVersion + 1
                )
            }

            is MemoryMatchAction.FlipCard -> {
                val nextFlipped = state.flippedIndices + action.cardIndex
                val nextObserved = state.observedMemory.toMutableMap().apply {
                    if (state.symbols[action.cardIndex] >= 0) {
                        put(action.cardIndex, state.symbols[action.cardIndex])
                    }
                }
                if (nextFlipped.size == 2) {
                    val i1 = nextFlipped[0]
                    val i2 = nextFlipped[1]
                    val nextAttempts = state.attempts.toMutableList().apply {
                        this[action.playerIndex] = this[action.playerIndex] + 1
                    }
                    if (state.symbols[i1] == state.symbols[i2]) {
                        val nextMatched = state.matched.toMutableList().apply {
                            this[i1] = true
                            this[i2] = true
                        }
                        val nextScores = state.scores.toMutableList().apply {
                            this[action.playerIndex] = this[action.playerIndex] + 1
                        }
                        val intermediate = state.copy(
                            matched = nextMatched,
                            flippedIndices = emptyList(),
                            scores = nextScores,
                            attempts = nextAttempts,
                            observedMemory = nextObserved - i1 - i2,
                            moveCount = state.moveCount + 1,
                            turnId = state.turnId + 1,
                            stateVersion = state.stateVersion + 1
                        )
                        val res = rules.computeResult(intermediate)
                        if (res != null) intermediate.copy(status = MatchStatus.FINISHED, result = res) else intermediate
                    } else {
                        state.copy(
                            flippedIndices = nextFlipped,
                            attempts = nextAttempts,
                            observedMemory = nextObserved,
                            moveCount = state.moveCount + 1,
                            turnId = state.turnId + 1,
                            stateVersion = state.stateVersion + 1
                        )
                    }
                } else {
                    state.copy(
                        flippedIndices = nextFlipped,
                        observedMemory = nextObserved,
                        moveCount = state.moveCount + 1,
                        turnId = state.turnId + 1,
                        stateVersion = state.stateVersion + 1
                    )
                }
            }
        }
    }

    override fun stateFromJson(json: JSONObject): MemoryMatchState {
        val pArr = json.getJSONArray("players")
        val players = List(pArr.length()) { GamePlayerConfig.fromJson(pArr.getJSONObject(it)) }
        val symArr = json.getJSONArray("symbols")
        val mArr = json.getJSONArray("matched")
        val fArr = json.getJSONArray("flippedIndices")
        val sArr = json.getJSONArray("scores")
        val aArr = json.getJSONArray("attempts")
        val obsObj = json.optJSONObject("observedMemory")
        val obs = mutableMapOf<Int, Int>()
        obsObj?.keys()?.forEach { k -> obs[k.toInt()] = obsObj.getInt(k) }

        return MemoryMatchState(
            players = players,
            currentPlayerIndex = json.getInt("currentPlayerIndex"),
            turnId = json.getLong("turnId"),
            stateVersion = json.getLong("stateVersion"),
            status = MatchStatus.valueOf(json.getString("status")),
            result = if (json.has("result")) GameResult.fromJson(json.getJSONObject("result")) else null,
            moveCount = json.getInt("moveCount"),
            symbols = List(symArr.length()) { symArr.getInt(it) },
            matched = List(mArr.length()) { mArr.getBoolean(it) },
            flippedIndices = List(fArr.length()) { fArr.getInt(it) },
            peekPhase = json.optBoolean("peekPhase", false),
            scores = List(sArr.length()) { sArr.getInt(it) },
            attempts = List(aArr.length()) { aArr.getInt(it) },
            observedMemory = obs
        )
    }

    override fun actionFromJson(json: JSONObject): MemoryMatchAction {
        val p = json.getInt("playerIndex")
        return when (json.getString("type")) {
            "finish_peek" -> MemoryMatchAction.FinishPeek(p)
            "resolve" -> MemoryMatchAction.ResolveMismatch(p)
            else -> MemoryMatchAction.FlipCard(p, json.getInt("cardIndex"))
        }
    }
}

class MemoryMatchBotController(
    private val rules: MemoryMatchRules = MemoryMatchRules()
) : BotController<MemoryMatchState, MemoryMatchAction> {

    /**
     * Bots ONLY read `observedMemory` (cards revealed during actual turns), never hidden unseen cards!
     */
    override suspend fun chooseAction(
        state: MemoryMatchState,
        playerIndex: Int,
        level: Int
    ): MemoryMatchAction? {
        if (state.status != MatchStatus.IN_PROGRESS) return null
        if (state.peekPhase) return null
        if (state.flippedIndices.size == 2) return MemoryMatchAction.ResolveMismatch(state.currentPlayerIndex)
        if (state.currentPlayerIndex != playerIndex) return null

        val unflipped = state.symbols.indices.filter { !state.matched[it] && it !in state.flippedIndices }
        if (unflipped.isEmpty()) return null

        val lvl = level.coerceIn(1, 3)
        val recallChance = when (lvl) {
            1 -> 0.25f
            2 -> 0.60f
            else -> 0.92f
        }

        // If 1 card is already flipped, look up its symbol in observedMemory
        if (state.flippedIndices.size == 1) {
            val firstIdx = state.flippedIndices[0]
            val firstSym = state.observedMemory[firstIdx]
            if (firstSym != null && Random.nextFloat() < recallChance) {
                val matchIdx = unflipped.firstOrNull { state.observedMemory[it] == firstSym }
                if (matchIdx != null) return MemoryMatchAction.FlipCard(playerIndex, matchIdx)
            }
            val unknown = unflipped.filter { it !in state.observedMemory }
            val pick = if (unknown.isNotEmpty()) unknown.random() else unflipped.random()
            return MemoryMatchAction.FlipCard(playerIndex, pick)
        }

        // Choosing 1st card: check if we remember any complete pair in observedMemory
        if (Random.nextFloat() < recallChance) {
            val bySym = unflipped.filter { it in state.observedMemory }
                .groupBy { state.observedMemory[it]!! }
            val knownPair = bySym.values.firstOrNull { it.size >= 2 }
            if (knownPair != null) {
                return MemoryMatchAction.FlipCard(playerIndex, knownPair.first())
            }
        }
        val unknown = unflipped.filter { it !in state.observedMemory }
        val pick = if (lvl >= 2 && unknown.isNotEmpty()) unknown.random() else unflipped.random()
        return MemoryMatchAction.FlipCard(playerIndex, pick)
    }
}
