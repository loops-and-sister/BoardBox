package com.example.engine.games

import com.example.engine.core.*
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

enum class ChessColor { WHITE, BLACK; fun opposite(): ChessColor = if (this == WHITE) BLACK else WHITE }

enum class ChessPieceType(val symbolWhite: String, val symbolBlack: String, val value: Int, val promoCode: String) {
    PAWN("♙", "♟", 100, ""),
    KNIGHT("♘", "♞", 320, "N"),
    BISHOP("♗", "♝", 330, "B"),
    ROOK("♖", "♜", 500, "R"),
    QUEEN("♕", "♛", 900, "Q"),
    KING("♔", "♚", 20000, "K")
}

data class ChessPiece(val color: ChessColor, val type: ChessPieceType) {
    fun encode(): String = "${if (color == ChessColor.WHITE) 'W' else 'B'}_${type.name}"
    companion object {
        fun decode(s: String): ChessPiece? {
            if (s.isBlank() || s == ".") return null
            val parts = s.split("_")
            val c = if (parts[0] == "W") ChessColor.WHITE else ChessColor.BLACK
            return ChessPiece(c, ChessPieceType.valueOf(parts[1]))
        }
    }
}

data class ChessMoveRecord(
    val from: Int,
    val to: Int,
    val notation: String,
    val captured: ChessPiece?
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("from", from)
        put("to", to)
        put("notation", notation)
        if (captured != null) put("captured", captured.encode())
    }

    companion object {
        fun fromJson(obj: JSONObject): ChessMoveRecord = ChessMoveRecord(
            from = obj.getInt("from"),
            to = obj.getInt("to"),
            notation = obj.getString("notation"),
            captured = if (obj.has("captured")) ChessPiece.decode(obj.getString("captured")) else null
        )
    }
}

data class ChessUndoSnapshot(
    val board: List<ChessPiece?>,
    val currentPlayerIndex: Int,
    val whiteCastleKing: Boolean,
    val whiteCastleQueen: Boolean,
    val blackCastleKing: Boolean,
    val blackCastleQueen: Boolean,
    val enPassantSquare: Int,
    val halfMoveClock: Int,
    val inCheckColor: ChessColor?
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("board", JSONArray().apply { board.forEach { put(it?.encode() ?: ".") } })
        put("currentPlayerIndex", currentPlayerIndex)
        put("whiteCastleKing", whiteCastleKing)
        put("whiteCastleQueen", whiteCastleQueen)
        put("blackCastleKing", blackCastleKing)
        put("blackCastleQueen", blackCastleQueen)
        put("enPassantSquare", enPassantSquare)
        put("halfMoveClock", halfMoveClock)
        if (inCheckColor != null) put("inCheckColor", inCheckColor.name)
    }

    companion object {
        fun fromJson(obj: JSONObject): ChessUndoSnapshot {
            val bArr = obj.getJSONArray("board")
            return ChessUndoSnapshot(
                board = List(bArr.length()) { ChessPiece.decode(bArr.getString(it)) },
                currentPlayerIndex = obj.getInt("currentPlayerIndex"),
                whiteCastleKing = obj.optBoolean("whiteCastleKing", true),
                whiteCastleQueen = obj.optBoolean("whiteCastleQueen", true),
                blackCastleKing = obj.optBoolean("blackCastleKing", true),
                blackCastleQueen = obj.optBoolean("blackCastleQueen", true),
                enPassantSquare = obj.optInt("enPassantSquare", -1),
                halfMoveClock = obj.optInt("halfMoveClock", 0),
                inCheckColor = if (obj.has("inCheckColor")) ChessColor.valueOf(obj.getString("inCheckColor")) else null
            )
        }
    }
}

data class ChessState(
    override val players: List<GamePlayerConfig>,
    override val currentPlayerIndex: Int = 0, // 0 = White, 1 = Black
    override val turnId: Long = 1L,
    override val stateVersion: Long = 1L,
    override val status: MatchStatus = MatchStatus.IN_PROGRESS,
    override val result: GameResult? = null,
    override val moveCount: Int = 0,
    val board: List<ChessPiece?> = initialBoard(),
    val whiteCastleKing: Boolean = true,
    val whiteCastleQueen: Boolean = true,
    val blackCastleKing: Boolean = true,
    val blackCastleQueen: Boolean = true,
    val enPassantSquare: Int = -1,
    val halfMoveClock: Int = 0,
    val positionCounts: Map<String, Int> = emptyMap(),
    val moveHistory: List<ChessMoveRecord> = emptyList(),
    val boardSnapshots: List<List<ChessPiece?>> = listOf(initialBoard()),
    val clockEnabled: Boolean = false,
    val whiteTimeMillis: Long = 0L,
    val blackTimeMillis: Long = 0L,
    val incrementMillis: Long = 0L,
    val inCheckColor: ChessColor? = null,
    val undoStack: List<ChessUndoSnapshot> = emptyList()
) : GameState {
    override val gameId: GameId = GameId.CHESS

    val activeColor: ChessColor get() = if (currentPlayerIndex == 0) ChessColor.WHITE else ChessColor.BLACK

    fun positionKey(): String {
        val sb = StringBuilder(80)
        board.forEach { p ->
            sb.append(
                when (p) {
                    null -> '.'
                    else -> {
                        val ch = when (p.type) {
                            ChessPieceType.PAWN -> 'p'
                            ChessPieceType.KNIGHT -> 'n'
                            ChessPieceType.BISHOP -> 'b'
                            ChessPieceType.ROOK -> 'r'
                            ChessPieceType.QUEEN -> 'q'
                            ChessPieceType.KING -> 'k'
                        }
                        if (p.color == ChessColor.WHITE) ch.uppercaseChar() else ch
                    }
                }
            )
        }
        sb.append(currentPlayerIndex)
        sb.append(if (whiteCastleKing) 'K' else '-')
        sb.append(if (whiteCastleQueen) 'Q' else '-')
        sb.append(if (blackCastleKing) 'k' else '-')
        sb.append(if (blackCastleQueen) 'q' else '-')
        sb.append(enPassantSquare)
        return sb.toString()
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
        put("board", JSONArray().apply { board.forEach { put(it?.encode() ?: ".") } })
        put("whiteCastleKing", whiteCastleKing)
        put("whiteCastleQueen", whiteCastleQueen)
        put("blackCastleKing", blackCastleKing)
        put("blackCastleQueen", blackCastleQueen)
        put("enPassantSquare", enPassantSquare)
        put("halfMoveClock", halfMoveClock)
        put("positionCounts", JSONObject().apply { positionCounts.forEach { (k, v) -> put(k, v) } })
        put("moveHistory", JSONArray().apply { moveHistory.forEach { put(it.toJson()) } })
        put("clockEnabled", clockEnabled)
        put("whiteTimeMillis", whiteTimeMillis)
        put("blackTimeMillis", blackTimeMillis)
        put("incrementMillis", incrementMillis)
        if (inCheckColor != null) put("inCheckColor", inCheckColor.name)
        put("boardSnapshots", JSONArray().apply {
            boardSnapshots.forEach { snap ->
                put(JSONArray().apply { snap.forEach { put(it?.encode() ?: ".") } })
            }
        })
        put("undoStack", JSONArray().apply { undoStack.forEach { put(it.toJson()) } })
    }

    companion object {
        fun initialBoard(): List<ChessPiece?> {
            val b = MutableList<ChessPiece?>(64) { null }
            val backRank = listOf(
                ChessPieceType.ROOK, ChessPieceType.KNIGHT, ChessPieceType.BISHOP, ChessPieceType.QUEEN,
                ChessPieceType.KING, ChessPieceType.BISHOP, ChessPieceType.KNIGHT, ChessPieceType.ROOK
            )
            for (c in 0..7) {
                b[c] = ChessPiece(ChessColor.BLACK, backRank[c])
                b[8 + c] = ChessPiece(ChessColor.BLACK, ChessPieceType.PAWN)
                b[48 + c] = ChessPiece(ChessColor.WHITE, ChessPieceType.PAWN)
                b[56 + c] = ChessPiece(ChessColor.WHITE, backRank[c])
            }
            return b
        }
    }
}

data class ChessAction(
    override val playerIndex: Int,
    val from: Int,
    val to: Int,
    val promotion: ChessPieceType? = null,
    val timeoutFlag: Boolean = false,
    val isUndo: Boolean = false
) : GameAction {
    override fun toJson(): JSONObject = JSONObject().apply {
        put("playerIndex", playerIndex)
        put("from", from)
        put("to", to)
        if (promotion != null) put("promotion", promotion.name)
        put("timeoutFlag", timeoutFlag)
        put("isUndo", isUndo)
    }
}

class ChessRules : GameRules<ChessState, ChessAction> {
    companion object {
        fun squareName(idx: Int): String {
            val file = ('a' + (idx % 8))
            val rank = 8 - (idx / 8)
            return "$file$rank"
        }

        fun isSquareAttacked(board: List<ChessPiece?>, square: Int, byColor: ChessColor): Boolean {
            val r = square / 8
            val c = square % 8

            // Pawns
            val pawnDir = if (byColor == ChessColor.WHITE) 1 else -1 // attacking pawn sits at r + pawnDir
            val pr = r + pawnDir
            if (pr in 0..7) {
                if (c - 1 >= 0 && board[pr * 8 + (c - 1)] == ChessPiece(byColor, ChessPieceType.PAWN)) return true
                if (c + 1 <= 7 && board[pr * 8 + (c + 1)] == ChessPiece(byColor, ChessPieceType.PAWN)) return true
            }

            // Knights
            val knightOffsets = listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)
            for ((dr, dc) in knightOffsets) {
                val nr = r + dr; val nc = c + dc
                if (nr in 0..7 && nc in 0..7 && board[nr * 8 + nc] == ChessPiece(byColor, ChessPieceType.KNIGHT)) {
                    return true
                }
            }

            // King
            for (dr in -1..1) {
                for (dc in -1..1) {
                    if (dr == 0 && dc == 0) continue
                    val nr = r + dr; val nc = c + dc
                    if (nr in 0..7 && nc in 0..7 && board[nr * 8 + nc] == ChessPiece(byColor, ChessPieceType.KING)) {
                        return true
                    }
                }
            }

            // Orthogonals (Rook / Queen)
            val ortho = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
            for ((dr, dc) in ortho) {
                var nr = r + dr; var nc = c + dc
                while (nr in 0..7 && nc in 0..7) {
                    val p = board[nr * 8 + nc]
                    if (p != null) {
                        if (p.color == byColor && (p.type == ChessPieceType.ROOK || p.type == ChessPieceType.QUEEN)) return true
                        break
                    }
                    nr += dr; nc += dc
                }
            }

            // Diagonals (Bishop / Queen)
            val diag = listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)
            for ((dr, dc) in diag) {
                var nr = r + dr; var nc = c + dc
                while (nr in 0..7 && nc in 0..7) {
                    val p = board[nr * 8 + nc]
                    if (p != null) {
                        if (p.color == byColor && (p.type == ChessPieceType.BISHOP || p.type == ChessPieceType.QUEEN)) return true
                        break
                    }
                    nr += dr; nc += dc
                }
            }
            return false
        }

        fun findKing(board: List<ChessPiece?>, color: ChessColor): Int =
            board.indexOfFirst { it?.color == color && it.type == ChessPieceType.KING }

        fun isInCheck(board: List<ChessPiece?>, color: ChessColor): Boolean {
            val k = findKing(board, color)
            if (k == -1) return false
            return isSquareAttacked(board, k, color.opposite())
        }

        fun hasInsufficientMaterial(board: List<ChessPiece?>): Boolean {
            val nonKings = mutableListOf<Pair<Int, ChessPiece>>()
            board.forEachIndexed { idx, p ->
                if (p != null && p.type != ChessPieceType.KING) nonKings.add(idx to p)
            }
            if (nonKings.isEmpty()) return true
            if (nonKings.size == 1) {
                val t = nonKings[0].second.type
                return t == ChessPieceType.KNIGHT || t == ChessPieceType.BISHOP
            }
            if (nonKings.size == 2 && nonKings.all { it.second.type == ChessPieceType.BISHOP }) {
                val sq0Color = ((nonKings[0].first / 8) + (nonKings[0].first % 8)) % 2
                val sq1Color = ((nonKings[1].first / 8) + (nonKings[1].first % 8)) % 2
                return sq0Color == sq1Color
            }
            return false
        }

        fun generateLegalMoves(state: ChessState, color: ChessColor): List<ChessAction> {
            val playerIdx = if (color == ChessColor.WHITE) 0 else 1
            val pseudo = generatePseudoLegalMoves(state, color, playerIdx)
            return pseudo.filter { move ->
                val nextBoard = applyBoardTransform(state.board, move, state.enPassantSquare)
                !isInCheck(nextBoard, color)
            }
        }

        fun applyBoardTransform(board: List<ChessPiece?>, move: ChessAction, epSquare: Int): List<ChessPiece?> {
            val b = board.toMutableList()
            val moving = b[move.from] ?: return b
            b[move.from] = null

            // En passant capture
            if (moving.type == ChessPieceType.PAWN && move.to == epSquare && board[move.to] == null) {
                val capRow = move.from / 8
                val capCol = move.to % 8
                b[capRow * 8 + capCol] = null
            }

            // Castling rook shift
            if (moving.type == ChessPieceType.KING && abs((move.to % 8) - (move.from % 8)) == 2) {
                val row = move.from / 8
                if (move.to % 8 == 6) { // kingside
                    b[row * 8 + 5] = b[row * 8 + 7]
                    b[row * 8 + 7] = null
                } else if (move.to % 8 == 2) { // queenside
                    b[row * 8 + 3] = b[row * 8 + 0]
                    b[row * 8 + 0] = null
                }
            }

            val placed = if (moving.type == ChessPieceType.PAWN && (move.to / 8 == 0 || move.to / 8 == 7)) {
                ChessPiece(moving.color, move.promotion ?: ChessPieceType.QUEEN)
            } else moving
            b[move.to] = placed
            return b
        }

        private fun generatePseudoLegalMoves(
            state: ChessState,
            color: ChessColor,
            playerIdx: Int
        ): List<ChessAction> {
            val moves = mutableListOf<ChessAction>()
            val board = state.board
            val opp = color.opposite()

            for (idx in 0..63) {
                val piece = board[idx] ?: continue
                if (piece.color != color) continue
                val r = idx / 8
                val c = idx % 8

                when (piece.type) {
                    ChessPieceType.PAWN -> {
                        val dir = if (color == ChessColor.WHITE) -1 else 1
                        val startRow = if (color == ChessColor.WHITE) 6 else 1
                        val promoRow = if (color == ChessColor.WHITE) 0 else 7
                        val oneStepR = r + dir
                        if (oneStepR in 0..7 && board[oneStepR * 8 + c] == null) {
                            addPawnDest(moves, playerIdx, idx, oneStepR * 8 + c, oneStepR == promoRow)
                            val twoStepR = r + 2 * dir
                            if (r == startRow && board[twoStepR * 8 + c] == null) {
                                moves.add(ChessAction(playerIdx, idx, twoStepR * 8 + c))
                            }
                        }
                        for (dc in listOf(-1, 1)) {
                            val nc = c + dc
                            if (oneStepR in 0..7 && nc in 0..7) {
                                val targetIdx = oneStepR * 8 + nc
                                val target = board[targetIdx]
                                if ((target != null && target.color == opp) || targetIdx == state.enPassantSquare) {
                                    addPawnDest(moves, playerIdx, idx, targetIdx, oneStepR == promoRow)
                                }
                            }
                        }
                    }

                    ChessPieceType.KNIGHT -> {
                        val offsets = listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)
                        for ((dr, dc) in offsets) {
                            val nr = r + dr; val nc = c + dc
                            if (nr in 0..7 && nc in 0..7) {
                                val dest = board[nr * 8 + nc]
                                if (dest == null || dest.color == opp) {
                                    moves.add(ChessAction(playerIdx, idx, nr * 8 + nc))
                                }
                            }
                        }
                    }

                    ChessPieceType.BISHOP -> addSlidingMoves(board, moves, playerIdx, idx, color, listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1))
                    ChessPieceType.ROOK -> addSlidingMoves(board, moves, playerIdx, idx, color, listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1))
                    ChessPieceType.QUEEN -> addSlidingMoves(
                        board, moves, playerIdx, idx, color,
                        listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1, -1 to 0, 1 to 0, 0 to -1, 0 to 1)
                    )

                    ChessPieceType.KING -> {
                        for (dr in -1..1) {
                            for (dc in -1..1) {
                                if (dr == 0 && dc == 0) continue
                                val nr = r + dr; val nc = c + dc
                                if (nr in 0..7 && nc in 0..7) {
                                    val dest = board[nr * 8 + nc]
                                    if (dest == null || dest.color == opp) {
                                        moves.add(ChessAction(playerIdx, idx, nr * 8 + nc))
                                    }
                                }
                            }
                        }
                        // Castling
                        val homeRow = if (color == ChessColor.WHITE) 7 else 0
                        val kingHome = homeRow * 8 + 4
                        if (idx == kingHome && !isSquareAttacked(board, kingHome, opp)) {
                            val canKingSide = if (color == ChessColor.WHITE) state.whiteCastleKing else state.blackCastleKing
                            if (canKingSide &&
                                board[homeRow * 8 + 5] == null &&
                                board[homeRow * 8 + 6] == null &&
                                board[homeRow * 8 + 7] == ChessPiece(color, ChessPieceType.ROOK) &&
                                !isSquareAttacked(board, homeRow * 8 + 5, opp) &&
                                !isSquareAttacked(board, homeRow * 8 + 6, opp)
                            ) {
                                moves.add(ChessAction(playerIdx, idx, homeRow * 8 + 6))
                            }
                            val canQueenSide = if (color == ChessColor.WHITE) state.whiteCastleQueen else state.blackCastleQueen
                            if (canQueenSide &&
                                board[homeRow * 8 + 3] == null &&
                                board[homeRow * 8 + 2] == null &&
                                board[homeRow * 8 + 1] == null &&
                                board[homeRow * 8 + 0] == ChessPiece(color, ChessPieceType.ROOK) &&
                                !isSquareAttacked(board, homeRow * 8 + 3, opp) &&
                                !isSquareAttacked(board, homeRow * 8 + 2, opp)
                            ) {
                                moves.add(ChessAction(playerIdx, idx, homeRow * 8 + 2))
                            }
                        }
                    }
                }
            }
            return moves
        }

        private fun addPawnDest(
            moves: MutableList<ChessAction>,
            playerIdx: Int,
            from: Int,
            to: Int,
            isPromotion: Boolean
        ) {
            if (isPromotion) {
                listOf(ChessPieceType.QUEEN, ChessPieceType.ROOK, ChessPieceType.BISHOP, ChessPieceType.KNIGHT).forEach {
                    moves.add(ChessAction(playerIdx, from, to, it))
                }
            } else {
                moves.add(ChessAction(playerIdx, from, to))
            }
        }

        private fun addSlidingMoves(
            board: List<ChessPiece?>,
            moves: MutableList<ChessAction>,
            playerIdx: Int,
            from: Int,
            color: ChessColor,
            dirs: List<Pair<Int, Int>>
        ) {
            val r = from / 8; val c = from % 8
            for ((dr, dc) in dirs) {
                var nr = r + dr; var nc = c + dc
                while (nr in 0..7 && nc in 0..7) {
                    val destIdx = nr * 8 + nc
                    val dest = board[destIdx]
                    if (dest == null) {
                        moves.add(ChessAction(playerIdx, from, destIdx))
                    } else {
                        if (dest.color != color) moves.add(ChessAction(playerIdx, from, destIdx))
                        break
                    }
                    nr += dr; nc += dc
                }
            }
        }
    }

    override fun validate(state: ChessState, action: ChessAction): ActionValidation {
        if (action.isUndo) {
            return if (state.undoStack.isNotEmpty()) ActionValidation.Valid
            else ActionValidation.Invalid("حرکتی برای بازگشت وجود ندارد.")
        }
        if (state.status != MatchStatus.IN_PROGRESS) return ActionValidation.Invalid("بازی پایان یافته است.")
        if (action.timeoutFlag) return ActionValidation.Valid
        if (action.playerIndex != state.currentPlayerIndex) return ActionValidation.Invalid("نوبت شما نیست.")
        val legal = generateLegalMoves(state, state.activeColor)
        val match = legal.any {
            it.from == action.from && it.to == action.to &&
                (it.promotion == null || it.promotion == (action.promotion ?: ChessPieceType.QUEEN))
        }
        return if (match) ActionValidation.Valid else ActionValidation.Invalid("حرکت شطرنج غیرمجاز است.")
    }

    override fun legalActions(state: ChessState, playerIndex: Int): List<ChessAction> {
        if (state.status != MatchStatus.IN_PROGRESS || state.currentPlayerIndex != playerIndex) return emptyList()
        return generateLegalMoves(state, state.activeColor)
    }

    override fun isTerminal(state: ChessState): Boolean {
        if (state.status == MatchStatus.FINISHED) return true
        if (state.halfMoveClock >= 100) return true
        if (hasInsufficientMaterial(state.board)) return true
        if ((state.positionCounts[state.positionKey()] ?: 0) >= 3) return true
        return generateLegalMoves(state, state.activeColor).isEmpty()
    }

    override fun computeResult(state: ChessState): GameResult? {
        if (state.halfMoveClock >= 100) {
            return GameResult(emptyList(), true, mapOf(0 to 1, 1 to 1), "تساوی به دلیل قانون ۵۰ حرکت")
        }
        if (hasInsufficientMaterial(state.board)) {
            return GameResult(emptyList(), true, mapOf(0 to 1, 1 to 1), "تساوی به دلیل کمبود مهره")
        }
        if ((state.positionCounts[state.positionKey()] ?: 0) >= 3) {
            return GameResult(emptyList(), true, mapOf(0 to 1, 1 to 1), "تساوی به دلیل تکرار سه‌گانه وضعیت")
        }
        val legal = generateLegalMoves(state, state.activeColor)
        if (legal.isEmpty()) {
            return if (isInCheck(state.board, state.activeColor)) {
                val winner = 1 - state.currentPlayerIndex
                GameResult(
                    winnerIndices = listOf(winner),
                    isDraw = false,
                    scores = mapOf(winner to 1, state.currentPlayerIndex to 0),
                    reasonFa = "کیش و مات! ${state.players[winner].name} برنده شد."
                )
            } else {
                GameResult(emptyList(), true, mapOf(0 to 1, 1 to 1), "پات! بازی مساوی شد.")
            }
        }
        return null
    }
}

class ChessEngine : GameEngine<ChessState, ChessAction> {
    override val gameId: GameId = GameId.CHESS
    override val rules = ChessRules()

    override fun createInitialState(config: GameMatchConfig, seed: Long): ChessState {
        val clockMs = config.chessClockSeconds * 1000L
        val incMs = config.chessIncrementSeconds * 1000L
        val initial = ChessState(
            players = config.players.take(2),
            clockEnabled = clockMs > 0L,
            whiteTimeMillis = clockMs,
            blackTimeMillis = clockMs,
            incrementMillis = incMs
        )
        val key = initial.positionKey()
        return initial.copy(positionCounts = mapOf(key to 1))
    }

    override fun applyAction(state: ChessState, action: ChessAction): ChessState {
        require(rules.validate(state, action) is ActionValidation.Valid)
        if (action.isUndo) {
            val prev = state.undoStack.last()
            return state.copy(
                board = prev.board,
                currentPlayerIndex = prev.currentPlayerIndex,
                whiteCastleKing = prev.whiteCastleKing,
                whiteCastleQueen = prev.whiteCastleQueen,
                blackCastleKing = prev.blackCastleKing,
                blackCastleQueen = prev.blackCastleQueen,
                enPassantSquare = prev.enPassantSquare,
                halfMoveClock = prev.halfMoveClock,
                inCheckColor = prev.inCheckColor,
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
        if (action.timeoutFlag) {
            val winner = 1 - action.playerIndex
            return state.copy(
                status = MatchStatus.FINISHED,
                result = GameResult(
                    winnerIndices = listOf(winner),
                    isDraw = false,
                    scores = mapOf(winner to 1, action.playerIndex to 0),
                    reasonFa = "اتمام زمان! ${state.players[winner].name} برنده شد."
                )
            )
        }

        val undoSnapshot = ChessUndoSnapshot(
            board = state.board,
            currentPlayerIndex = state.currentPlayerIndex,
            whiteCastleKing = state.whiteCastleKing,
            whiteCastleQueen = state.whiteCastleQueen,
            blackCastleKing = state.blackCastleKing,
            blackCastleQueen = state.blackCastleQueen,
            enPassantSquare = state.enPassantSquare,
            halfMoveClock = state.halfMoveClock,
            inCheckColor = state.inCheckColor
        )
        val moving = state.board[action.from]!!
        val target = state.board[action.to]
        val isEnPassant = moving.type == ChessPieceType.PAWN && action.to == state.enPassantSquare && target == null
        val captured = if (isEnPassant) state.board[(action.from / 8) * 8 + (action.to % 8)] else target
        val nextBoard = ChessRules.applyBoardTransform(state.board, action, state.enPassantSquare)

        // Update castling rights
        var wk = state.whiteCastleKing
        var wq = state.whiteCastleQueen
        var bk = state.blackCastleKing
        var bq = state.blackCastleQueen
        if (moving.type == ChessPieceType.KING) {
            if (moving.color == ChessColor.WHITE) { wk = false; wq = false } else { bk = false; bq = false }
        }
        if (action.from == 63 || action.to == 63) wk = false
        if (action.from == 56 || action.to == 56) wq = false
        if (action.from == 7 || action.to == 7) bk = false
        if (action.from == 0 || action.to == 0) bq = false

        val nextEp = if (moving.type == ChessPieceType.PAWN && abs(action.to / 8 - action.from / 8) == 2) {
            ((action.from / 8 + action.to / 8) / 2) * 8 + (action.from % 8)
        } else -1

        val nextHalfMove = if (moving.type == ChessPieceType.PAWN || captured != null) 0 else state.halfMoveClock + 1
        val nextColor = state.activeColor.opposite()
        val inCheck = if (ChessRules.isInCheck(nextBoard, nextColor)) nextColor else null

        val baseNotation = buildNotation(moving, action, captured != null, inCheck != null)
        val record = ChessMoveRecord(action.from, action.to, baseNotation, captured)

        val nextWhiteMs = if (state.clockEnabled && state.currentPlayerIndex == 0) state.whiteTimeMillis + state.incrementMillis else state.whiteTimeMillis
        val nextBlackMs = if (state.clockEnabled && state.currentPlayerIndex == 1) state.blackTimeMillis + state.incrementMillis else state.blackTimeMillis

        val intermediate = state.copy(
            board = nextBoard,
            currentPlayerIndex = 1 - state.currentPlayerIndex,
            whiteCastleKing = wk,
            whiteCastleQueen = wq,
            blackCastleKing = bk,
            blackCastleQueen = bq,
            enPassantSquare = nextEp,
            halfMoveClock = nextHalfMove,
            moveHistory = state.moveHistory + record,
            boardSnapshots = state.boardSnapshots + listOf(nextBoard),
            whiteTimeMillis = nextWhiteMs,
            blackTimeMillis = nextBlackMs,
            inCheckColor = inCheck,
            undoStack = (state.undoStack + undoSnapshot).takeLast(40),
            moveCount = state.moveCount + 1,
            turnId = state.turnId + 1,
            stateVersion = state.stateVersion + 1
        )
        val key = intermediate.positionKey()
        val nextCounts = state.positionCounts.toMutableMap().apply { put(key, (this[key] ?: 0) + 1) }
        val withKey = intermediate.copy(positionCounts = nextCounts)

        val result = rules.computeResult(withKey)
        return if (result != null) withKey.copy(status = MatchStatus.FINISHED, result = result) else withKey
    }

    private fun buildNotation(piece: ChessPiece, action: ChessAction, isCap: Boolean, isCheck: Boolean): String {
        if (piece.type == ChessPieceType.KING && abs((action.to % 8) - (action.from % 8)) == 2) {
            return if (action.to % 8 == 6) "O-O" else "O-O-O"
        }
        val prefix = piece.type.promoCode
        val fromFile = if (piece.type == ChessPieceType.PAWN && isCap) "${'a' + (action.from % 8)}" else ""
        val cap = if (isCap) "x" else ""
        val dest = ChessRules.squareName(action.to)
        val promo = if (action.promotion != null && piece.type == ChessPieceType.PAWN) "=${action.promotion.promoCode}" else ""
        val chk = if (isCheck) "+" else ""
        return "$prefix$fromFile$cap$dest$promo$chk"
    }

    override fun stateFromJson(json: JSONObject): ChessState {
        val pArr = json.getJSONArray("players")
        val players = List(pArr.length()) { GamePlayerConfig.fromJson(pArr.getJSONObject(it)) }
        val bArr = json.getJSONArray("board")
        val board = List(bArr.length()) { ChessPiece.decode(bArr.getString(it)) }
        val hArr = json.getJSONArray("moveHistory")
        val history = List(hArr.length()) { ChessMoveRecord.fromJson(hArr.getJSONObject(it)) }
        val countsObj = json.optJSONObject("positionCounts")
        val counts = mutableMapOf<String, Int>()
        countsObj?.keys()?.forEach { k -> counts[k] = countsObj.getInt(k) }
        val snapArr = json.optJSONArray("boardSnapshots")
        val snapshots = if (snapArr != null && snapArr.length() > 0) {
            List(snapArr.length()) { i ->
                val inner = snapArr.getJSONArray(i)
                List(inner.length()) { j -> ChessPiece.decode(inner.getString(j)) }
            }
        } else listOf(board)
        val undoArr = json.optJSONArray("undoStack")
        val undoStack = if (undoArr != null) {
            List(undoArr.length()) { ChessUndoSnapshot.fromJson(undoArr.getJSONObject(it)) }
        } else emptyList()

        return ChessState(
            players = players,
            currentPlayerIndex = json.getInt("currentPlayerIndex"),
            turnId = json.getLong("turnId"),
            stateVersion = json.getLong("stateVersion"),
            status = MatchStatus.valueOf(json.getString("status")),
            result = if (json.has("result")) GameResult.fromJson(json.getJSONObject("result")) else null,
            moveCount = json.getInt("moveCount"),
            board = board,
            whiteCastleKing = json.optBoolean("whiteCastleKing", true),
            whiteCastleQueen = json.optBoolean("whiteCastleQueen", true),
            blackCastleKing = json.optBoolean("blackCastleKing", true),
            blackCastleQueen = json.optBoolean("blackCastleQueen", true),
            enPassantSquare = json.optInt("enPassantSquare", -1),
            halfMoveClock = json.optInt("halfMoveClock", 0),
            positionCounts = counts,
            moveHistory = history,
            boardSnapshots = snapshots,
            clockEnabled = json.optBoolean("clockEnabled", false),
            whiteTimeMillis = json.optLong("whiteTimeMillis", 0L),
            blackTimeMillis = json.optLong("blackTimeMillis", 0L),
            incrementMillis = json.optLong("incrementMillis", 0L),
            inCheckColor = if (json.has("inCheckColor")) ChessColor.valueOf(json.getString("inCheckColor")) else null,
            undoStack = undoStack
        )
    }

    override fun actionFromJson(json: JSONObject): ChessAction = ChessAction(
        playerIndex = json.getInt("playerIndex"),
        from = json.getInt("from"),
        to = json.getInt("to"),
        promotion = if (json.has("promotion")) ChessPieceType.valueOf(json.getString("promotion")) else null,
        timeoutFlag = json.optBoolean("timeoutFlag", false),
        isUndo = json.optBoolean("isUndo", false)
    )
}
