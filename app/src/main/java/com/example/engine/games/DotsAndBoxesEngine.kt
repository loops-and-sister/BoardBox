package com.example.engine.games

import com.example.engine.core.*
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

/**
 * Dots and Boxes:
 * gridSize = number of boxes per side (3, 4, or 5).
 * Horizontal lines: (gridSize + 1) rows x gridSize cols => size = (gridSize + 1) * gridSize
 * Vertical lines: gridSize rows x (gridSize + 1) cols => size = gridSize * (gridSize + 1)
 * Boxes: gridSize * gridSize (-1 = unowned, else playerIndex)
 */
data class DotsAndBoxesState(
    override val players: List<GamePlayerConfig>,
    override val currentPlayerIndex: Int = 0,
    override val turnId: Long = 1L,
    override val stateVersion: Long = 1L,
    override val status: MatchStatus = MatchStatus.IN_PROGRESS,
    override val result: GameResult? = null,
    override val moveCount: Int = 0,
    val gridSize: Int = 4,
    val hLines: List<Int> = List((gridSize + 1) * gridSize) { -1 },
    val vLines: List<Int> = List(gridSize * (gridSize + 1)) { -1 },
    val boxes: List<Int> = List(gridSize * gridSize) { -1 },
    val scores: List<Int> = List(players.size) { 0 },
    val lastLineHorizontal: Boolean? = null,
    val lastLineIndex: Int = -1
) : GameState {
    override val gameId: GameId = GameId.DOTS_AND_BOXES

    override fun toJson(): JSONObject = JSONObject().apply {
        put("gameId", gameId.id)
        put("players", JSONArray().apply { players.forEach { put(it.toJson()) } })
        put("currentPlayerIndex", currentPlayerIndex)
        put("turnId", turnId)
        put("stateVersion", stateVersion)
        put("status", status.name)
        if (result != null) put("result", result.toJson())
        put("moveCount", moveCount)
        put("gridSize", gridSize)
        put("hLines", JSONArray(hLines))
        put("vLines", JSONArray(vLines))
        put("boxes", JSONArray(boxes))
        put("scores", JSONArray(scores))
        if (lastLineHorizontal != null) put("lastLineHorizontal", lastLineHorizontal)
        put("lastLineIndex", lastLineIndex)
    }
}

data class DotsAndBoxesAction(
    override val playerIndex: Int,
    val isHorizontal: Boolean,
    val lineIndex: Int
) : GameAction {
    override fun toJson(): JSONObject = JSONObject().apply {
        put("playerIndex", playerIndex)
        put("isHorizontal", isHorizontal)
        put("lineIndex", lineIndex)
    }
}

class DotsAndBoxesRules : GameRules<DotsAndBoxesState, DotsAndBoxesAction> {
    override fun validate(state: DotsAndBoxesState, action: DotsAndBoxesAction): ActionValidation {
        if (state.status != MatchStatus.IN_PROGRESS) return ActionValidation.Invalid("بازی پایان یافته است.")
        if (action.playerIndex != state.currentPlayerIndex) return ActionValidation.Invalid("نوبت شما نیست.")
        val target = if (action.isHorizontal) state.hLines else state.vLines
        if (action.lineIndex !in target.indices) return ActionValidation.Invalid("خط نامعتبر است.")
        if (target[action.lineIndex] != -1) return ActionValidation.Invalid("این خط قبلاً کشیده شده است.")
        return ActionValidation.Valid
    }

    override fun legalActions(state: DotsAndBoxesState, playerIndex: Int): List<DotsAndBoxesAction> {
        if (state.status != MatchStatus.IN_PROGRESS || state.currentPlayerIndex != playerIndex) return emptyList()
        val list = mutableListOf<DotsAndBoxesAction>()
        state.hLines.forEachIndexed { idx, v -> if (v == -1) list.add(DotsAndBoxesAction(playerIndex, true, idx)) }
        state.vLines.forEachIndexed { idx, v -> if (v == -1) list.add(DotsAndBoxesAction(playerIndex, false, idx)) }
        return list
    }

    override fun isTerminal(state: DotsAndBoxesState): Boolean = state.boxes.none { it == -1 }

    override fun computeResult(state: DotsAndBoxesState): GameResult? {
        if (!isTerminal(state)) return null
        val maxScore = state.scores.maxOrNull() ?: 0
        val winners = state.scores.indices.filter { state.scores[it] == maxScore }
        val scoreMap = state.scores.mapIndexed { idx, s -> idx to s }.toMap()
        val isDraw = winners.size > 1
        val reason = if (isDraw) {
            "بازی با امتیاز برابر $maxScore مساوی شد!"
        } else {
            "${state.players[winners.first()].name} با $maxScore مربع برنده شد!"
        }
        return GameResult(winners, isDraw, scoreMap, reason)
    }
}

class DotsAndBoxesEngine : GameEngine<DotsAndBoxesState, DotsAndBoxesAction> {
    override val gameId: GameId = GameId.DOTS_AND_BOXES
    override val rules = DotsAndBoxesRules()

    override fun createInitialState(config: GameMatchConfig, seed: Long): DotsAndBoxesState {
        val size = config.boardSize.coerceIn(3, 5)
        return DotsAndBoxesState(
            players = config.players,
            gridSize = size
        )
    }

    override fun applyAction(state: DotsAndBoxesState, action: DotsAndBoxesAction): DotsAndBoxesState {
        require(rules.validate(state, action) is ActionValidation.Valid)
        val n = state.gridSize
        val nextH = state.hLines.toMutableList()
        val nextV = state.vLines.toMutableList()
        if (action.isHorizontal) nextH[action.lineIndex] = action.playerIndex
        else nextV[action.lineIndex] = action.playerIndex

        val nextBoxes = state.boxes.toMutableList()
        var captured = 0
        for (r in 0 until n) {
            for (c in 0 until n) {
                val bIdx = r * n + c
                if (nextBoxes[bIdx] == -1) {
                    val top = nextH[r * n + c] != -1
                    val bottom = nextH[(r + 1) * n + c] != -1
                    val left = nextV[r * (n + 1) + c] != -1
                    val right = nextV[r * (n + 1) + c + 1] != -1
                    if (top && bottom && left && right) {
                        nextBoxes[bIdx] = action.playerIndex
                        captured++
                    }
                }
            }
        }

        val nextScores = state.scores.toMutableList().apply {
            this[action.playerIndex] = this[action.playerIndex] + captured
        }
        val nextPlayer = if (captured > 0) state.currentPlayerIndex else (state.currentPlayerIndex + 1) % state.players.size
        val intermediate = state.copy(
            hLines = nextH,
            vLines = nextV,
            boxes = nextBoxes,
            scores = nextScores,
            currentPlayerIndex = nextPlayer,
            moveCount = state.moveCount + 1,
            turnId = state.turnId + 1,
            stateVersion = state.stateVersion + 1,
            lastLineHorizontal = action.isHorizontal,
            lastLineIndex = action.lineIndex
        )
        val result = rules.computeResult(intermediate)
        return if (result != null) intermediate.copy(status = MatchStatus.FINISHED, result = result)
        else intermediate
    }

    override fun stateFromJson(json: JSONObject): DotsAndBoxesState {
        val pArr = json.getJSONArray("players")
        val players = List(pArr.length()) { GamePlayerConfig.fromJson(pArr.getJSONObject(it)) }
        val hArr = json.getJSONArray("hLines")
        val vArr = json.getJSONArray("vLines")
        val bArr = json.getJSONArray("boxes")
        val sArr = json.getJSONArray("scores")
        return DotsAndBoxesState(
            players = players,
            currentPlayerIndex = json.getInt("currentPlayerIndex"),
            turnId = json.getLong("turnId"),
            stateVersion = json.getLong("stateVersion"),
            status = MatchStatus.valueOf(json.getString("status")),
            result = if (json.has("result")) GameResult.fromJson(json.getJSONObject("result")) else null,
            moveCount = json.getInt("moveCount"),
            gridSize = json.getInt("gridSize"),
            hLines = List(hArr.length()) { hArr.getInt(it) },
            vLines = List(vArr.length()) { vArr.getInt(it) },
            boxes = List(bArr.length()) { bArr.getInt(it) },
            scores = List(sArr.length()) { sArr.getInt(it) },
            lastLineHorizontal = if (json.has("lastLineHorizontal")) json.getBoolean("lastLineHorizontal") else null,
            lastLineIndex = json.optInt("lastLineIndex", -1)
        )
    }

    override fun actionFromJson(json: JSONObject): DotsAndBoxesAction =
        DotsAndBoxesAction(
            playerIndex = json.getInt("playerIndex"),
            isHorizontal = json.getBoolean("isHorizontal"),
            lineIndex = json.getInt("lineIndex")
        )
}

class DotsAndBoxesBotController(
    private val rules: DotsAndBoxesRules = DotsAndBoxesRules()
) : BotController<DotsAndBoxesState, DotsAndBoxesAction> {

    override suspend fun chooseAction(
        state: DotsAndBoxesState,
        playerIndex: Int,
        level: Int
    ): DotsAndBoxesAction? {
        val legal = rules.legalActions(state, playerIndex)
        if (legal.isEmpty()) return null
        val lvl = level.coerceIn(1, 12)

        // Level 1..2: random with tiny box preference
        if (lvl <= 2 && Random.nextFloat() < (if (lvl == 1) 0.85f else 0.55f)) {
            return legal.random()
        }

        // Analyze each candidate move: how many boxes it completes, and how many 3-sided boxes it creates for opponent
        val scoring = mutableListOf<Pair<DotsAndBoxesAction, Int>>()
        val safe = mutableListOf<DotsAndBoxesAction>()
        val risky = mutableListOf<Pair<DotsAndBoxesAction, Int>>()

        for (act in legal) {
            val (completed, createsThirdSide) = evaluateLine(state, act)
            if (completed > 0) {
                scoring.add(act to completed)
            } else if (createsThirdSide == 0) {
                safe.add(act)
            } else {
                // Estimate chain length this giveaway opens for higher levels
                val chainCost = if (lvl >= 7) estimateChainOpening(state, act) else createsThirdSide
                risky.add(act to chainCost)
            }
        }

        // Level 3..5: take scoring boxes, prefer safe, else random risky
        if (scoring.isNotEmpty()) {
            // Double-cross awareness at high levels (10..12) when no safe moves remain and chain == 2
            val bestScore = scoring.maxByOrNull { it.second }!!
            if (lvl >= 10 && safe.isEmpty() && bestScore.second == 1 && scoring.size == 1 && risky.isNotEmpty()) {
                // Standard capture unless double-dealing is advantageous
                return bestScore.first
            }
            return if (lvl >= 5) bestScore.first else scoring.random().first
        }

        if (safe.isNotEmpty()) {
            if (lvl >= 8) {
                // Prefer safe lines touching boxes with fewer existing sides (keeps board open safely)
                return safe.minByOrNull { maxAdjacentSides(state, it) } ?: safe.random()
            }
            return safe.random()
        }

        // Only risky moves remain: higher levels sacrifice the SHORTEST chain!
        return if (lvl >= 6) {
            val minRisk = risky.minOf { it.second }
            risky.filter { it.second == minRisk }.random().first
        } else {
            risky.random().first
        }
    }

    private fun boxSidesCount(h: List<Int>, v: List<Int>, n: Int, r: Int, c: Int): Int {
        var count = 0
        if (h[r * n + c] != -1) count++
        if (h[(r + 1) * n + c] != -1) count++
        if (v[r * (n + 1) + c] != -1) count++
        if (v[r * (n + 1) + c + 1] != -1) count++
        return count
    }

    private fun adjacentBoxes(n: Int, isH: Boolean, idx: Int): List<Pair<Int, Int>> {
        val list = mutableListOf<Pair<Int, Int>>()
        if (isH) {
            val r = idx / n
            val c = idx % n
            if (r > 0) list.add((r - 1) to c)
            if (r < n) list.add(r to c)
        } else {
            val r = idx / (n + 1)
            val c = idx % (n + 1)
            if (c > 0) list.add(r to (c - 1))
            if (c < n) list.add(r to c)
        }
        return list
    }

    private fun evaluateLine(state: DotsAndBoxesState, act: DotsAndBoxesAction): Pair<Int, Int> {
        val n = state.gridSize
        var completed = 0
        var creates3 = 0
        for ((r, c) in adjacentBoxes(n, act.isHorizontal, act.lineIndex)) {
            val sides = boxSidesCount(state.hLines, state.vLines, n, r, c)
            if (sides == 3) completed++
            else if (sides == 2) creates3++
        }
        return completed to creates3
    }

    private fun maxAdjacentSides(state: DotsAndBoxesState, act: DotsAndBoxesAction): Int {
        val n = state.gridSize
        return adjacentBoxes(n, act.isHorizontal, act.lineIndex)
            .maxOfOrNull { (r, c) -> boxSidesCount(state.hLines, state.vLines, n, r, c) } ?: 0
    }

    private fun estimateChainOpening(state: DotsAndBoxesState, act: DotsAndBoxesAction): Int {
        val n = state.gridSize
        val h = state.hLines.toMutableList()
        val v = state.vLines.toMutableList()
        if (act.isHorizontal) h[act.lineIndex] = 0 else v[act.lineIndex] = 0

        var chain = 0
        var changed = true
        val claimed = BooleanArray(n * n)
        while (changed) {
            changed = false
            for (r in 0 until n) {
                for (c in 0 until n) {
                    val bIdx = r * n + c
                    if (!claimed[bIdx] && state.boxes[bIdx] == -1 && boxSidesCount(h, v, n, r, c) == 3) {
                        // Fill the missing 4th edge to propagate the chain
                        if (h[r * n + c] == -1) h[r * n + c] = 0
                        if (h[(r + 1) * n + c] == -1) h[(r + 1) * n + c] = 0
                        if (v[r * (n + 1) + c] == -1) v[r * (n + 1) + c] = 0
                        if (v[r * (n + 1) + c + 1] == -1) v[r * (n + 1) + c + 1] = 0
                        claimed[bIdx] = true
                        chain++
                        changed = true
                    }
                }
            }
        }
        return chain.coerceAtLeast(1)
    }
}
