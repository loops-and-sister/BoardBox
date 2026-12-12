package com.example

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.engine.core.GameId
import com.example.engine.core.MatchStatus
import com.example.engine.games.*
import com.example.engine.training.TrainingExercises
import com.example.engine.training.TrainingOutcome
import com.example.ui.boards.LudoMotionPath
import com.example.ui.boards.SnakesMotionPath
import com.example.ui.screens.TutorialScreen
import com.example.ui.theme.BoardBoxTheme
import com.example.ui.theme.BoardThemeId
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TrainingAndAnimationUnitTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun all_10_games_have_isolated_rule_checked_exercises_and_dots_and_boxes_has_5() {
        GameId.entries.forEach { gameId ->
            val list = TrainingExercises.exercisesFor(gameId)
            assertTrue("Expected >= 3 exercises for ${gameId.id}", list.size >= 3)
            list.forEachIndexed { idx, ex ->
                assertEquals(gameId, ex.gameId)
                assertEquals(idx, ex.index)
                assertTrue(ex.titleFa.isNotBlank())
                assertTrue(ex.objectiveFa.isNotBlank())
                assertTrue(ex.hintFa.isNotBlank())
                assertNotNull(ex.createInitialState())
            }
        }
        assertEquals(5, TrainingExercises.exercisesFor(GameId.DOTS_AND_BOXES).size)
    }

    @Test
    fun dots_and_boxes_5_exercises_validate_rules_traps_double_captures_and_endgame() {
        val list = TrainingExercises.exercisesFor(GameId.DOTS_AND_BOXES)

        // Ex 1: First line
        val ex1 = list[0]
        val r1 = ex1.evaluateAction(ex1.createInitialState(), DotsAndBoxesAction(0, true, 0))
        assertTrue(r1.outcome is TrainingOutcome.Completed)

        // Ex 2: Close box (0,0) and keep bonus turn (bottom of (0,0) is hLines[3])
        val ex2 = list[1]
        val s2 = ex2.createInitialState()
        val r2Wrong = ex2.evaluateAction(s2, DotsAndBoxesAction(0, true, 11))
        assertTrue(r2Wrong.outcome is TrainingOutcome.Failed)
        val r2Ok = ex2.evaluateAction(s2, DotsAndBoxesAction(0, true, 3))
        assertTrue(r2Ok.outcome is TrainingOutcome.Completed)
        assertEquals(0, (r2Ok.nextState as DotsAndBoxesState).currentPlayerIndex)
        assertEquals(1, r2Ok.nextState.scores[0])

        // Ex 3: Double capture using shared vertical edge vLines[1]
        val ex3 = list[2]
        val s3 = ex3.createInitialState()
        val r3Ok = ex3.evaluateAction(s3, DotsAndBoxesAction(0, false, 1))
        assertTrue(r3Ok.outcome is TrainingOutcome.Completed)
        assertEquals(2, (r3Ok.nextState as DotsAndBoxesState).scores[0])

        // Ex 4: Avoid 3rd-side trap on box (0,0)
        val ex4 = list[3]
        val s4 = ex4.createInitialState()
        val r4Trap = ex4.evaluateAction(s4, DotsAndBoxesAction(0, true, 3))
        assertTrue(r4Trap.outcome is TrainingOutcome.Failed)
        val r4Safe = ex4.evaluateAction(s4, DotsAndBoxesAction(0, true, 11))
        assertTrue(r4Safe.outcome is TrainingOutcome.Completed)

        // Ex 5: Endgame 3-4 -> close vLines[10] (bonus turn) -> close hLines[11] -> win 5-4
        val ex5 = list[4]
        val s5 = ex5.createInitialState()
        val r5Trap = ex5.evaluateAction(s5, DotsAndBoxesAction(0, true, 11))
        assertTrue(r5Trap.outcome is TrainingOutcome.Failed)
        val r5Step1 = ex5.evaluateAction(s5, DotsAndBoxesAction(0, false, 10))
        assertTrue(r5Step1.outcome is TrainingOutcome.InProgress)
        val r5Step2 = ex5.evaluateAction(r5Step1.nextState, DotsAndBoxesAction(0, true, 11))
        assertTrue(r5Step2.outcome is TrainingOutcome.Completed)
        val s5End = r5Step2.nextState as DotsAndBoxesState
        assertEquals(MatchStatus.FINISHED, s5End.status)
        assertEquals(5, s5End.scores[0])
        assertEquals(4, s5End.scores[1])
    }

    @Test
    fun ludo_and_snakes_exercises_and_motion_paths_follow_exact_board_rules() {
        // Ludo all 3 exercises
        val ludoEx = TrainingExercises.exercisesFor(GameId.LUDO)
        val l1Roll = ludoEx[0].evaluateAction(ludoEx[0].createInitialState(), LudoAction.RollDice(0))
        assertTrue(l1Roll.outcome is TrainingOutcome.InProgress)
        val l1Move = ludoEx[0].evaluateAction(l1Roll.nextState, LudoAction.MoveToken(0, 0))
        assertTrue(l1Move.outcome is TrainingOutcome.Completed)
        assertEquals(0, (l1Move.nextState as LudoState).tokens[0][0])

        val l2Roll = ludoEx[1].evaluateAction(ludoEx[1].createInitialState(), LudoAction.RollDice(0))
        val l2Capture = ludoEx[1].evaluateAction(l2Roll.nextState, LudoAction.MoveToken(0, 0))
        assertTrue(l2Capture.outcome is TrainingOutcome.Completed)
        assertEquals(-1, (l2Capture.nextState as LudoState).tokens[1][0])

        val l3Roll = ludoEx[2].evaluateAction(ludoEx[2].createInitialState(), LudoAction.RollDice(0))
        val l3Goal = ludoEx[2].evaluateAction(l3Roll.nextState, LudoAction.MoveToken(0, 0))
        assertTrue(l3Goal.outcome is TrainingOutcome.Completed)
        assertEquals(MatchStatus.FINISHED, l3Goal.nextState.status)

        // LudoMotionPath waypoints
        val forwardWaypoints = LudoMotionPath.computeStepWaypoints(2, 0, 0, fromProgress = 2, toProgress = 5)
        assertEquals(3, forwardWaypoints.size)
        val captureWaypoints = LudoMotionPath.computeStepWaypoints(2, 1, 0, fromProgress = 2, toProgress = -1)
        assertEquals(3, captureWaypoints.size)
        assertEquals(LudoMotionPath.YARD_SPOTS[2][0].first.toFloat(), captureWaypoints.last().first)

        // Snakes & Ladders all 3 exercises
        val snEx = TrainingExercises.exercisesFor(GameId.SNAKES_AND_LADDERS)
        val sn1 = snEx[0].evaluateAction(snEx[0].createInitialState(), SnakesAndLaddersAction(0))
        assertTrue(sn1.outcome is TrainingOutcome.Completed)
        assertEquals(25, (sn1.nextState as SnakesAndLaddersState).positions[0])

        val sn2 = snEx[1].evaluateAction(snEx[1].createInitialState(), SnakesAndLaddersAction(0))
        assertTrue(sn2.outcome is TrainingOutcome.Completed)
        assertEquals(5, (sn2.nextState as SnakesAndLaddersState).positions[0])

        val sn3 = snEx[2].evaluateAction(snEx[2].createInitialState(), SnakesAndLaddersAction(0))
        assertTrue(sn3.outcome is TrainingOutcome.Completed)
        assertEquals(100, (sn3.nextState as SnakesAndLaddersState).positions[0])

        // SnakesMotionPath zigzag & Bezier curve
        val (x1, y1) = SnakesMotionPath.cellCenterNormalized(1)
        val (x10, _) = SnakesMotionPath.cellCenterNormalized(10)
        val (x11, y11) = SnakesMotionPath.cellCenterNormalized(11)
        assertTrue(x1 < x10)
        assertEquals(x10, x11, 0.001f)
        assertTrue(y11 < y1)

        val trailWaypoints = SnakesMotionPath.buildPathWaypointsNormalized(24, listOf(25, 26, 27, 5))
        assertEquals(3 + 12, trailWaypoints.size)
        val (endX, endY) = SnakesMotionPath.cellCenterNormalized(5)
        assertEquals(endX, trailWaypoints.last().xNorm, 0.01f)
        assertEquals(endY, trailWaypoints.last().yNorm, 0.01f)
    }

    @Test
    fun remaining_7_games_training_exercises_complete_with_expected_moves() {
        // Tic-Tac-Toe
        val tttEx = TrainingExercises.exercisesFor(GameId.TIC_TAC_TOE)
        assertTrue(tttEx[0].evaluateAction(tttEx[0].createInitialState(), TicTacToeAction(0, 2)).outcome is TrainingOutcome.Completed)
        assertTrue(tttEx[1].evaluateAction(tttEx[1].createInitialState(), TicTacToeAction(0, 2)).outcome is TrainingOutcome.Completed)
        assertTrue(tttEx[2].evaluateAction(tttEx[2].createInitialState(), TicTacToeAction(0, 6)).outcome is TrainingOutcome.Completed)

        // Chess
        val chessEx = TrainingExercises.exercisesFor(GameId.CHESS)
        assertTrue(chessEx[0].evaluateAction(chessEx[0].createInitialState(), ChessAction(0, 25, 10)).outcome is TrainingOutcome.Completed)
        assertTrue(chessEx[1].evaluateAction(chessEx[1].createInitialState(), ChessAction(0, 38, 14)).outcome is TrainingOutcome.Completed)
        assertTrue(
            chessEx[2].evaluateAction(
                chessEx[2].createInitialState(),
                ChessAction(0, 12, 4, promotion = ChessPieceType.QUEEN)
            ).outcome is TrainingOutcome.Completed
        )

        // Checkers
        val chkEx = TrainingExercises.exercisesFor(GameId.CHECKERS)
        assertTrue(chkEx[0].evaluateAction(chkEx[0].createInitialState(), CheckersAction(0, 42, 28)).outcome is TrainingOutcome.Completed)
        val chkDouble1 = chkEx[1].evaluateAction(chkEx[1].createInitialState(), CheckersAction(0, 49, 35))
        assertTrue(chkDouble1.outcome is TrainingOutcome.InProgress)
        val chkDouble2 = chkEx[1].evaluateAction(chkDouble1.nextState, CheckersAction(0, 35, 21))
        assertTrue(chkDouble2.outcome is TrainingOutcome.Completed)
        assertTrue(chkEx[2].evaluateAction(chkEx[2].createInitialState(), CheckersAction(0, 10, 1)).outcome is TrainingOutcome.Completed)

        // Reversi
        val revEx = TrainingExercises.exercisesFor(GameId.REVERSI)
        assertTrue(revEx[0].evaluateAction(revEx[0].createInitialState(), ReversiAction(0, 19)).outcome is TrainingOutcome.Completed)
        assertTrue(revEx[1].evaluateAction(revEx[1].createInitialState(), ReversiAction(0, 0)).outcome is TrainingOutcome.Completed)
        assertTrue(revEx[2].evaluateAction(revEx[2].createInitialState(), ReversiAction(0, 9)).outcome is TrainingOutcome.Failed)
        assertTrue(revEx[2].evaluateAction(revEx[2].createInitialState(), ReversiAction(0, 34)).outcome is TrainingOutcome.Completed)

        // RPS
        val rpsEx = TrainingExercises.exercisesFor(GameId.ROCK_PAPER_SCISSORS)
        assertTrue(rpsEx[0].evaluateAction(rpsEx[0].createInitialState(), RockPaperScissorsAction(0, RpsChoice.PAPER)).outcome is TrainingOutcome.Completed)
        assertTrue(rpsEx[1].evaluateAction(rpsEx[1].createInitialState(), RockPaperScissorsAction(0, RpsChoice.ROCK)).outcome is TrainingOutcome.Completed)
        assertTrue(rpsEx[2].evaluateAction(rpsEx[2].createInitialState(), RockPaperScissorsAction(0, RpsChoice.SCISSORS)).outcome is TrainingOutcome.Completed)

        // Memory Match (including mismatch autoResolve)
        val memEx = TrainingExercises.exercisesFor(GameId.MEMORY_MATCH)
        val mFlip0 = memEx[0].evaluateAction(memEx[0].createInitialState(), MemoryMatchAction.FlipCard(0, 0))
        val mMismatch = memEx[0].evaluateAction(mFlip0.nextState, MemoryMatchAction.FlipCard(0, 1))
        assertTrue(mMismatch.outcome is TrainingOutcome.InProgress)
        assertTrue(mMismatch.autoResolveDelayMs > 0L)
        val mResolved = memEx[0].autoResolve!!.invoke(mMismatch.nextState) as MemoryMatchState
        assertTrue(mResolved.flippedIndices.isEmpty())
        val mFlip0Again = memEx[0].evaluateAction(mResolved, MemoryMatchAction.FlipCard(0, 0))
        val mMatch = memEx[0].evaluateAction(mFlip0Again.nextState, MemoryMatchAction.FlipCard(0, 2))
        assertTrue(mMatch.outcome is TrainingOutcome.Completed)

        // Light Connect
        val lightEx = TrainingExercises.exercisesFor(GameId.LIGHT_CONNECT)
        assertTrue(
            lightEx[0].evaluateAction(
                lightEx[0].createInitialState(),
                LightConnectAction.SetPath(0, 0, listOf(0, 1, 2, 3))
            ).outcome is TrainingOutcome.Completed
        )
        val l2Part = lightEx[1].evaluateAction(
            lightEx[1].createInitialState(),
            LightConnectAction.SetPath(0, 1, listOf(1, 5, 9))
        )
        assertTrue(l2Part.outcome is TrainingOutcome.InProgress)
        val l2Done = lightEx[1].evaluateAction(
            l2Part.nextState,
            LightConnectAction.SetPath(0, 0, listOf(4, 8, 12, 13, 14, 10, 6))
        )
        assertTrue(l2Done.outcome is TrainingOutcome.Completed)
    }

    @Test
    fun tutorial_screen_renders_isolated_exercises_and_hints_cleanly() {
        composeTestRule.setContent {
            BoardBoxTheme(themeId = BoardThemeId.CLASSIC, reduceMotion = true) {
                TutorialScreen(initialGameId = GameId.DOTS_AND_BOXES, onBack = {})
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tutorial_practice_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("training_tab_dab_2_close_and_bonus").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("training_hint_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dots_and_boxes_canvas").performScrollTo().assertIsDisplayed()
    }
}
