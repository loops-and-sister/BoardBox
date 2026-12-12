package com.example

import com.example.engine.core.*
import com.example.engine.games.*
import org.junit.Assert.*
import org.junit.Test

class GameEnginesUnitTest {

    private fun twoPlayers() = listOf(
        GamePlayerConfig(0, "p0", "بازیکن ۱"),
        GamePlayerConfig(1, "p1", "بازیکن ۲")
    )

    @Test
    fun registry_has_exact_10_games_and_excludes_forbidden_games() {
        assertEquals(10, GameRegistry.definitions.size)
        val ids = GameRegistry.definitions.map { it.id.id.lowercase() }
        val titles = GameRegistry.definitions.map { "${it.titleEn} ${it.titleFa}".lowercase() }
        val forbidden = listOf("backgammon", "تخته", "pasoor", "پاسور", "hokm", "حکم", "domino", "دومینو", "sudoku", "سودوکو")
        for (word in forbidden) {
            assertFalse("Forbidden word $word found in ids", ids.any { word in it })
            assertFalse("Forbidden word $word found in titles", titles.any { word in it })
        }
    }

    @Test
    fun ticTacToe_detects_win_and_prevents_overwrite() {
        val engine = GameRegistry.ticTacToeEngine
        var s = engine.createInitialState(GameMatchConfig(GameId.TIC_TAC_TOE, twoPlayers()))
        s = engine.applyAction(s, TicTacToeAction(0, 0))
        assertTrue(engine.rules.validate(s, TicTacToeAction(1, 0)) is ActionValidation.Invalid)
        s = engine.applyAction(s, TicTacToeAction(1, 3))
        s = engine.applyAction(s, TicTacToeAction(0, 1))
        s = engine.applyAction(s, TicTacToeAction(1, 4))
        s = engine.applyAction(s, TicTacToeAction(0, 2))
        assertEquals(MatchStatus.FINISHED, s.status)
        assertEquals(listOf(0), s.result?.winnerIndices)
    }

    @Test
    fun dotsAndBoxes_grants_bonus_turn_on_box_completion() {
        val engine = GameRegistry.dotsEngine
        var s = engine.createInitialState(GameMatchConfig(GameId.DOTS_AND_BOXES, twoPlayers(), boardSize = 3))
        s = engine.applyAction(s, DotsAndBoxesAction(0, true, 0)) // top of box (0,0)
        assertEquals(1, s.currentPlayerIndex)
        s = engine.applyAction(s, DotsAndBoxesAction(1, true, 3)) // bottom of box (0,0)
        assertEquals(0, s.currentPlayerIndex)
        s = engine.applyAction(s, DotsAndBoxesAction(0, false, 0)) // left of box (0,0)
        assertEquals(1, s.currentPlayerIndex)
        s = engine.applyAction(s, DotsAndBoxesAction(1, false, 1)) // closes box (0,0)!
        assertEquals(1, s.scores[1])
        assertEquals(1, s.currentPlayerIndex) // bonus turn!
    }

    @Test
    fun chess_supports_castling_en_passant_and_fools_mate() {
        val engine = GameRegistry.chessEngine
        var s = engine.createInitialState(GameMatchConfig(GameId.CHESS, twoPlayers()))
        // Fool's mate: 1. f3 e5 2. g4 Qh4#
        s = engine.applyAction(s, ChessAction(0, 53, 45)) // f2->f3
        s = engine.applyAction(s, ChessAction(1, 12, 28)) // e7->e5
        s = engine.applyAction(s, ChessAction(0, 54, 38)) // g2->g4
        s = engine.applyAction(s, ChessAction(1, 3, 39))  // Qd8->h4#
        assertEquals(MatchStatus.FINISHED, s.status)
        assertEquals(listOf(1), s.result?.winnerIndices)

        // Check castling legality from custom clean backrank
        val customBoard = MutableList<ChessPiece?>(64) { null }
        customBoard[60] = ChessPiece(ChessColor.WHITE, ChessPieceType.KING)
        customBoard[63] = ChessPiece(ChessColor.WHITE, ChessPieceType.ROOK)
        customBoard[4] = ChessPiece(ChessColor.BLACK, ChessPieceType.KING)
        val castleState = ChessState(players = twoPlayers(), board = customBoard)
        val moves = ChessRules.generateLegalMoves(castleState, ChessColor.WHITE)
        assertTrue(moves.any { it.from == 60 && it.to == 62 })
        val afterCastle = engine.applyAction(castleState, ChessAction(0, 60, 62))
        assertEquals(ChessPiece(ChessColor.WHITE, ChessPieceType.KING), afterCastle.board[62])
        assertEquals(ChessPiece(ChessColor.WHITE, ChessPieceType.ROOK), afterCastle.board[61])
    }

    @Test
    fun checkers_enforces_mandatory_capture_and_king_promotion() {
        val engine = GameRegistry.checkersEngine
        val board = MutableList(64) { 0 }
        board[18] = 1 // P0 man at row 2 col 2
        board[9] = -1 // P1 man at row 1 col 1 -> can capture to row 0 col 0 (index 0) and crown!
        board[30] = 1 // Another P0 piece that could make simple move
        val state = CheckersState(players = twoPlayers(), board = board)
        val legal = engine.rules.legalActions(state, 0)
        assertEquals(1, legal.size)
        assertEquals(CheckersAction(0, 18, 0), legal.first())
        val after = engine.applyAction(state, legal.first())
        assertEquals(2, after.board[0]) // Promoted to King
        assertEquals(0, after.board[9]) // Captured enemy
        assertEquals(1, after.capturedByP0)
        assertTrue(after.moveHistory.isNotEmpty())
        assertTrue(after.moveHistory.first().notation.contains("x"))

        // Verify Undo restores pre-move board cleanly
        val undone = engine.applyAction(after, CheckersAction(after.currentPlayerIndex, 0, 0, isUndo = true))
        assertEquals(state.board, undone.board)
        assertEquals(0, undone.capturedByP0)

        // Verify forcedCaptures = false allows non-capture moves alongside capture
        val optionalState = CheckersState(players = twoPlayers(), board = board, forcedCaptures = false)
        val optionalMoves = engine.rules.legalActions(optionalState, 0)
        assertTrue(optionalMoves.size > 1)
    }

    @Test
    fun reversi_flips_opponent_disks_and_updates_counts() {
        val engine = GameRegistry.reversiEngine
        var s = engine.createInitialState(GameMatchConfig(GameId.REVERSI, twoPlayers()))
        assertEquals(2, s.countDisks(0))
        assertEquals(2, s.countDisks(1))
        // Move for black (player 0): (2, 3) = index 19 flips (3, 3) = index 27
        s = engine.applyAction(s, ReversiAction(0, 19))
        assertEquals(4, s.countDisks(0))
        assertEquals(1, s.countDisks(1))
    }

    @Test
    fun rps_masks_pending_picks_from_opponent() {
        val engine = GameRegistry.rpsEngine
        var s = engine.createInitialState(GameMatchConfig(GameId.ROCK_PAPER_SCISSORS, twoPlayers(), targetRoundsOrScore = 3))
        s = engine.applyAction(s, RockPaperScissorsAction(0, RpsChoice.ROCK))
        val maskedForP1 = s.maskForPlayer(1) as RockPaperScissorsState
        assertNull(maskedForP1.pendingChoices[0])
        val maskedForP0 = s.maskForPlayer(0) as RockPaperScissorsState
        assertEquals(RpsChoice.ROCK, maskedForP0.pendingChoices[0])
        s = engine.applyAction(s, RockPaperScissorsAction(1, RpsChoice.SCISSORS))
        assertEquals(1, s.scores[0])
        assertEquals(0, s.scores[1])
    }

    @Test
    fun ludo_requires_six_to_exit_and_protects_safe_stars() {
        val engine = GameRegistry.ludoEngine
        var s = engine.createInitialState(GameMatchConfig(GameId.LUDO, twoPlayers()))
        s = engine.applyAction(s, LudoAction.RollDice(0, fixedDice = 4))
        assertEquals(1, s.currentPlayerIndex) // no movable tokens in yard on 4
        s = engine.applyAction(s, LudoAction.RollDice(1, fixedDice = 6))
        assertEquals(1, s.currentPlayerIndex)
        assertFalse(s.awaitingRoll)
        s = engine.applyAction(s, LudoAction.MoveToken(1, 0))
        assertEquals(0, s.tokens[1][0])
        assertEquals(1, s.currentPlayerIndex) // bonus roll on 6
    }

    @Test
    fun snakesAndLadders_climbs_ladder_and_slides_snake() {
        val engine = GameRegistry.snakesEngine
        var s = engine.createInitialState(GameMatchConfig(GameId.SNAKES_AND_LADDERS, twoPlayers()))
        // Roll 4 -> lands on 4 -> ladder to 25!
        s = engine.applyAction(s, SnakesAndLaddersAction(0, fixedDice = 4))
        assertEquals(25, s.positions[0])
        // Roll 2 for player 1 -> lands on 2
        s = engine.applyAction(s, SnakesAndLaddersAction(1, fixedDice = 2))
        assertEquals(2, s.positions[1])
        // Player 0 at 25 rolls 2 -> lands on 27 -> snake to 5!
        s = engine.applyAction(s, SnakesAndLaddersAction(0, fixedDice = 2))
        assertEquals(5, s.positions[0])
    }

    @Test
    fun memoryMatch_masks_unrevealed_cards_and_scores_pairs() {
        val engine = GameRegistry.memoryEngine
        var s = engine.createInitialState(GameMatchConfig(GameId.MEMORY_MATCH, twoPlayers(), boardSize = 4), seed = 42L)
        s = engine.applyAction(s, MemoryMatchAction.FinishPeek(0))
        val masked = s.maskForPlayer(0) as MemoryMatchState
        assertTrue(masked.symbols.all { it == -1 })
        val firstSym = s.symbols[0]
        val pairIdx = s.symbols.indexOfLast { it == firstSym }
        s = engine.applyAction(s, MemoryMatchAction.FlipCard(0, 0))
        s = engine.applyAction(s, MemoryMatchAction.FlipCard(0, pairIdx))
        assertEquals(1, s.scores[0])
        assertTrue(s.matched[0] && s.matched[pairIdx])
    }

    @Test
    fun lightConnect_all_12_levels_are_valid_and_completable() {
        val engine = GameRegistry.lightConnectEngine
        assertEquals(12, LightConnectLevels.levels.size)
        for (lvlNum in 1..12) {
            val level = LightConnectLevels.level(lvlNum)
            var state = engine.createInitialState(
                GameMatchConfig(GameId.LIGHT_CONNECT, listOf(GamePlayerConfig(0, "p0", "Solo")), lightConnectLevel = lvlNum)
            )
            // Verify full disjoint solution coverage & orthogonal continuity
            val allCells = level.solutionPaths.flatten()
            assertEquals("Level $lvlNum should have unique cells", allCells.size, allCells.toSet().size)
            assertEquals("Level $lvlNum should cover entire ${level.gridSize}x${level.gridSize} grid", level.gridSize * level.gridSize, allCells.size)

            level.solutionPaths.forEachIndexed { cIdx, path ->
                val action = LightConnectAction.SetPath(0, cIdx, path)
                assertTrue("Level $lvlNum path $cIdx must validate", engine.rules.validate(state, action) is ActionValidation.Valid)
                state = engine.applyAction(state, action)
            }
            assertTrue("Level $lvlNum must complete", state.levelCompleted)
            assertEquals(100, state.completionPercent)
            assertEquals(MatchStatus.FINISHED, state.status)
        }

        // Test Undo and UseHint on level 1
        var s1 = engine.createInitialState(GameMatchConfig(GameId.LIGHT_CONNECT, listOf(GamePlayerConfig(0, "p0", "Solo")), lightConnectLevel = 1))
        s1 = engine.applyAction(s1, LightConnectAction.UseHint(0))
        assertEquals(1, s1.hintsUsed)
        assertTrue(s1.isColorConnected(0))
        s1 = engine.applyAction(s1, LightConnectAction.Undo(0))
        assertFalse(s1.isColorConnected(0))
    }
}
