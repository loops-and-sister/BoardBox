package com.example.engine.games

import com.example.engine.core.*
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.random.Random

/**
 * 8x8 Checkers (Draughts):
 * Cell values:
 *  0 = empty
 *  1 = Player 0 Man (moves up: row decreasing, starts at rows 5..7)
 *  2 = Player 0 King
 * -1 = Player 1 Man (moves down: row increasing, starts at rows 0..2)
 * -2 = Player 1 King
 * Playable dark squares: (row + col) % 2 == 1
 */
data class CheckersUndoSnapshot(
    val board: List<Int>,
    val currentPlayerIndex: Int,
    val forcedChainCell: Int,
    val noCaptureMoves: Int,
    val lastFrom: Int,
    val lastTo: Int,
    val capturedByP0: Int,
    val capturedByP1: Int
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("board", JSONArray(board))
        put("currentPlayerIndex", currentPlayerIndex)
        put("forcedChainCell", forcedChainCell)
        put("noCaptureMoves", noCaptureMoves)
        put("lastFrom", lastFrom)
        put("lastTo", lastTo)
        put("capturedByP0", capturedByP0)
        put("capturedByP1", capturedByP1)
    }

    companion object {
        fun fromJson(obj: JSONObject): CheckersUndoSnapshot {
            val bArr = obj.getJSONArray("board")
            return CheckersUndoSnapshot(
                board = List(bArr.length()) { bArr.getInt(it) },
                currentPlayerIndex = obj.getInt("currentPlayerIndex"),
                forcedChainCell = obj.optInt("forcedChainCell", -1),
                noCaptureMoves = obj.optInt("noCaptureMoves", 0),
                lastFrom = obj.optInt("lastFrom", -1),
                lastTo = obj.optInt("lastTo", -1),
                capturedByP0 = obj.optInt("capturedByP0", 0),
                capturedByP1 = obj.optInt("capturedByP1", 0)
            )
        }
    }
}

data class CheckersMoveRecord(
    val playerIndex: Int,
    val notation: String,
    val isCapture: Boolean
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("playerIndex", playerIndex)
        put("notation", notation)
        put("isCapture", isCapture)
    }

    companion object {
        fun fromJson(obj: JSONObject): CheckersMoveRecord = CheckersMoveRecord(
            playerIndex = obj.getInt("playerIndex"),
            notation = obj.getString("notation"),
            isCapture = obj.optBoolean("isCapture", false)
        )
    }
}

data class CheckersState(
    override val players: List<GamePlayerConfig>,
    override val currentPlayerIndex: Int = 0,
    override val turnId: Long = 1L,
    override val stateVersion: Long = 1L,
    override val status: MatchStatus = MatchStatus.IN_PROGRESS,
    override val result: GameResult? = null,
    override val moveCount: Int = 0,
    val board: List<Int> = initialBoard(),
    val forcedChainCell: Int = -1, // if mid-multi-jump, only this piece can jump next
    val noCaptureMoves: Int = 0,
    val lastFrom: Int = -1,
    val lastTo: Int = -1,
    val forcedCaptures: Boolean = true,
    val allowDraws: Boolean = true,
    val capturedByP0: Int = 0,
    val capturedByP1: Int = 0,
    val moveHistory: List<CheckersMoveRecord> = emptyList(),
    val boardSnapshots: List<List<Int>> = listOf(initialBoard()),
    val undoStack: List<CheckersUndoSnapshot> = emptyList()
) : GameState {
    override val gameId: GameId = GameId.CHECKERS

    override fun toJson(): JSONObject = JSONObject().apply {
        put("gameId", gameId.id)
        put("players", JSONArray().apply { players.forEach { put(it.toJson()) } })
        put("currentPlayerIndex", currentPlayerIndex)
        put("turnId", turnId)
        put("stateVersion", stateVersion)
        put("status", status.name)
        if (result != null) put("result", result.toJson())
        put("moveCount", moveCount)
        put("board", JSONArray(board))
        put("forcedChainCell", forcedChainCell)
        put("noCaptureMoves", noCaptureMoves)
        put("lastFrom", lastFrom)
        put("lastTo", lastTo)
        put("forcedCaptures", forcedCaptures)
        put("allowDraws", allowDraws)
        put("capturedByP0", capturedByP0)
        put("capturedByP1", capturedByP1)
        put("moveHistory", JSONArray().apply { moveHistory.forEach { put(it.toJson()) } })
        put("boardSnapshots", JSONArray().apply { boardSnapshots.forEach { put(JSONArray(it)) } })
        put("undoStack", JSONArray().apply { undoStack.forEach { put(it.toJson()) } })
    }

    companion object {
        fun initialBoard(): List<Int> {
            val b = MutableList(64) { 0 }
            for (r in 0..7) {
                for (c in 0..7) {
                    if ((r + c) % 2 == 1) {
                        when (r) {
                            in 0..2 -> b[r * 8 + c] = -1
                            in 5..7 -> b[r * 8 + c] = 1
                        }
                    }
                }
            }
            return b
        }
    }
}

data class CheckersAction(
    override val playerIndex: Int,
    val from: Int,
    val to: Int,
    val isUndo: Boolean = false
) : GameAction {
    val isCapture: Boolean get() = !isUndo && abs((from / 8) - (to / 8)) == 2

    override fun toJson(): JSONObject = JSONObject().apply {
        put("playerIndex", playerIndex)
        put("from", from)
        put("to", to)
        put("isUndo", isUndo)
    }
}

class CheckersRules : GameRules<CheckersState, CheckersAction> {
    companion object {
        fun belongsTo(piece: Int, player: Int): Boolean =
            if (player == 0) piece > 0 else piece < 0

        fun isKing(piece: Int): Boolean = abs(piece) == 2

        /** Standard 1..32 square number on playable dark squares ((r + c) % 2 == 1). */
        fun squareNumber(cell: Int): Int? {
            val r = cell / 8
            val c = cell % 8
            if ((r + c) % 2 != 1) return null
            return r * 4 + (c / 2) + 1
        }

        fun formatNotation(from: Int, to: Int, isCapture: Boolean): String {
            val fNum = squareNumber(from) ?: (from + 1)
            val tNum = squareNumber(to) ?: (to + 1)
            return if (isCapture) "${fNum}x${tNum}" else "$fNum-$tNum"
        }

        private fun moveDirs(piece: Int): List<Pair<Int, Int>> = when (piece) {
            1 -> listOf(-1 to -1, -1 to 1)
            -1 -> listOf(1 to -1, 1 to 1)
            2, -2 -> listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)
            else -> emptyList()
        }

        fun capturesFrom(board: List<Int>, cell: Int, player: Int): List<CheckersAction> {
            val piece = board[cell]
            if (!belongsTo(piece, player)) return emptyList()
            val r = cell / 8
            val c = cell % 8
            val list = mutableListOf<CheckersAction>()
            for ((dr, dc) in moveDirs(piece)) {
                val mr = r + dr
                val mc = c + dc
                val tr = r + 2 * dr
                val tc = c + 2 * dc
                if (tr in 0..7 && tc in 0..7) {
                    val mid = board[mr * 8 + mc]
                    val target = board[tr * 8 + tc]
                    if (mid != 0 && !belongsTo(mid, player) && target == 0) {
                        list.add(CheckersAction(player, cell, tr * 8 + tc))
                    }
                }
            }
            return list
        }

        fun simpleMovesFrom(board: List<Int>, cell: Int, player: Int): List<CheckersAction> {
            val piece = board[cell]
            if (!belongsTo(piece, player)) return emptyList()
            val r = cell / 8
            val c = cell % 8
            val list = mutableListOf<CheckersAction>()
            for ((dr, dc) in moveDirs(piece)) {
                val nr = r + dr
                val nc = c + dc
                if (nr in 0..7 && nc in 0..7 && board[nr * 8 + nc] == 0) {
                    list.add(CheckersAction(player, cell, nr * 8 + nc))
                }
            }
            return list
        }

        fun allLegalMoves(
            board: List<Int>,
            player: Int,
            forcedChainCell: Int,
            forcedCaptures: Boolean = true
        ): List<CheckersAction> {
            if (forcedChainCell != -1) {
                return capturesFrom(board, forcedChainCell, player)
            }
            val captures = mutableListOf<CheckersAction>()
            val simple = mutableListOf<CheckersAction>()
            for (i in 0..63) {
                if (belongsTo(board[i], player)) {
                    captures.addAll(capturesFrom(board, i, player))
                    simple.addAll(simpleMovesFrom(board, i, player))
                }
            }
            return if (forcedCaptures && captures.isNotEmpty()) captures else (captures + simple)
        }
    }

    override fun validate(state: CheckersState, action: CheckersAction): ActionValidation {
        if (action.isUndo) {
            return if (state.undoStack.isNotEmpty()) ActionValidation.Valid
            else ActionValidation.Invalid("حرکتی برای بازگشت وجود ندارد.")
        }
        if (state.status != MatchStatus.IN_PROGRESS) return ActionValidation.Invalid("بازی پایان یافته است.")
        if (action.playerIndex != state.currentPlayerIndex) return ActionValidation.Invalid("نوبت شما نیست.")
        val legal = allLegalMoves(state.board, action.playerIndex, state.forcedChainCell, state.forcedCaptures)
        if (legal.none { it.from == action.from && it.to == action.to }) {
            val hasMandatoryCapture = state.forcedCaptures && legal.any { it.isCapture }
            return ActionValidation.Invalid(
                if (hasMandatoryCapture) "زدن مهره حریف اجباری است!" else "حرکت غیرمجاز است."
            )
        }
        return ActionValidation.Valid
    }

    override fun legalActions(state: CheckersState, playerIndex: Int): List<CheckersAction> {
        if (state.status != MatchStatus.IN_PROGRESS || state.currentPlayerIndex != playerIndex) return emptyList()
        return allLegalMoves(state.board, playerIndex, state.forcedChainCell, state.forcedCaptures)
    }

    override fun isTerminal(state: CheckersState): Boolean {
        if (state.allowDraws && state.noCaptureMoves >= 40) return true
        val p0Pieces = state.board.count { it > 0 }
        val p1Pieces = state.board.count { it < 0 }
        if (p0Pieces == 0 || p1Pieces == 0) return true
        return allLegalMoves(state.board, state.currentPlayerIndex, state.forcedChainCell, state.forcedCaptures).isEmpty()
    }

    override fun computeResult(state: CheckersState): GameResult? {
        if (!isTerminal(state)) return null
        val p0Pieces = state.board.count { it > 0 }
        val p1Pieces = state.board.count { it < 0 }
        val scores = mapOf(0 to p0Pieces, 1 to p1Pieces)
        if (state.allowDraws && state.noCaptureMoves >= 40) {
            return GameResult(emptyList(), true, scores, "تساوی به دلیل ۴۰ حرکت بدون زدن مهره!")
        }
        val winner = when {
            p0Pieces == 0 -> 1
            p1Pieces == 0 -> 0
            else -> 1 - state.currentPlayerIndex
        }
        return GameResult(
            winnerIndices = listOf(winner),
            isDraw = false,
            scores = scores,
            reasonFa = "${state.players[winner].name} در چکرز برنده شد!"
        )
    }
}

class CheckersEngine : GameEngine<CheckersState, CheckersAction> {
    override val gameId: GameId = GameId.CHECKERS
    override val rules = CheckersRules()

    override fun createInitialState(config: GameMatchConfig, seed: Long): CheckersState {
        return CheckersState(
            players = config.players.take(2),
            forcedCaptures = config.checkersForcedCaptures,
            allowDraws = config.checkersAllowDraws
        )
    }

    override fun applyAction(state: CheckersState, action: CheckersAction): CheckersState {
        require(rules.validate(state, action) is ActionValidation.Valid)
        if (action.isUndo) {
            val prev = state.undoStack.last()
            return state.copy(
                board = prev.board,
                currentPlayerIndex = prev.currentPlayerIndex,
                forcedChainCell = prev.forcedChainCell,
                noCaptureMoves = prev.noCaptureMoves,
                lastFrom = prev.lastFrom,
                lastTo = prev.lastTo,
                capturedByP0 = prev.capturedByP0,
                capturedByP1 = prev.capturedByP1,
                moveHistory = state.moveHistory.dropLast(1),
                boardSnapshots = if (state.boardSnapshots.size > 1) state.boardSnapshots.dropLast(1) else state.boardSnapshots,
                undoStack = state.undoStack.dropLast(1),
                status = MatchStatus.IN_PROGRESS,
                result = null,
                moveCount = (state.moveCount - 1).coerceAtLeast(0),
                turnId = state.turnId + 1,
                stateVersion = state.stateVersion + 1
            )
        }

        val snapshot = CheckersUndoSnapshot(
            board = state.board,
            currentPlayerIndex = state.currentPlayerIndex,
            forcedChainCell = state.forcedChainCell,
            noCaptureMoves = state.noCaptureMoves,
            lastFrom = state.lastFrom,
            lastTo = state.lastTo,
            capturedByP0 = state.capturedByP0,
            capturedByP1 = state.capturedByP1
        )
        val nextBoard = state.board.toMutableList()
        var piece = nextBoard[action.from]
        nextBoard[action.from] = 0

        val wasCapture = action.isCapture
        if (wasCapture) {
            val mr = ((action.from / 8) + (action.to / 8)) / 2
            val mc = ((action.from % 8) + (action.to % 8)) / 2
            nextBoard[mr * 8 + mc] = 0
        }

        val destRow = action.to / 8
        var promoted = false
        if (piece == 1 && destRow == 0) {
            piece = 2
            promoted = true
        } else if (piece == -1 && destRow == 7) {
            piece = -2
            promoted = true
        }
        nextBoard[action.to] = piece

        val moreCaptures = if (wasCapture && !promoted) {
            CheckersRules.capturesFrom(nextBoard, action.to, action.playerIndex)
        } else emptyList()

        val nextForced = if (moreCaptures.isNotEmpty()) action.to else -1
        val nextPlayer = if (nextForced != -1) action.playerIndex else 1 - action.playerIndex
        val nextNoCapture = if (wasCapture) 0 else state.noCaptureMoves + 1
        val nextCapP0 = state.capturedByP0 + if (wasCapture && action.playerIndex == 0) 1 else 0
        val nextCapP1 = state.capturedByP1 + if (wasCapture && action.playerIndex == 1) 1 else 0
        val record = CheckersMoveRecord(
            playerIndex = action.playerIndex,
            notation = CheckersRules.formatNotation(action.from, action.to, wasCapture),
            isCapture = wasCapture
        )

        val intermediate = state.copy(
            board = nextBoard,
            forcedChainCell = nextForced,
            currentPlayerIndex = nextPlayer,
            noCaptureMoves = nextNoCapture,
            capturedByP0 = nextCapP0,
            capturedByP1 = nextCapP1,
            moveCount = state.moveCount + 1,
            turnId = state.turnId + 1,
            stateVersion = state.stateVersion + 1,
            lastFrom = action.from,
            lastTo = action.to,
            moveHistory = state.moveHistory + record,
            boardSnapshots = state.boardSnapshots + listOf(nextBoard),
            undoStack = (state.undoStack + snapshot).takeLast(40)
        )
        val result = rules.computeResult(intermediate)
        return if (result != null) intermediate.copy(status = MatchStatus.FINISHED, result = result)
        else intermediate
    }

    override fun stateFromJson(json: JSONObject): CheckersState {
        val pArr = json.getJSONArray("players")
        val players = List(pArr.length()) { GamePlayerConfig.fromJson(pArr.getJSONObject(it)) }
        val bArr = json.getJSONArray("board")
        val board = List(bArr.length()) { bArr.getInt(it) }
        val hArr = json.optJSONArray("moveHistory")
        val history = if (hArr != null) {
            List(hArr.length()) { CheckersMoveRecord.fromJson(hArr.getJSONObject(it)) }
        } else emptyList()
        val snapArr = json.optJSONArray("boardSnapshots")
        val snapshots = if (snapArr != null && snapArr.length() > 0) {
            List(snapArr.length()) { i ->
                val inner = snapArr.getJSONArray(i)
                List(inner.length()) { j -> inner.getInt(j) }
            }
        } else listOf(board)
        val undoArr = json.optJSONArray("undoStack")
        val undoStack = if (undoArr != null) {
            List(undoArr.length()) { CheckersUndoSnapshot.fromJson(undoArr.getJSONObject(it)) }
        } else emptyList()
        return CheckersState(
            players = players,
            currentPlayerIndex = json.getInt("currentPlayerIndex"),
            turnId = json.getLong("turnId"),
            stateVersion = json.getLong("stateVersion"),
            status = MatchStatus.valueOf(json.getString("status")),
            result = if (json.has("result")) GameResult.fromJson(json.getJSONObject("result")) else null,
            moveCount = json.getInt("moveCount"),
            board = board,
            forcedChainCell = json.optInt("forcedChainCell", -1),
            noCaptureMoves = json.optInt("noCaptureMoves", 0),
            lastFrom = json.optInt("lastFrom", -1),
            lastTo = json.optInt("lastTo", -1),
            forcedCaptures = json.optBoolean("forcedCaptures", true),
            allowDraws = json.optBoolean("allowDraws", true),
            capturedByP0 = json.optInt("capturedByP0", 0),
            capturedByP1 = json.optInt("capturedByP1", 0),
            moveHistory = history,
            boardSnapshots = snapshots,
            undoStack = undoStack
        )
    }

    override fun actionFromJson(json: JSONObject): CheckersAction =
        CheckersAction(
            playerIndex = json.getInt("playerIndex"),
            from = json.getInt("from"),
            to = json.getInt("to"),
            isUndo = json.optBoolean("isUndo", false)
        )
}

class CheckersBotController(
    private val engine: CheckersEngine = CheckersEngine()
) : BotController<CheckersState, CheckersAction> {

    override suspend fun chooseAction(
        state: CheckersState,
        playerIndex: Int,
        level: Int
    ): CheckersAction? {
        val legal = engine.rules.legalActions(state, playerIndex)
        if (legal.isEmpty()) return null
        val lvl = level.coerceIn(1, 12)

        if (lvl == 1) return legal.random()
        if (lvl == 2 && Random.nextFloat() < 0.6f) return legal.random()

        val depth = when {
            lvl <= 3 -> 1
            lvl <= 5 -> 2
            lvl <= 8 -> 3
            lvl <= 10 -> 4
            else -> 5
        }
        val noise = when {
            lvl <= 4 -> 35
            lvl <= 7 -> 16
            lvl <= 10 -> 5
            else -> 0
        }

        var bestScore = Int.MIN_VALUE
        var bestAction = legal.first()
        for (act in legal) {
            val nextState = engine.applyAction(state, act)
            val score = alphaBeta(nextState, depth - 1, playerIndex, Int.MIN_VALUE, Int.MAX_VALUE) +
                (if (noise > 0) Random.nextInt(-noise, noise + 1) else 0)
            if (score > bestScore) {
                bestScore = score
                bestAction = act
            }
        }
        return bestAction
    }

    private fun alphaBeta(
        state: CheckersState,
        depth: Int,
        aiPlayer: Int,
        alphaInit: Int,
        betaInit: Int
    ): Int {
        if (state.status == MatchStatus.FINISHED) {
            val winners = state.result?.winnerIndices ?: emptyList()
            return when {
                state.result?.isDraw == true -> 0
                aiPlayer in winners -> 10000 + depth * 50
                else -> -10000 - depth * 50
            }
        }
        if (depth <= 0) return evaluate(state.board, aiPlayer)

        val moves = engine.rules.legalActions(state, state.currentPlayerIndex)
        if (moves.isEmpty()) return evaluate(state.board, aiPlayer)

        var alpha = alphaInit
        var beta = betaInit
        val isMax = state.currentPlayerIndex == aiPlayer
        if (isMax) {
            var best = Int.MIN_VALUE
            for (m in moves) {
                val next = engine.applyAction(state, m)
                best = maxOf(best, alphaBeta(next, depth - 1, aiPlayer, alpha, beta))
                alpha = maxOf(alpha, best)
                if (beta <= alpha) break
            }
            return best
        } else {
            var best = Int.MAX_VALUE
            for (m in moves) {
                val next = engine.applyAction(state, m)
                best = minOf(best, alphaBeta(next, depth - 1, aiPlayer, alpha, beta))
                beta = minOf(beta, best)
                if (beta <= alpha) break
            }
            return best
        }
    }

    private fun evaluate(board: List<Int>, aiPlayer: Int): Int {
        var score = 0
        for (i in 0..63) {
            val p = board[i]
            if (p == 0) continue
            val r = i / 8
            val c = i % 8
            val centerBonus = if (r in 2..5 && c in 2..5) 8 else 0
            val advBonus = if (p == 1) (7 - r) * 3 else if (p == -1) r * 3 else 0
            val baseVal = when (abs(p)) {
                1 -> 100 + advBonus + centerBonus
                2 -> 185 + centerBonus
                else -> 0
            }
            val sign = if (CheckersRules.belongsTo(p, aiPlayer)) 1 else -1
            score += sign * baseVal
        }
        return score
    }
}
