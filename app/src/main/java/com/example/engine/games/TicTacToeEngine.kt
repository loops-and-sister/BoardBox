package com.example.engine.games

import com.example.engine.core.*
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

data class TicTacToeState(
    override val players: List<GamePlayerConfig>,
    override val currentPlayerIndex: Int = 0,
    override val turnId: Long = 1L,
    override val stateVersion: Long = 1L,
    override val status: MatchStatus = MatchStatus.IN_PROGRESS,
    override val result: GameResult? = null,
    override val moveCount: Int = 0,
    val board: List<Int> = List(9) { -1 }, // -1 empty, 0 player 0 (X), 1 player 1 (O)
    val winningLine: List<Int> = emptyList()
) : GameState {
    override val gameId: GameId = GameId.TIC_TAC_TOE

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
        put("winningLine", JSONArray(winningLine))
    }
}

data class TicTacToeAction(
    override val playerIndex: Int,
    val cell: Int
) : GameAction {
    override fun toJson(): JSONObject = JSONObject().apply {
        put("playerIndex", playerIndex)
        put("cell", cell)
    }
}

class TicTacToeRules : GameRules<TicTacToeState, TicTacToeAction> {
    companion object {
        val WIN_LINES = listOf(
            listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8),
            listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8),
            listOf(0, 4, 8), listOf(2, 4, 6)
        )

        fun findWinningLine(board: List<Int>): Pair<Int, List<Int>>? {
            for (line in WIN_LINES) {
                val a = board[line[0]]
                if (a != -1 && a == board[line[1]] && a == board[line[2]]) {
                    return a to line
                }
            }
            return null
        }
    }

    override fun validate(state: TicTacToeState, action: TicTacToeAction): ActionValidation {
        if (state.status != MatchStatus.IN_PROGRESS) return ActionValidation.Invalid("بازی به پایان رسیده است.")
        if (action.playerIndex != state.currentPlayerIndex) return ActionValidation.Invalid("نوبت شما نیست.")
        if (action.cell !in 0..8) return ActionValidation.Invalid("خانه نامعتبر است.")
        if (state.board[action.cell] != -1) return ActionValidation.Invalid("این خانه قبلاً پر شده است.")
        return ActionValidation.Valid
    }

    override fun legalActions(state: TicTacToeState, playerIndex: Int): List<TicTacToeAction> {
        if (state.status != MatchStatus.IN_PROGRESS || state.currentPlayerIndex != playerIndex) return emptyList()
        return state.board.indices.filter { state.board[it] == -1 }.map { TicTacToeAction(playerIndex, it) }
    }

    override fun isTerminal(state: TicTacToeState): Boolean {
        return findWinningLine(state.board) != null || state.board.none { it == -1 }
    }

    override fun computeResult(state: TicTacToeState): GameResult? {
        val win = findWinningLine(state.board)
        if (win != null) {
            val winner = win.first
            return GameResult(
                winnerIndices = listOf(winner),
                isDraw = false,
                scores = mapOf(winner to 1, (1 - winner) to 0),
                reasonFa = "${state.players[winner].name} برنده شد!"
            )
        }
        if (state.board.none { it == -1 }) {
            return GameResult(
                winnerIndices = emptyList(),
                isDraw = true,
                scores = mapOf(0 to 0, 1 to 0),
                reasonFa = "بازی مساوی شد!"
            )
        }
        return null
    }
}

class TicTacToeEngine : GameEngine<TicTacToeState, TicTacToeAction> {
    override val gameId: GameId = GameId.TIC_TAC_TOE
    override val rules = TicTacToeRules()

    override fun createInitialState(config: GameMatchConfig, seed: Long): TicTacToeState {
        return TicTacToeState(players = config.players.take(2))
    }

    override fun applyAction(state: TicTacToeState, action: TicTacToeAction): TicTacToeState {
        require(rules.validate(state, action) is ActionValidation.Valid)
        val nextBoard = state.board.toMutableList().apply { this[action.cell] = action.playerIndex }
        val win = TicTacToeRules.findWinningLine(nextBoard)
        val intermediate = state.copy(
            board = nextBoard,
            winningLine = win?.second ?: emptyList(),
            moveCount = state.moveCount + 1,
            turnId = state.turnId + 1,
            stateVersion = state.stateVersion + 1
        )
        val result = rules.computeResult(intermediate)
        return if (result != null) {
            intermediate.copy(status = MatchStatus.FINISHED, result = result)
        } else {
            intermediate.copy(currentPlayerIndex = 1 - state.currentPlayerIndex)
        }
    }

    override fun stateFromJson(json: JSONObject): TicTacToeState {
        val pArr = json.getJSONArray("players")
        val players = List(pArr.length()) { GamePlayerConfig.fromJson(pArr.getJSONObject(it)) }
        val bArr = json.getJSONArray("board")
        val wArr = json.getJSONArray("winningLine")
        return TicTacToeState(
            players = players,
            currentPlayerIndex = json.getInt("currentPlayerIndex"),
            turnId = json.getLong("turnId"),
            stateVersion = json.getLong("stateVersion"),
            status = MatchStatus.valueOf(json.getString("status")),
            result = if (json.has("result")) GameResult.fromJson(json.getJSONObject("result")) else null,
            moveCount = json.getInt("moveCount"),
            board = List(bArr.length()) { bArr.getInt(it) },
            winningLine = List(wArr.length()) { wArr.getInt(it) }
        )
    }

    override fun actionFromJson(json: JSONObject): TicTacToeAction =
        TicTacToeAction(json.getInt("playerIndex"), json.getInt("cell"))
}

class TicTacToeBotController(
    private val rules: TicTacToeRules = TicTacToeRules()
) : BotController<TicTacToeState, TicTacToeAction> {

    override suspend fun chooseAction(
        state: TicTacToeState,
        playerIndex: Int,
        level: Int
    ): TicTacToeAction? {
        val legal = rules.legalActions(state, playerIndex)
        if (legal.isEmpty()) return null
        val clamped = level.coerceIn(1, 12)

        // Level 1..2: mostly random; Level 3..6: checks immediate win/block with scaling accuracy;
        // Level 7..11: depth-limited/noisy minimax; Level 12: pure optimal minimax!
        val mistakeChance = when (clamped) {
            1 -> 0.85f
            2 -> 0.70f
            3 -> 0.55f
            4 -> 0.42f
            5 -> 0.30f
            6 -> 0.22f
            7 -> 0.15f
            8 -> 0.10f
            9 -> 0.06f
            10 -> 0.03f
            11 -> 0.01f
            else -> 0.0f
        }

        if (Random.nextFloat() < mistakeChance) {
            if (clamped >= 3) {
                // Even when making a suboptimal move, higher levels still take immediate wins
                val immediateWin = findImmediateWin(state.board, playerIndex)
                if (immediateWin != null && clamped >= 5) {
                    return TicTacToeAction(playerIndex, immediateWin)
                }
            }
            return legal.random()
        }

        if (clamped <= 4) {
            findImmediateWin(state.board, playerIndex)?.let { return TicTacToeAction(playerIndex, it) }
            findImmediateWin(state.board, 1 - playerIndex)?.let { return TicTacToeAction(playerIndex, it) }
            if (state.board[4] == -1) return TicTacToeAction(playerIndex, 4)
            return legal.random()
        }

        val maxDepth = if (clamped >= 10) 9 else (clamped - 2).coerceIn(2, 7)
        val board = state.board.toIntArray()
        var bestScore = Int.MIN_VALUE
        val bestCells = mutableListOf<Int>()
        for (action in legal) {
            board[action.cell] = playerIndex
            val score = minimax(board, 0, maxDepth, false, playerIndex, Int.MIN_VALUE, Int.MAX_VALUE)
            board[action.cell] = -1
            if (score > bestScore) {
                bestScore = score
                bestCells.clear()
                bestCells.add(action.cell)
            } else if (score == bestScore) {
                bestCells.add(action.cell)
            }
        }
        return TicTacToeAction(playerIndex, bestCells.random())
    }

    private fun findImmediateWin(board: List<Int>, player: Int): Int? {
        for (line in TicTacToeRules.WIN_LINES) {
            val vals = line.map { board[it] }
            if (vals.count { it == player } == 2 && vals.count { it == -1 } == 1) {
                return line.first { board[it] == -1 }
            }
        }
        return null
    }

    private fun minimax(
        board: IntArray,
        depth: Int,
        maxDepth: Int,
        isMaximizing: Boolean,
        aiPlayer: Int,
        alphaInit: Int,
        betaInit: Int
    ): Int {
        val win = TicTacToeRules.findWinningLine(board.toList())
        if (win != null) {
            return if (win.first == aiPlayer) 100 - depth else depth - 100
        }
        if (board.none { it == -1 } || depth >= maxDepth) {
            return 0
        }

        var alpha = alphaInit
        var beta = betaInit
        if (isMaximizing) {
            var best = Int.MIN_VALUE
            for (i in 0..8) {
                if (board[i] == -1) {
                    board[i] = aiPlayer
                    best = maxOf(best, minimax(board, depth + 1, maxDepth, false, aiPlayer, alpha, beta))
                    board[i] = -1
                    alpha = maxOf(alpha, best)
                    if (beta <= alpha) break
                }
            }
            return best
        } else {
            var best = Int.MAX_VALUE
            val opp = 1 - aiPlayer
            for (i in 0..8) {
                if (board[i] == -1) {
                    board[i] = opp
                    best = minOf(best, minimax(board, depth + 1, maxDepth, true, aiPlayer, alpha, beta))
                    board[i] = -1
                    beta = minOf(beta, best)
                    if (beta <= alpha) break
                }
            }
            return best
        }
    }
}
