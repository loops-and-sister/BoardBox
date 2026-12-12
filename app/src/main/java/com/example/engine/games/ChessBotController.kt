package com.example.engine.games

import com.example.engine.core.BotController
import com.example.engine.core.MatchStatus
import kotlin.random.Random

class ChessBotController(
    private val engine: ChessEngine = ChessEngine()
) : BotController<ChessState, ChessAction> {

    companion object {
        private val PAWN_PST = intArrayOf(
             0,  0,  0,  0,  0,  0,  0,  0,
            50, 50, 50, 50, 50, 50, 50, 50,
            10, 10, 20, 30, 30, 20, 10, 10,
             5,  5, 10, 27, 27, 10,  5,  5,
             0,  0,  0, 24, 24,  0,  0,  0,
             5, -5,-10,  0,  0,-10, -5,  5,
             5, 10, 10,-22,-22, 10, 10,  5,
             0,  0,  0,  0,  0,  0,  0,  0
        )
        private val KNIGHT_PST = intArrayOf(
            -50,-40,-30,-30,-30,-30,-40,-50,
            -40,-20,  0,  0,  0,  0,-20,-40,
            -30,  0, 10, 15, 15, 10,  0,-30,
            -30,  5, 15, 20, 20, 15,  5,-30,
            -30,  0, 15, 20, 20, 15,  0,-30,
            -30,  5, 10, 15, 15, 10,  5,-30,
            -40,-20,  0,  5,  5,  0,-20,-40,
            -50,-40,-30,-30,-30,-30,-40,-50
        )
        private val BISHOP_PST = intArrayOf(
            -20,-10,-10,-10,-10,-10,-10,-20,
            -10,  0,  0,  0,  0,  0,  0,-10,
            -10,  0,  8, 12, 12,  8,  0,-10,
            -10,  5,  5, 12, 12,  5,  5,-10,
            -10,  0, 10, 12, 12, 10,  0,-10,
            -10, 10, 10, 10, 10, 10, 10,-10,
            -10,  5,  0,  0,  0,  0,  5,-10,
            -20,-10,-10,-10,-10,-10,-10,-20
        )
    }

    override suspend fun chooseAction(
        state: ChessState,
        playerIndex: Int,
        level: Int
    ): ChessAction? {
        val legal = engine.rules.legalActions(state, playerIndex)
        if (legal.isEmpty()) return null
        val lvl = level.coerceIn(1, 12)

        if (lvl == 1) return legal.random()
        if (lvl == 2 && Random.nextFloat() < 0.65f) return legal.random()

        val aiColor = if (playerIndex == 0) ChessColor.WHITE else ChessColor.BLACK
        val depth = when {
            lvl <= 3 -> 1
            lvl <= 6 -> 2
            lvl <= 10 -> 3
            else -> 3
        }
        val noise = when {
            lvl <= 3 -> 140
            lvl <= 5 -> 70
            lvl <= 8 -> 28
            lvl <= 10 -> 10
            else -> 0
        }

        val ordered = orderMoves(state, legal)
        var bestScore = Int.MIN_VALUE
        var bestMove = ordered.first()
        for (move in ordered) {
            val next = engine.applyAction(state, move)
            val score = alphaBeta(next, depth - 1, aiColor, Int.MIN_VALUE / 2, Int.MAX_VALUE / 2) +
                (if (noise > 0) Random.nextInt(-noise, noise + 1) else 0)
            if (score > bestScore) {
                bestScore = score
                bestMove = move
            }
        }
        return bestMove
    }

    private fun orderMoves(state: ChessState, moves: List<ChessAction>): List<ChessAction> {
        return moves.sortedByDescending { m ->
            var priority = 0
            val captured = state.board[m.to]
            val mover = state.board[m.from]
            if (captured != null && mover != null) {
                priority += captured.type.value * 10 - mover.type.value
            }
            if (m.promotion == ChessPieceType.QUEEN) priority += 900
            priority
        }
    }

    private fun alphaBeta(
        state: ChessState,
        depth: Int,
        aiColor: ChessColor,
        alphaInit: Int,
        betaInit: Int
    ): Int {
        if (state.status == MatchStatus.FINISHED) {
            val winners = state.result?.winnerIndices ?: emptyList()
            val aiIdx = if (aiColor == ChessColor.WHITE) 0 else 1
            return when {
                state.result?.isDraw == true -> 0
                aiIdx in winners -> 100000 + depth * 100
                else -> -100000 - depth * 100
            }
        }
        if (depth <= 0) return evaluate(state, aiColor)

        val moves = orderMoves(state, engine.rules.legalActions(state, state.currentPlayerIndex))
        if (moves.isEmpty()) return evaluate(state, aiColor)

        var alpha = alphaInit
        var beta = betaInit
        val isMax = state.activeColor == aiColor
        if (isMax) {
            var best = Int.MIN_VALUE / 2
            for (m in moves) {
                val next = engine.applyAction(state, m)
                best = maxOf(best, alphaBeta(next, depth - 1, aiColor, alpha, beta))
                alpha = maxOf(alpha, best)
                if (beta <= alpha) break
            }
            return best
        } else {
            var best = Int.MAX_VALUE / 2
            for (m in moves) {
                val next = engine.applyAction(state, m)
                best = minOf(best, alphaBeta(next, depth - 1, aiColor, alpha, beta))
                beta = minOf(beta, best)
                if (beta <= alpha) break
            }
            return best
        }
    }

    private fun evaluate(state: ChessState, aiColor: ChessColor): Int {
        var score = 0
        for (i in 0..63) {
            val p = state.board[i] ?: continue
            val pstIdx = if (p.color == ChessColor.WHITE) i else (7 - i / 8) * 8 + (i % 8)
            val pst = when (p.type) {
                ChessPieceType.PAWN -> PAWN_PST[pstIdx]
                ChessPieceType.KNIGHT -> KNIGHT_PST[pstIdx]
                ChessPieceType.BISHOP -> BISHOP_PST[pstIdx]
                else -> 0
            }
            val sign = if (p.color == aiColor) 1 else -1
            score += sign * (p.type.value + pst)
        }
        return score
    }
}
