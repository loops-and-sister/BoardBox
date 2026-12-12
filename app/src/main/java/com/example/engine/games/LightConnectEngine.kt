package com.example.engine.games

import com.example.engine.core.*
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

data class LightPairDef(
    val colorIndex: Int,
    val startCell: Int,
    val endCell: Int
)

data class LightConnectLevel(
    val levelNumber: Int,
    val titleFa: String,
    val gridSize: Int,
    val pairs: List<LightPairDef>,
    val solutionPaths: List<List<Int>>
)

data class LightConnectState(
    override val players: List<GamePlayerConfig>,
    override val currentPlayerIndex: Int = 0,
    override val turnId: Long = 1L,
    override val stateVersion: Long = 1L,
    override val status: MatchStatus = MatchStatus.IN_PROGRESS,
    override val result: GameResult? = null,
    override val moveCount: Int = 0,
    val levelNumber: Int = 1,
    val totalLevels: Int = LightConnectLevels.levels.size,
    val gridSize: Int = 5,
    val pairs: List<LightPairDef> = emptyList(),
    val paths: List<List<Int>> = emptyList(), // path[colorIndex] = ordered list of cell indices
    val historyStack: List<List<List<Int>>> = emptyList(),
    val hintsUsed: Int = 0,
    val maxHints: Int = 3,
    val bestMoves: Int? = null,
    val levelCompleted: Boolean = false
) : GameState {
    override val gameId: GameId = GameId.LIGHT_CONNECT

    val connectedCount: Int
        get() = pairs.indices.count { idx -> isColorConnected(idx) }

    val completionPercent: Int
        get() {
            if (pairs.isEmpty()) return 0
            if (levelCompleted) return 100
            val pairRatio = connectedCount.toFloat() / pairs.size.toFloat()
            val occupied = paths.flatten().toSet().size
            val totalCells = (gridSize * gridSize).coerceAtLeast(1)
            val fillRatio = occupied.toFloat() / totalCells.toFloat()
            return ((pairRatio * 65f + fillRatio * 35f).toInt()).coerceIn(0, 99)
        }

    fun isColorConnected(colorIndex: Int): Boolean {
        val pair = pairs.getOrNull(colorIndex) ?: return false
        val path = paths.getOrNull(colorIndex) ?: return false
        if (path.size < 2) return false
        val firstMatches = path.first() == pair.startCell && path.last() == pair.endCell
        val reverseMatches = path.first() == pair.endCell && path.last() == pair.startCell
        return firstMatches || reverseMatches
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
        put("levelNumber", levelNumber)
        put("gridSize", gridSize)
        put("paths", JSONArray().apply {
            paths.forEach { p -> put(JSONArray(p)) }
        })
        put("hintsUsed", hintsUsed)
        if (bestMoves != null) put("bestMoves", bestMoves)
        put("levelCompleted", levelCompleted)
        put("historyStack", JSONArray().apply {
            historyStack.forEach { step ->
                put(JSONArray().apply { step.forEach { p -> put(JSONArray(p)) } })
            }
        })
    }
}

sealed class LightConnectAction : GameAction {
    data class SetPath(
        override val playerIndex: Int,
        val colorIndex: Int,
        val path: List<Int>
    ) : LightConnectAction() {
        override fun toJson(): JSONObject = JSONObject().apply {
            put("type", "SET_PATH")
            put("playerIndex", playerIndex)
            put("colorIndex", colorIndex)
            put("path", JSONArray(path))
        }
    }

    data class ClearPath(
        override val playerIndex: Int,
        val colorIndex: Int
    ) : LightConnectAction() {
        override fun toJson(): JSONObject = JSONObject().apply {
            put("type", "CLEAR_PATH")
            put("playerIndex", playerIndex)
            put("colorIndex", colorIndex)
        }
    }

    data class Undo(override val playerIndex: Int) : LightConnectAction() {
        override fun toJson(): JSONObject = JSONObject().apply {
            put("type", "UNDO")
            put("playerIndex", playerIndex)
        }
    }

    data class RestartLevel(override val playerIndex: Int) : LightConnectAction() {
        override fun toJson(): JSONObject = JSONObject().apply {
            put("type", "RESTART")
            put("playerIndex", playerIndex)
        }
    }

    data class UseHint(override val playerIndex: Int) : LightConnectAction() {
        override fun toJson(): JSONObject = JSONObject().apply {
            put("type", "HINT")
            put("playerIndex", playerIndex)
        }
    }

    data class SelectLevel(
        override val playerIndex: Int,
        val levelNumber: Int
    ) : LightConnectAction() {
        override fun toJson(): JSONObject = JSONObject().apply {
            put("type", "SELECT_LEVEL")
            put("playerIndex", playerIndex)
            put("levelNumber", levelNumber)
        }
    }
}

object LightConnectLevels {
    private fun cell(gridSize: Int, r: Int, c: Int): Int = r * gridSize + c

    private fun buildLevel(
        num: Int,
        titleFa: String,
        size: Int,
        coordsPaths: List<List<Pair<Int, Int>>>
    ): LightConnectLevel {
        val intPaths = coordsPaths.map { path -> path.map { (r, c) -> cell(size, r, c) } }
        val pairs = intPaths.mapIndexed { idx, p ->
            LightPairDef(colorIndex = idx, startCell = p.first(), endCell = p.last())
        }
        return LightConnectLevel(num, titleFa, size, pairs, intPaths)
    }

    val levels: List<LightConnectLevel> = listOf(
        // Level 1: 5x5 (4 pairs)
        buildLevel(
            1, "شروع روشن", 5,
            listOf(
                listOf(0 to 0, 0 to 1, 0 to 2, 0 to 3, 0 to 4, 1 to 4),
                listOf(1 to 0, 2 to 0, 3 to 0, 4 to 0, 4 to 1, 4 to 2),
                listOf(1 to 1, 1 to 2, 1 to 3, 2 to 3, 2 to 4, 3 to 4, 4 to 4, 4 to 3),
                listOf(2 to 2, 2 to 1, 3 to 1, 3 to 2, 3 to 3)
            )
        ),
        // Level 2: 5x5 (5 pairs)
        buildLevel(
            2, "مدار پنج‌رنگ", 5,
            listOf(
                listOf(0 to 0, 1 to 0, 2 to 0, 3 to 0, 4 to 0, 4 to 1),
                listOf(0 to 1, 0 to 2, 0 to 3, 0 to 4),
                listOf(1 to 1, 1 to 2, 2 to 2, 2 to 1, 3 to 1, 3 to 2, 4 to 2),
                listOf(1 to 3, 1 to 4, 2 to 4, 3 to 4),
                listOf(2 to 3, 3 to 3, 4 to 3, 4 to 4)
            )
        ),
        // Level 3: 5x5 (5 pairs - spiral)
        buildLevel(
            3, "مارپیچ نور", 5,
            listOf(
                listOf(0 to 2, 0 to 1, 0 to 0, 1 to 0, 2 to 0, 3 to 0, 4 to 0),
                listOf(0 to 3, 0 to 4, 1 to 4, 2 to 4, 3 to 4, 4 to 4, 4 to 3),
                listOf(1 to 1, 1 to 2, 1 to 3, 2 to 3),
                listOf(2 to 1, 3 to 1, 4 to 1, 4 to 2),
                listOf(2 to 2, 3 to 2, 3 to 3)
            )
        ),
        // Level 4: 6x6 (5 pairs)
        buildLevel(
            4, "شبکه ۶×۶ اول", 6,
            listOf(
                listOf(0 to 0, 0 to 1, 0 to 2, 0 to 3, 0 to 4, 0 to 5, 1 to 5),
                listOf(1 to 0, 2 to 0, 3 to 0, 4 to 0, 5 to 0, 5 to 1, 5 to 2),
                listOf(1 to 1, 1 to 2, 1 to 3, 1 to 4, 2 to 4, 2 to 5, 3 to 5, 4 to 5, 5 to 5),
                listOf(2 to 1, 3 to 1, 4 to 1, 4 to 2, 4 to 3, 5 to 3, 5 to 4),
                listOf(2 to 3, 2 to 2, 3 to 2, 3 to 3, 3 to 4, 4 to 4)
            )
        ),
        // Level 5: 6x6 (6 pairs)
        buildLevel(
            5, "گره رنگی", 6,
            listOf(
                listOf(0 to 1, 0 to 0, 1 to 0, 2 to 0, 3 to 0, 3 to 1),
                listOf(0 to 2, 0 to 3, 0 to 4, 0 to 5, 1 to 5, 2 to 5),
                listOf(1 to 1, 1 to 2, 2 to 2, 2 to 1),
                listOf(1 to 3, 1 to 4, 2 to 4, 2 to 3, 3 to 3, 3 to 2),
                listOf(4 to 0, 5 to 0, 5 to 1, 4 to 1, 4 to 2, 5 to 2, 5 to 3),
                listOf(3 to 4, 3 to 5, 4 to 5, 5 to 5, 5 to 4, 4 to 4, 4 to 3)
            )
        ),
        // Level 6: 6x6 (6 pairs - interleaved)
        buildLevel(
            6, "درخشش پیوسته", 6,
            listOf(
                listOf(0 to 0, 0 to 1, 1 to 1, 1 to 0, 2 to 0, 3 to 0, 4 to 0, 5 to 0),
                listOf(0 to 2, 0 to 3, 0 to 4, 0 to 5, 1 to 5, 2 to 5, 3 to 5),
                listOf(1 to 2, 1 to 3, 1 to 4, 2 to 4),
                listOf(2 to 1, 3 to 1, 4 to 1, 5 to 1, 5 to 2),
                listOf(2 to 2, 2 to 3, 3 to 3, 3 to 2, 4 to 2, 4 to 3, 5 to 3),
                listOf(3 to 4, 4 to 4, 5 to 4, 5 to 5, 4 to 5)
            )
        ),
        // Level 7: 7x7 (6 pairs)
        buildLevel(
            7, "میدان ۷×۷", 7,
            listOf(
                listOf(0 to 0, 0 to 1, 0 to 2, 0 to 3, 0 to 4, 0 to 5, 0 to 6, 1 to 6, 2 to 6),
                listOf(1 to 0, 2 to 0, 3 to 0, 4 to 0, 5 to 0, 6 to 0, 6 to 1, 6 to 2),
                listOf(1 to 1, 1 to 2, 1 to 3, 1 to 4, 1 to 5, 2 to 5, 3 to 5, 3 to 6, 4 to 6, 5 to 6, 6 to 6),
                listOf(2 to 1, 3 to 1, 4 to 1, 5 to 1, 5 to 2, 5 to 3, 6 to 3, 6 to 4, 6 to 5),
                listOf(2 to 4, 2 to 3, 2 to 2, 3 to 2, 4 to 2, 4 to 3, 3 to 3),
                listOf(3 to 4, 4 to 4, 4 to 5, 5 to 5, 5 to 4)
            )
        ),
        // Level 8: 7x7 (7 pairs - complete 49-cell coverage)
        buildLevel(
            8, "هفت چراغ", 7,
            listOf(
                listOf(0 to 2, 0 to 1, 0 to 0, 1 to 0, 2 to 0, 3 to 0, 4 to 0),
                listOf(0 to 3, 0 to 4, 0 to 5, 0 to 6, 1 to 6, 2 to 6),
                listOf(1 to 1, 1 to 2, 1 to 3, 2 to 3, 2 to 2, 2 to 1),
                listOf(1 to 4, 1 to 5, 2 to 5, 2 to 4, 3 to 4, 3 to 5, 3 to 6),
                listOf(3 to 1, 3 to 2, 3 to 3, 4 to 3, 4 to 2, 4 to 1),
                listOf(5 to 0, 6 to 0, 6 to 1, 5 to 1, 5 to 2, 6 to 2, 6 to 3, 5 to 3),
                listOf(4 to 4, 4 to 5, 4 to 6, 5 to 6, 6 to 6, 6 to 5, 6 to 4, 5 to 4, 5 to 5)
            )
        ),
        // Level 9: 7x7 (7 pairs - complete 49-cell coverage)
        buildLevel(
            9, "شبکه نورانی", 7,
            listOf(
                listOf(0 to 0, 0 to 1, 0 to 2, 0 to 3, 1 to 3, 1 to 2, 1 to 1, 1 to 0),
                listOf(0 to 4, 0 to 5, 0 to 6, 1 to 6, 2 to 6, 2 to 5, 1 to 5, 1 to 4),
                listOf(2 to 0, 3 to 0, 4 to 0, 4 to 1, 3 to 1, 2 to 1),
                listOf(2 to 2, 2 to 3, 2 to 4, 3 to 4, 3 to 3, 3 to 2),
                listOf(3 to 5, 3 to 6, 4 to 6, 4 to 5, 4 to 4, 4 to 3, 4 to 2),
                listOf(5 to 0, 6 to 0, 6 to 1, 5 to 1, 5 to 2, 6 to 2, 6 to 3, 5 to 3),
                listOf(5 to 4, 6 to 4, 6 to 5, 6 to 6, 5 to 6, 5 to 5)
            )
        ),
        // Level 10: 8x8 (7 pairs - complete 64-cell coverage)
        buildLevel(
            10, "میدان استادانه ۸×۸", 8,
            listOf(
                listOf(0 to 0, 0 to 1, 0 to 2, 0 to 3, 0 to 4, 1 to 4, 1 to 3, 1 to 2, 1 to 1, 1 to 0),
                listOf(0 to 5, 0 to 6, 0 to 7, 1 to 7, 2 to 7, 2 to 6, 1 to 6, 1 to 5),
                listOf(2 to 0, 3 to 0, 4 to 0, 5 to 0, 5 to 1, 4 to 1, 3 to 1, 2 to 1),
                listOf(2 to 2, 2 to 3, 2 to 4, 2 to 5, 3 to 5, 3 to 4, 3 to 3, 3 to 2),
                listOf(3 to 6, 3 to 7, 4 to 7, 5 to 7, 5 to 6, 4 to 6, 4 to 5, 4 to 4),
                listOf(4 to 2, 4 to 3, 5 to 3, 5 to 2, 6 to 2, 6 to 1, 6 to 0, 7 to 0, 7 to 1, 7 to 2),
                listOf(5 to 4, 5 to 5, 6 to 5, 6 to 4, 6 to 3, 7 to 3, 7 to 4, 7 to 5, 7 to 6, 7 to 7, 6 to 7, 6 to 6)
            )
        ),
        // Level 11: 8x8 (8 pairs - complete 64-cell coverage)
        buildLevel(
            11, "هشت لامپ چالش‌برانگیز", 8,
            listOf(
                listOf(0 to 3, 0 to 2, 0 to 1, 0 to 0, 1 to 0, 2 to 0, 3 to 0),
                listOf(0 to 4, 0 to 5, 0 to 6, 0 to 7, 1 to 7, 2 to 7, 3 to 7),
                listOf(1 to 1, 1 to 2, 1 to 3, 1 to 4, 1 to 5, 1 to 6, 2 to 6),
                listOf(2 to 1, 3 to 1, 4 to 1, 4 to 0, 5 to 0, 6 to 0, 7 to 0),
                listOf(2 to 2, 2 to 3, 2 to 4, 2 to 5, 3 to 5, 3 to 6, 4 to 6, 4 to 7),
                listOf(3 to 2, 3 to 3, 3 to 4, 4 to 4, 4 to 3, 4 to 2),
                listOf(5 to 1, 6 to 1, 7 to 1, 7 to 2, 6 to 2, 5 to 2, 5 to 3, 6 to 3, 7 to 3),
                listOf(4 to 5, 5 to 5, 5 to 4, 6 to 4, 7 to 4, 7 to 5, 6 to 5, 6 to 6, 5 to 6, 5 to 7, 6 to 7, 7 to 7, 7 to 6)
            )
        ),
        // Level 12: 8x8 Grand Finale (8 pairs - full 64-cell interlock)
        buildLevel(
            12, "آزمون نهایی استاد نور", 8,
            listOf(
                listOf(0 to 0, 0 to 1, 0 to 2, 0 to 3, 0 to 4, 0 to 5, 0 to 6, 0 to 7, 1 to 7),
                listOf(1 to 0, 2 to 0, 3 to 0, 4 to 0, 5 to 0, 6 to 0, 7 to 0, 7 to 1),
                listOf(1 to 1, 1 to 2, 1 to 3, 1 to 4, 1 to 5, 1 to 6, 2 to 6, 2 to 7),
                listOf(2 to 1, 3 to 1, 4 to 1, 5 to 1, 6 to 1, 6 to 2, 7 to 2),
                listOf(2 to 2, 2 to 3, 2 to 4, 2 to 5, 3 to 5, 3 to 6, 3 to 7, 4 to 7),
                listOf(3 to 2, 3 to 3, 3 to 4, 4 to 4, 4 to 3, 4 to 2, 5 to 2, 5 to 3),
                listOf(4 to 5, 4 to 6, 5 to 6, 5 to 7, 6 to 7, 7 to 7, 7 to 6, 6 to 6),
                listOf(5 to 4, 5 to 5, 6 to 5, 6 to 4, 6 to 3, 7 to 3, 7 to 4, 7 to 5)
            )
        )
    )

    fun level(number: Int): LightConnectLevel =
        levels.firstOrNull { it.levelNumber == number } ?: levels.first()
}

class LightConnectRules : GameRules<LightConnectState, LightConnectAction> {
    companion object {
        fun areOrthogonal(size: Int, a: Int, b: Int): Boolean {
            if (a !in 0 until size * size || b !in 0 until size * size) return false
            val ra = a / size
            val ca = a % size
            val rb = b / size
            val cb = b % size
            return abs(ra - rb) + abs(ca - cb) == 1
        }
    }

    override fun validate(state: LightConnectState, action: LightConnectAction): ActionValidation {
        return when (action) {
            is LightConnectAction.SetPath -> {
                if (action.colorIndex !in state.pairs.indices) return ActionValidation.Invalid("رنگ نامعتبر است.")
                val p = action.path
                if (p.isEmpty()) return ActionValidation.Valid
                val pair = state.pairs[action.colorIndex]
                if (p.first() != pair.startCell && p.first() != pair.endCell) {
                    return ActionValidation.Invalid("مسیر باید از یکی از لامپ‌های هم‌رنگ شروع شود.")
                }
                if (p.distinct().size != p.size) {
                    return ActionValidation.Invalid("مسیر نباید از روی خودش عبور کند.")
                }
                for (i in 0 until p.lastIndex) {
                    if (!areOrthogonal(state.gridSize, p[i], p[i + 1])) {
                        return ActionValidation.Invalid("مسیر باید کاملاً پیوسته و افقی/عمودی باشد.")
                    }
                }
                // Check against other endpoints (except own)
                val otherEndpoints = state.pairs.filter { it.colorIndex != action.colorIndex }
                    .flatMap { listOf(it.startCell, it.endCell) }.toSet()
                if (p.any { it in otherEndpoints }) {
                    return ActionValidation.Invalid("مسیر نمی‌تواند وارد نقطه رنگ دیگر شود.")
                }
                ActionValidation.Valid
            }
            is LightConnectAction.ClearPath -> {
                if (action.colorIndex !in state.pairs.indices) ActionValidation.Invalid("رنگ نامعتبر است.")
                else ActionValidation.Valid
            }
            is LightConnectAction.Undo -> {
                if (state.historyStack.isEmpty()) ActionValidation.Invalid("حرکتی برای بازگشت وجود ندارد.")
                else ActionValidation.Valid
            }
            is LightConnectAction.UseHint -> {
                if (state.hintsUsed >= state.maxHints) ActionValidation.Invalid("سهمیه راهنمای این مرحله تمام شده است.")
                else if (state.pairs.indices.all { state.isColorConnected(it) }) ActionValidation.Invalid("تمام مسیرها وصل شده‌اند.")
                else ActionValidation.Valid
            }
            is LightConnectAction.RestartLevel, is LightConnectAction.SelectLevel -> ActionValidation.Valid
        }
    }

    override fun legalActions(state: LightConnectState, playerIndex: Int): List<LightConnectAction> = emptyList()

    override fun isTerminal(state: LightConnectState): Boolean =
        state.levelCompleted || (state.pairs.isNotEmpty() && state.pairs.indices.all { state.isColorConnected(it) })

    override fun computeResult(state: LightConnectState): GameResult? {
        if (!isTerminal(state)) return null
        val score = (1000 - state.moveCount * 15 - state.hintsUsed * 80).coerceAtLeast(100)
        return GameResult(
            winnerIndices = listOf(0),
            isDraw = false,
            scores = mapOf(0 to score),
            reasonFa = "مرحله ${state.levelNumber} با موفقیت کامل شد! (${state.moveCount} حرکت)"
        )
    }
}

class LightConnectEngine : GameEngine<LightConnectState, LightConnectAction> {
    override val gameId: GameId = GameId.LIGHT_CONNECT
    override val rules = LightConnectRules()

    override fun createInitialState(config: GameMatchConfig, seed: Long): LightConnectState {
        val level = LightConnectLevels.level(config.lightConnectLevel.coerceIn(1, LightConnectLevels.levels.size))
        return LightConnectState(
            players = listOf(config.players.firstOrNull() ?: GamePlayerConfig(0, "p0", "بازیکن")),
            levelNumber = level.levelNumber,
            gridSize = level.gridSize,
            pairs = level.pairs,
            paths = List(level.pairs.size) { emptyList() },
            bestMoves = config.bestMovesForLevel
        )
    }

    override fun applyAction(state: LightConnectState, action: LightConnectAction): LightConnectState {
        require(rules.validate(state, action) is ActionValidation.Valid)
        return when (action) {
            is LightConnectAction.SetPath -> {
                val pSet = action.path.toSet()
                // Trim or break any overlapping path of another color if dragged across an existing pipe
                val updated = state.paths.mapIndexed { idx, existing ->
                    if (idx == action.colorIndex) action.path
                    else {
                        val cutAt = existing.indexOfFirst { it in pSet }
                        if (cutAt >= 0) existing.take(cutAt) else existing
                    }
                }
                val nextMoves = if (action.path == state.paths.getOrNull(action.colorIndex)) state.moveCount else state.moveCount + 1
                finalizeStep(
                    state.copy(
                        paths = updated,
                        historyStack = (state.historyStack + listOf(state.paths)).takeLast(40),
                        moveCount = nextMoves,
                        turnId = state.turnId + 1,
                        stateVersion = state.stateVersion + 1
                    )
                )
            }
            is LightConnectAction.ClearPath -> {
                val updated = state.paths.toMutableList().apply { this[action.colorIndex] = emptyList() }
                finalizeStep(
                    state.copy(
                        paths = updated,
                        historyStack = (state.historyStack + listOf(state.paths)).takeLast(40),
                        turnId = state.turnId + 1,
                        stateVersion = state.stateVersion + 1
                    )
                )
            }
            is LightConnectAction.Undo -> {
                val prev = state.historyStack.last()
                state.copy(
                    paths = prev,
                    historyStack = state.historyStack.dropLast(1),
                    levelCompleted = false,
                    status = MatchStatus.IN_PROGRESS,
                    result = null,
                    turnId = state.turnId + 1,
                    stateVersion = state.stateVersion + 1
                )
            }
            is LightConnectAction.RestartLevel -> {
                val level = LightConnectLevels.level(state.levelNumber)
                state.copy(
                    paths = List(level.pairs.size) { emptyList() },
                    historyStack = emptyList(),
                    moveCount = 0,
                    hintsUsed = 0,
                    levelCompleted = false,
                    status = MatchStatus.IN_PROGRESS,
                    result = null,
                    turnId = state.turnId + 1,
                    stateVersion = state.stateVersion + 1
                )
            }
            is LightConnectAction.UseHint -> {
                val level = LightConnectLevels.level(state.levelNumber)
                val targetIdx = state.pairs.indices.firstOrNull { !state.isColorConnected(it) } ?: return state
                val solPath = level.solutionPaths[targetIdx]
                val solSet = solPath.toSet()
                val updated = state.paths.mapIndexed { idx, existing ->
                    if (idx == targetIdx) solPath
                    else {
                        val cutAt = existing.indexOfFirst { it in solSet }
                        if (cutAt >= 0) existing.take(cutAt) else existing
                    }
                }
                finalizeStep(
                    state.copy(
                        paths = updated,
                        historyStack = (state.historyStack + listOf(state.paths)).takeLast(40),
                        hintsUsed = state.hintsUsed + 1,
                        moveCount = state.moveCount + 1,
                        turnId = state.turnId + 1,
                        stateVersion = state.stateVersion + 1
                    )
                )
            }
            is LightConnectAction.SelectLevel -> {
                val lvlNum = action.levelNumber.coerceIn(1, LightConnectLevels.levels.size)
                val level = LightConnectLevels.level(lvlNum)
                state.copy(
                    levelNumber = level.levelNumber,
                    gridSize = level.gridSize,
                    pairs = level.pairs,
                    paths = List(level.pairs.size) { emptyList() },
                    historyStack = emptyList(),
                    moveCount = 0,
                    hintsUsed = 0,
                    bestMoves = null,
                    levelCompleted = false,
                    status = MatchStatus.IN_PROGRESS,
                    result = null,
                    turnId = state.turnId + 1,
                    stateVersion = state.stateVersion + 1
                )
            }
        }
    }

    private fun finalizeStep(candidate: LightConnectState): LightConnectState {
        val solved = candidate.pairs.isNotEmpty() && candidate.pairs.indices.all { candidate.isColorConnected(it) }
        if (!solved) return candidate.copy(levelCompleted = false, status = MatchStatus.IN_PROGRESS, result = null)
        val newBest = if (candidate.bestMoves == null || candidate.moveCount < candidate.bestMoves) {
            candidate.moveCount
        } else candidate.bestMoves
        val completed = candidate.copy(levelCompleted = true, bestMoves = newBest)
        val res = rules.computeResult(completed)
        return completed.copy(status = MatchStatus.FINISHED, result = res)
    }

    override fun stateFromJson(json: JSONObject): LightConnectState {
        val pArr = json.getJSONArray("players")
        val players = List(pArr.length()) { GamePlayerConfig.fromJson(pArr.getJSONObject(it)) }
        val levelNum = json.getInt("levelNumber")
        val level = LightConnectLevels.level(levelNum)
        val pathsArr = json.getJSONArray("paths")
        val paths = List(pathsArr.length()) { i ->
            val inner = pathsArr.getJSONArray(i)
            List(inner.length()) { j -> inner.getInt(j) }
        }
        val histArr = json.optJSONArray("historyStack")
        val historyStack = if (histArr != null) {
            List(histArr.length()) { s ->
                val stepArr = histArr.getJSONArray(s)
                List(stepArr.length()) { c ->
                    val pathArr = stepArr.getJSONArray(c)
                    List(pathArr.length()) { k -> pathArr.getInt(k) }
                }
            }
        } else emptyList()
        return LightConnectState(
            players = players,
            currentPlayerIndex = json.getInt("currentPlayerIndex"),
            turnId = json.getLong("turnId"),
            stateVersion = json.getLong("stateVersion"),
            status = MatchStatus.valueOf(json.getString("status")),
            result = if (json.has("result")) GameResult.fromJson(json.getJSONObject("result")) else null,
            moveCount = json.getInt("moveCount"),
            levelNumber = levelNum,
            gridSize = level.gridSize,
            pairs = level.pairs,
            paths = paths,
            historyStack = historyStack,
            hintsUsed = json.optInt("hintsUsed", 0),
            bestMoves = if (json.has("bestMoves")) json.getInt("bestMoves") else null,
            levelCompleted = json.optBoolean("levelCompleted", false)
        )
    }

    override fun actionFromJson(json: JSONObject): LightConnectAction {
        val p = json.getInt("playerIndex")
        return when (json.getString("type")) {
            "SET_PATH" -> {
                val arr = json.getJSONArray("path")
                LightConnectAction.SetPath(p, json.getInt("colorIndex"), List(arr.length()) { arr.getInt(it) })
            }
            "CLEAR_PATH" -> LightConnectAction.ClearPath(p, json.getInt("colorIndex"))
            "UNDO" -> LightConnectAction.Undo(p)
            "RESTART" -> LightConnectAction.RestartLevel(p)
            "HINT" -> LightConnectAction.UseHint(p)
            else -> LightConnectAction.SelectLevel(p, json.optInt("levelNumber", 1))
        }
    }
}
