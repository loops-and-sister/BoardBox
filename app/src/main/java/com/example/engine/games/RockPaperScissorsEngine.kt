package com.example.engine.games

import com.example.engine.core.*
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

enum class RpsChoice(val titleFa: String) {
    ROCK("سنگ"),
    PAPER("کاغذ"),
    SCISSORS("قیچی");

    fun beats(other: RpsChoice): Boolean = when (this) {
        ROCK -> other == SCISSORS
        PAPER -> other == ROCK
        SCISSORS -> other == PAPER
    }
}

data class RpsRoundRecord(
    val roundNumber: Int,
    val p0Choice: RpsChoice,
    val p1Choice: RpsChoice,
    val winnerIndex: Int? // null = tie
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("roundNumber", roundNumber)
        put("p0", p0Choice.name)
        put("p1", p1Choice.name)
        if (winnerIndex != null) put("winner", winnerIndex)
    }

    companion object {
        fun fromJson(obj: JSONObject): RpsRoundRecord = RpsRoundRecord(
            roundNumber = obj.getInt("roundNumber"),
            p0Choice = RpsChoice.valueOf(obj.getString("p0")),
            p1Choice = RpsChoice.valueOf(obj.getString("p1")),
            winnerIndex = if (obj.has("winner")) obj.getInt("winner") else null
        )
    }
}

data class RockPaperScissorsState(
    override val players: List<GamePlayerConfig>,
    override val currentPlayerIndex: Int = 0,
    override val turnId: Long = 1L,
    override val stateVersion: Long = 1L,
    override val status: MatchStatus = MatchStatus.IN_PROGRESS,
    override val result: GameResult? = null,
    override val moveCount: Int = 0,
    val totalRounds: Int = 5,
    val currentRound: Int = 1,
    val scores: List<Int> = listOf(0, 0),
    val pendingChoices: List<RpsChoice?> = listOf(null, null),
    val history: List<RpsRoundRecord> = emptyList(),
    val maskedHiddenPicks: Boolean = false
) : GameState {
    override val gameId: GameId = GameId.ROCK_PAPER_SCISSORS

    /**
     * Never leak an opponent's unrevealed simultaneous pick over LAN!
     */
    override fun maskForPlayer(viewerIndex: Int): GameState {
        val masked = pendingChoices.mapIndexed { idx, choice ->
            if (idx == viewerIndex || status == MatchStatus.FINISHED) choice else null
        }
        return copy(pendingChoices = masked, maskedHiddenPicks = true)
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
        put("totalRounds", totalRounds)
        put("currentRound", currentRound)
        put("scores", JSONArray(scores))
        put("pendingChoices", JSONArray().apply {
            pendingChoices.forEach { put(it?.name ?: JSONObject.NULL) }
        })
        put("history", JSONArray().apply { history.forEach { put(it.toJson()) } })
    }
}

data class RockPaperScissorsAction(
    override val playerIndex: Int,
    val choice: RpsChoice
) : GameAction {
    override fun toJson(): JSONObject = JSONObject().apply {
        put("playerIndex", playerIndex)
        put("choice", choice.name)
    }
}

class RockPaperScissorsRules : GameRules<RockPaperScissorsState, RockPaperScissorsAction> {
    override fun validate(state: RockPaperScissorsState, action: RockPaperScissorsAction): ActionValidation {
        if (state.status != MatchStatus.IN_PROGRESS) return ActionValidation.Invalid("مسابقه به پایان رسیده است.")
        if (action.playerIndex !in 0..1) return ActionValidation.Invalid("بازیکن نامعتبر است.")
        if (state.pendingChoices[action.playerIndex] != null) {
            return ActionValidation.Invalid("انتخاب این مرحله قبلاً ثبت شده است.")
        }
        return ActionValidation.Valid
    }

    override fun legalActions(state: RockPaperScissorsState, playerIndex: Int): List<RockPaperScissorsAction> {
        if (state.status != MatchStatus.IN_PROGRESS || playerIndex !in 0..1) return emptyList()
        if (state.pendingChoices[playerIndex] != null) return emptyList()
        return RpsChoice.entries.map { RockPaperScissorsAction(playerIndex, it) }
    }

    override fun isTerminal(state: RockPaperScissorsState): Boolean {
        val neededToWin = (state.totalRounds / 2) + 1
        return state.scores[0] >= neededToWin || state.scores[1] >= neededToWin || state.currentRound > state.totalRounds
    }

    override fun computeResult(state: RockPaperScissorsState): GameResult? {
        if (!isTerminal(state)) return null
        val s0 = state.scores[0]
        val s1 = state.scores[1]
        val map = mapOf(0 to s0, 1 to s1)
        return when {
            s0 > s1 -> GameResult(listOf(0), false, map, "${state.players[0].name} با امتیاز $s0 بر $s1 برنده شد!")
            s1 > s0 -> GameResult(listOf(1), false, map, "${state.players[1].name} با امتیاز $s1 بر $s0 برنده شد!")
            else -> GameResult(emptyList(), true, map, "مسابقه در امتیاز $s0-$s1 مساوی شد!")
        }
    }
}

class RockPaperScissorsEngine : GameEngine<RockPaperScissorsState, RockPaperScissorsAction> {
    override val gameId: GameId = GameId.ROCK_PAPER_SCISSORS
    override val rules = RockPaperScissorsRules()

    override fun createInitialState(config: GameMatchConfig, seed: Long): RockPaperScissorsState {
        val rounds = config.targetRoundsOrScore.coerceIn(3, 11)
        return RockPaperScissorsState(
            players = config.players.take(2),
            totalRounds = rounds
        )
    }

    override fun applyAction(state: RockPaperScissorsState, action: RockPaperScissorsAction): RockPaperScissorsState {
        require(rules.validate(state, action) is ActionValidation.Valid)
        val updatedPending = state.pendingChoices.toMutableList().apply {
            this[action.playerIndex] = action.choice
        }

        val p0Pick = updatedPending[0]
        val p1Pick = updatedPending[1]
        if (p0Pick != null && p1Pick != null) {
            val winner = when {
                p0Pick.beats(p1Pick) -> 0
                p1Pick.beats(p0Pick) -> 1
                else -> null
            }
            val nextScores = state.scores.toMutableList()
            if (winner != null) nextScores[winner] = nextScores[winner] + 1
            val record = RpsRoundRecord(state.currentRound, p0Pick, p1Pick, winner)
            val nextRound = if (winner == null) state.currentRound else state.currentRound + 1

            val intermediate = state.copy(
                scores = nextScores,
                pendingChoices = listOf(null, null),
                history = state.history + record,
                currentRound = nextRound,
                currentPlayerIndex = 0,
                moveCount = state.moveCount + 1,
                turnId = state.turnId + 1,
                stateVersion = state.stateVersion + 1
            )
            val result = rules.computeResult(intermediate)
            return if (result != null) intermediate.copy(status = MatchStatus.FINISHED, result = result)
            else intermediate
        }

        return state.copy(
            pendingChoices = updatedPending,
            currentPlayerIndex = 1 - action.playerIndex,
            moveCount = state.moveCount + 1,
            turnId = state.turnId + 1,
            stateVersion = state.stateVersion + 1
        )
    }

    override fun stateFromJson(json: JSONObject): RockPaperScissorsState {
        val pArr = json.getJSONArray("players")
        val players = List(pArr.length()) { GamePlayerConfig.fromJson(pArr.getJSONObject(it)) }
        val sArr = json.getJSONArray("scores")
        val pendArr = json.getJSONArray("pendingChoices")
        val hArr = json.getJSONArray("history")
        return RockPaperScissorsState(
            players = players,
            currentPlayerIndex = json.getInt("currentPlayerIndex"),
            turnId = json.getLong("turnId"),
            stateVersion = json.getLong("stateVersion"),
            status = MatchStatus.valueOf(json.getString("status")),
            result = if (json.has("result")) GameResult.fromJson(json.getJSONObject("result")) else null,
            moveCount = json.getInt("moveCount"),
            totalRounds = json.getInt("totalRounds"),
            currentRound = json.getInt("currentRound"),
            scores = List(sArr.length()) { sArr.getInt(it) },
            pendingChoices = List(pendArr.length()) { i ->
                if (pendArr.isNull(i)) null else RpsChoice.valueOf(pendArr.getString(i))
            },
            history = List(hArr.length()) { RpsRoundRecord.fromJson(hArr.getJSONObject(it)) }
        )
    }

    override fun actionFromJson(json: JSONObject): RockPaperScissorsAction =
        RockPaperScissorsAction(json.getInt("playerIndex"), RpsChoice.valueOf(json.getString("choice")))
}

class RockPaperScissorsBotController(
    private val rules: RockPaperScissorsRules = RockPaperScissorsRules()
) : BotController<RockPaperScissorsState, RockPaperScissorsAction> {

    private fun counter(choice: RpsChoice): RpsChoice = when (choice) {
        RpsChoice.ROCK -> RpsChoice.PAPER
        RpsChoice.PAPER -> RpsChoice.SCISSORS
        RpsChoice.SCISSORS -> RpsChoice.ROCK
    }

    /**
     * Uses only revealed round history (never reads pending hidden opponent pick!).
     * Levels 1..12 progress from pure random -> simple habit repeat -> win-stay/lose-shift -> Markov order-1/2 + frequency prediction.
     */
    override suspend fun chooseAction(
        state: RockPaperScissorsState,
        playerIndex: Int,
        level: Int
    ): RockPaperScissorsAction? {
        if (rules.legalActions(state, playerIndex).isEmpty()) return null
        val lvl = level.coerceIn(1, 12)
        val oppHistory = state.history.map { if (playerIndex == 0) it.p1Choice else it.p0Choice }

        val pick = when {
            lvl <= 2 || oppHistory.isEmpty() -> RpsChoice.entries.random()
            lvl <= 5 -> {
                val lastRecord = state.history.last()
                val oppWonLast = lastRecord.winnerIndex == (1 - playerIndex)
                val oppLast = oppHistory.last()
                val predicted = if (oppWonLast) oppLast else counter(oppLast)
                val accuracy = 0.38f + lvl * 0.06f
                if (Random.nextFloat() < accuracy) counter(predicted) else RpsChoice.entries.random()
            }
            lvl <= 9 -> {
                val last = oppHistory.last()
                val transitions = mutableMapOf<RpsChoice, Int>()
                for (i in 0 until oppHistory.size - 1) {
                    if (oppHistory[i] == last) {
                        val next = oppHistory[i + 1]
                        transitions[next] = (transitions[next] ?: 0) + 1
                    }
                }
                val predicted = transitions.maxByOrNull { it.value }?.key
                    ?: oppHistory.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
                    ?: RpsChoice.entries.random()
                val accuracy = 0.52f + (lvl - 5) * 0.06f
                if (Random.nextFloat() < accuracy) counter(predicted) else RpsChoice.entries.random()
            }
            else -> {
                // Order-2 pattern matching + weighted recency frequency
                val predicted = if (oppHistory.size >= 3) {
                    val a = oppHistory[oppHistory.size - 2]
                    val b = oppHistory.last()
                    val order2 = mutableMapOf<RpsChoice, Int>()
                    for (i in 0 until oppHistory.size - 2) {
                        if (oppHistory[i] == a && oppHistory[i + 1] == b) {
                            val next = oppHistory[i + 2]
                            order2[next] = (order2[next] ?: 0) + 2
                        }
                    }
                    order2.maxByOrNull { it.value }?.key
                        ?: oppHistory.takeLast(5).groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
                        ?: counter(oppHistory.last())
                } else {
                    oppHistory.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
                        ?: RpsChoice.entries.random()
                }
                val accuracy = when (lvl) {
                    10 -> 0.78f
                    11 -> 0.84f
                    else -> 0.90f
                }
                if (Random.nextFloat() < accuracy) counter(predicted) else RpsChoice.entries.random()
            }
        }
        return RockPaperScissorsAction(playerIndex, pick)
    }
}
