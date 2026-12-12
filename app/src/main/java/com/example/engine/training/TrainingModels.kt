package com.example.engine.training

import com.example.engine.core.GameAction
import com.example.engine.core.GameId
import com.example.engine.core.GameState

sealed interface TrainingOutcome {
    data object Initial : TrainingOutcome
    data class InProgress(val messageFa: String) : TrainingOutcome
    data class Failed(val reasonFa: String) : TrainingOutcome
    data class Completed(val successFa: String) : TrainingOutcome
}

data class TrainingEvaluationResult(
    val nextState: GameState,
    val outcome: TrainingOutcome,
    val autoResolveDelayMs: Long = 0L
)

data class TrainingExercise(
    val id: String,
    val gameId: GameId,
    val index: Int,
    val titleFa: String,
    val objectiveFa: String,
    val hintFa: String,
    val diceOverride: Int? = null,
    val createInitialState: () -> GameState,
    val evaluateAction: (currentState: GameState, action: GameAction) -> TrainingEvaluationResult,
    val autoResolve: ((currentState: GameState) -> GameState?)? = null
)
