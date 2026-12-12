package com.example.engine.games

import com.example.engine.core.*
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

/**
 * Reversi / Othello 8x8:
 * -1 = empty, 0 = Black (player 0), 1 = White (player 1)
 */
data class ReversiState(
    override val players: List<GamePlayerConfig>,
    override val currentPlayerIndex: Int = 0,
    override val turnId: Long = 1L,
    override val stateVersion: Long = 1L,
    override val status: MatchStatus = MatchStatus.IN_PROGRESS,
    override val result: GameResult? = null,
    override val moveCount: Int = 0,
    val board: List<Int> = initialBoard(),
    val lastMoveCell: Int = -1,
    val lastFlippedCells: List<Int> = emptyList()
) : GameState {
    override val gameId: GameId = GameId.REVERSI

    fun countDisks(player: Int): Int = board.count { it == player }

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
        put("lastMoveCell", lastMoveCell)
        put("lastFlippedCells", JSONArray(lastFlippedCells))
    }

    companion object {
        fun initialBoard(): List<Int> {
            val b = MutableList(64) { -1 }
            b[3 * 8 + 3] = 1
            b[3 * 8 + 4] = 0
            b[4 * 8 + 3] = 0
            b[4 * 8 + 4] = 1
            return b
        }
    }
}

data class ReversiAction(
    override val playerIndex: Int,
    val cell: Int
) : GameAction {
    override fun toJson(): JSONObject = JSONObject().apply {
        put("playerIndex", playerIndex)
        put("cell", cell)
    }
}

class ReversiRules : GameRules<ReversiState, ReversiAction> {
    companion object {
        private val DIRS = listOf(
            -1 to -1, -1 to 0, -1 to 1,
            0 to -1,           0 to 1,
            1 to -1,  1 to 0,  1 to 1
        )

        fun flippedDisksForMove(board: List<Int>, cell: Int, player: Int): List<Int> {
            if (cell !in 0..63 || board[cell] != -1) return emptyList()
            val r0 = cell / 8
            val c0 = cell % 8
            val opp = 1 - player
            val flipped = mutableListOf<Int>()

            for ((dr, dc) in DIRS) {
                val line = mutableListOf<Int>()
                var r = r0 + dr
                var c = c0 + dc
                while (r in 0..7 && c in 0..7) {
                    val idx = r * 8 + c
                    val v = board[idx]
                    if (v == opp) {
                        line.add(idx)
                    } else if (v == player && line.isNotEmpty()) {
                        flipped.addAll(line)
                        break
                    } else {
                        break
                    }
                    r += dr
                    c += dc
                }
            }
            return flipped
        }

        fun legalCells(board: List<Int>, player: Int): List<Int> =
            (0..63).filter { flippedDisksForMove(board, it, player).isNotEmpty() }
    }

    override fun validate(state: ReversiState, action: ReversiAction): ActionValidation {
        if (state.status != MatchStatus.IN_PROGRESS) return ActionValidation.Invalid("بازی پایان یافته است.")
        if (action.playerIndex != state.currentPlayerIndex) return ActionValidation.Invalid("نوبت شما نیست.")
        if (action.cell !in 0..63) return ActionValidation.Invalid("خانه نامعتبر است.")
        if (flippedDisksForMove(state.board, action.cell, action.playerIndex).isEmpty()) {
            return ActionValidation.Invalid("این حرکت مهره‌ای از حریف را محاصره نمی‌کند.")
        }
        return ActionValidation.Valid
    }

    override fun legalActions(state: ReversiState, playerIndex: Int): List<ReversiAction> {
        if (state.status != MatchStatus.IN_PROGRESS || state.currentPlayerIndex != playerIndex) return emptyList()
        return legalCells(state.board, playerIndex).map { ReversiAction(playerIndex, it) }
    }

    override fun isTerminal(state: ReversiState): Boolean {
        return legalCells(state.board, 0).isEmpty() && legalCells(state.board, 1).isEmpty()
    }

    override fun computeResult(state: ReversiState): GameResult? {
        if (!isTerminal(state)) return null
        val p0 = state.countDisks(0)
        val p1 = state.countDisks(1)
        val scores = mapOf(0 to p0, 1 to p1)
        return when {
            p0 > p1 -> GameResult(listOf(0), false, scores, "${state.players[0].name} با $p0 در برابر $p1 برنده شد!")
            p1 > p0 -> GameResult(listOf(1), false, scores, "${state.players[1].name} با $p1 در برابر $p0 برنده شد!")
            else -> GameResult(emptyList(), true, scores, "بازی با نتیجه مساوی $p0-$p1 پایان یافت!")
        }
    }
}

class ReversiEngine : GameEngine<ReversiState, ReversiAction> {
    override val gameId: GameId = GameId.REVERSI
    override val rules = ReversiRules()

    override fun createInitialState(config: GameMatchConfig, seed: Long): ReversiState {
        return ReversiState(players = config.players.take(2))
    }

    override fun applyAction(state: ReversiState, action: ReversiAction): ReversiState {
        require(rules.validate(state, action) is ActionValidation.Valid)
        val flipped = ReversiRules.flippedDisksForMove(state.board, action.cell, action.playerIndex)
        val nextBoard = state.board.toMutableList().apply {
            this[action.cell] = action.playerIndex
            flipped.forEach { this[it] = action.playerIndex }
        }
        val other = 1 - action.playerIndex
        val nextPlayer = when {
            ReversiRules.legalCells(nextBoard, other).isNotEmpty() -> other
            ReversiRules.legalCells(nextBoard, action.playerIndex).isNotEmpty() -> action.playerIndex
            else -> other
        }
        val intermediate = state.copy(
            board = nextBoard,
            currentPlayerIndex = nextPlayer,
            moveCount = state.moveCount + 1,
            turnId = state.turnId + 1,
            stateVersion = state.stateVersion + 1,
            lastMoveCell = action.cell,
            lastFlippedCells = flipped
        )
        val result = rules.computeResult(intermediate)
        return if (result != null) intermediate.copy(status = MatchStatus.FINISHED, result = result)
        else intermediate
    }

    override fun stateFromJson(json: JSONObject): ReversiState {
        val pArr = json.getJSONArray("players")
        val players = List(pArr.length()) { GamePlayerConfig.fromJson(pArr.getJSONObject(it)) }
        val bArr = json.getJSONArray("board")
        val fArr = json.getJSONArray("lastFlippedCells")
        return ReversiState(
            players = players,
            currentPlayerIndex = json.getInt("currentPlayerIndex"),
            turnId = json.getLong("turnId"),
            stateVersion = json.getLong("stateVersion"),
            status = MatchStatus.valueOf(json.getString("status")),
            result = if (json.has("result")) GameResult.fromJson(json.getJSONObject("result")) else null,
            moveCount = json.getInt("moveCount"),
            board = List(bArr.length()) { bArr.getInt(it) },
            lastMoveCell = json.optInt("lastMoveCell", -1),
            lastFlippedCells = List(fArr.length()) { fArr.getInt(it) }
        )
    }

    override fun actionFromJson(json: JSONObject): ReversiAction =
        ReversiAction(json.getInt("playerIndex"), json.getInt("cell"))
}

class ReversiBotController(
    private val rules: ReversiRules = ReversiRules()
) : BotController<ReversiState, ReversiAction> {

    companion object {
        private val WEIGHTS = intArrayOf(
            120, -20,  20,  5,  5,  20, -20, 120,
            -20, -40,  -5, -5, -5,  -5, -40, -20,
             20,  -5,  15,  3,  3,  15,  -5,  20,
              5,  -5,   3,  3,  3,   3,  -5,   5,
              5,  -5,   3,  3,  3,   3,  -5,   5,
             20,  -5,  15,  3,  3,  15,  -5,  20,
            -20, -40,  -5, -5, -5,  -5, -40, -20,
            120, -20,  20,  5,  5,  20, -20, 120
        )
    }

    override suspend fun chooseAction(
        state: ReversiState,
        playerIndex: Int,
        level: Int
    ): ReversiAction? {
        val legal = rules.legalActions(state, playerIndex)
        if (legal.isEmpty()) return null
        val lvl = level.coerceIn(1, 12)

        if (lvl == 1) return legal.random()
        if (lvl == 2 && Random.nextFloat() < 0.6f) return legal.random()
        if (lvl <= 4) {
            return legal.maxByOrNull { WEIGHTS[it.cell] + Random.nextInt(-15, 16) }
        }

        val depth = when {
            lvl <= 6 -> 2
            lvl <= 9 -> 3
            lvl <= 11 -> 4
            else -> 5
        }
        val noise = when {
            lvl <= 6 -> 18
            lvl <= 8 -> 10
            lvl <= 10 -> 4
            else -> 0
        }

        val board = state.board.toMutableList()
        var bestScore = Int.MIN_VALUE
        var bestAction = legal.first()
        for (act in legal) {
            val flipped = ReversiRules.flippedDisksForMove(board, act.cell, playerIndex)
            board[act.cell] = playerIndex
            flipped.forEach { board[it] = playerIndex }
            val nextTurn = if (ReversiRules.legalCells(board, 1 - playerIndex).isNotEmpty()) 1 - playerIndex else playerIndex
            val score = alphaBeta(board, depth - 1, nextTurn, playerIndex, Int.MIN_VALUE, Int.MAX_VALUE) +
                (if (noise > 0) Random.nextInt(-noise, noise + 1) else 0)
            board[act.cell] = -1
            flipped.forEach { board[it] = 1 - playerIndex }

            if (score > bestScore) {
                bestScore = score
                bestAction = act
            }
        }
        return bestAction
    }

    private fun alphaBeta(
        board: MutableList<Int>,
        depth: Int,
        turn: Int,
        aiPlayer: Int,
        alphaInit: Int,
        betaInit: Int
    ): Int {
        val moves = ReversiRules.legalCells(board, turn)
        val oppMoves = ReversiRules.legalCells(board, 1 - turn)
        if (depth == 0 || (moves.isEmpty() && oppMoves.isEmpty())) {
            return evaluate(board, aiPlayer)
        }
        if (moves.isEmpty()) {
            return alphaBeta(board, depth - 1, 1 - turn, aiPlayer, alphaInit, betaInit)
        }

        var alpha = alphaInit
        var beta = betaInit
        val isMax = turn == aiPlayer
        if (isMax) {
            var best = Int.MIN_VALUE
            for (cell in moves) {
                val flipped = ReversiRules.flippedDisksForMove(board, cell, turn)
                board[cell] = turn
                flipped.forEach { board[it] = turn }
                best = maxOf(best, alphaBeta(board, depth - 1, 1 - turn, aiPlayer, alpha, beta))
                board[cell] = -1
                flipped.forEach { board[it] = 1 - turn }
                alpha = maxOf(alpha, best)
                if (beta <= alpha) break
            }
            return best
        } else {
            var best = Int.MAX_VALUE
            for (cell in moves) {
                val flipped = ReversiRules.flippedDisksForMove(board, cell, turn)
                board[cell] = turn
                flipped.forEach { board[it] = turn }
                best = minOf(best, alphaBeta(board, depth - 1, 1 - turn, aiPlayer, alpha, beta))
                board[cell] = -1
                flipped.forEach { board[it] = 1 - turn }
                beta = minOf(beta, best)
                if (beta <= alpha) break
            }
            return best
        }
    }

    private fun evaluate(board: List<Int>, aiPlayer: Int): Int {
        val opp = 1 - aiPlayer
        var posScore = 0
        var aiCount = 0
        var oppCount = 0
        for (i in 0..63) {
            when (board[i]) {
                aiPlayer -> {
                    posScore += WEIGHTS[i]
                    aiCount++
                }
                opp -> {
                    posScore -= WEIGHTS[i]
                    oppCount++
                }
            }
        }
        val empty = 64 - aiCount - oppCount
        if (empty == 0) return (aiCount - oppCount) * 1000
        val mobility = (ReversiRules.legalCells(board, aiPlayer).size - ReversiRules.legalCells(board, opp).size) * 8
        val endgameParity = if (empty < 12) (aiCount - oppCount) * 15 else 0
        return posScore + mobility + endgameParity
    }
}
