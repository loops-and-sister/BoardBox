package com.example.ui.boards

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameOptionsConfig
import com.example.engine.core.GameAction
import com.example.engine.core.GameId
import com.example.engine.core.MatchStatus
import com.example.engine.games.*
import com.example.ui.components.BoardBox3DTonalButton
import com.example.ui.components.LtrText
import com.example.ui.components.formatDurationFa
import com.example.ui.motion.AnimationController
import com.example.ui.theme.LocalBoardBoxTokens
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.NunitoFontFamily

@Composable
fun ChessBoard(
    state: ChessState,
    canInteract: Boolean,
    options: GameOptionsConfig = GameOptionsConfig(),
    onUndo: (() -> Unit)? = null,
    onAction: (GameAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalBoardBoxTokens.current
    val visual = tokens.forGame(GameId.CHESS).applyBoardStyle(options.boardStyleIndex)
    val reduceMotion = LocalReduceMotion.current

    var selectedSquare by remember(state.stateVersion) { mutableStateOf<Int?>(null) }
    var pendingPromotionMove by remember(state.stateVersion) { mutableStateOf<Pair<Int, Int>?>(null) }
    var reviewPlyIndex by remember(state.moveHistory.size) { mutableStateOf<Int?>(null) }

    val activeBoard = if (reviewPlyIndex != null && reviewPlyIndex in state.boardSnapshots.indices) {
        state.boardSnapshots[reviewPlyIndex!!]
    } else state.board
    val isReviewing = reviewPlyIndex != null && reviewPlyIndex != state.boardSnapshots.lastIndex
    val lastMove = state.moveHistory.lastOrNull()

    val legalMoves = remember(state.board, state.currentPlayerIndex, state.status) {
        if (state.status == MatchStatus.IN_PROGRESS) {
            ChessRules.generateLegalMoves(state, state.activeColor)
        } else emptyList()
    }
    val movesFromSelected = remember(selectedSquare, legalMoves) {
        legalMoves.filter { it.from == selectedSquare }
    }
    val destMap = remember(movesFromSelected) {
        movesFromSelected.groupBy { it.to }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (state.clockEnabled || (state.inCheckColor != null && state.status == MatchStatus.IN_PROGRESS)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.clockEnabled) {
                    ClockPill("سفید", state.whiteTimeMillis, state.currentPlayerIndex == 0)
                }
                if (state.inCheckColor != null && state.status == MatchStatus.IN_PROGRESS) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = "کیش به شاه ${if (state.inCheckColor == ChessColor.WHITE) "سفید" else "سیاه"}!",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                if (state.clockEnabled) {
                    ClockPill("سیاه", state.blackTimeMillis, state.currentPlayerIndex == 1)
                }
            }
        }

        // Full-width crisp Chess board with coordinates & vector pieces
        Surface(
            shape = RoundedCornerShape(tokens.cardCornerRadius),
            color = visual.boardInnerSurface,
            shadowElevation = 5.dp,
            border = androidx.compose.foundation.BorderStroke(tokens.frameBorderWidth, visual.boardFrame),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                for (r in 0..7) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        for (c in 0..7) {
                            val idx = r * 8 + c
                            val piece = activeBoard[idx]
                            val isDark = (r + c) % 2 == 1
                            val isSelected = selectedSquare == idx
                            val isLastMoveSq = lastMove != null && (lastMove.from == idx || lastMove.to == idx)
                            val targetOptions = destMap[idx]
                            val isLegalDest = canInteract && !isReviewing && targetOptions != null
                            val isCheckKing = piece?.type == ChessPieceType.KING && piece.color == state.inCheckColor

                            val baseBg = if (isDark) visual.cellDark else visual.cellLight
                            val targetBg = when {
                                isCheckKing -> Color(0xFFE53946).copy(alpha = 0.72f)
                                isSelected -> Color(0xFF4E6CF0).copy(alpha = 0.45f) // Reference Image 7 indigo highlight
                                options.showLegalAndLastMoves && isLastMoveSq -> tokens.colorScheme.primary.copy(alpha = 0.24f)
                                else -> baseBg
                            }
                            val bg by animateColorAsState(
                                targetValue = targetBg,
                                animationSpec = AnimationController.crispTween(reduceMotion, 180),
                                label = "chess_sq_$idx"
                            )

                            val hasOwnPiece = piece != null && piece.color == state.activeColor

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .background(bg)
                                    .testTag("chess_cell_$idx")
                                    .clickable(enabled = canInteract && !isReviewing && (isLegalDest || hasOwnPiece)) {
                                        if (isLegalDest && targetOptions != null) {
                                            if (targetOptions.size > 1 && targetOptions.any { it.promotion != null }) {
                                                pendingPromotionMove = selectedSquare!! to idx
                                            } else {
                                                selectedSquare = null
                                                onAction(targetOptions.first())
                                            }
                                        } else if (hasOwnPiece) {
                                            selectedSquare = if (selectedSquare == idx) null else idx
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (c == 0 && (options.showSquareNumbers || options.boardStyleIndex == 0)) {
                                    LtrText(
                                        text = "${8 - r}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = NunitoFontFamily,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (isDark) visual.cellLight.copy(alpha = 0.85f) else visual.cellDark,
                                        modifier = Modifier.align(Alignment.TopStart).padding(2.dp)
                                    )
                                }
                                if (r == 7 && (options.showSquareNumbers || options.boardStyleIndex == 0)) {
                                    LtrText(
                                        text = ('a' + c).toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = NunitoFontFamily,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (isDark) visual.cellLight.copy(alpha = 0.85f) else visual.cellDark,
                                        modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp)
                                    )
                                }

                                if (piece != null) {
                                    ChessPieceArt(
                                        piece = piece,
                                        visualTokens = visual,
                                        pieceStyleIndex = options.pieceStyleIndex,
                                        modifier = Modifier.fillMaxSize(0.88f)
                                    )
                                }

                                if (isLegalDest && options.showLegalAndLastMoves) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize(if (piece != null) 0.90f else 0.34f)
                                            .clip(CircleShape)
                                            .then(
                                                if (piece != null) {
                                                    Modifier.border(3.dp, Color(0xFF28B463), CircleShape)
                                                } else {
                                                    Modifier.background(Color(0xFF28B463).copy(alpha = 0.80f))
                                                }
                                            )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Compact Move Review & Optional Undo strip
        if (state.moveHistory.isNotEmpty() || (options.showUndoButton && onUndo != null && state.undoStack.isNotEmpty())) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isReviewing) "مرور حرکت ${reviewPlyIndex} از ${state.moveHistory.size}"
                        else "مرور حرکات (${state.moveHistory.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (isReviewing) {
                            BoardBox3DTonalButton(
                                onClick = { reviewPlyIndex = null },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Text("بازگشت به بازی", fontSize = 11.sp)
                            }
                        }
                        if (options.showUndoButton && onUndo != null && state.undoStack.isNotEmpty()) {
                            BoardBox3DTonalButton(
                                onClick = onUndo,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("chess_undo_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("بازگشت حرکت", fontSize = 11.sp)
                            }
                        }
                    }
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(state.moveHistory) { idx, rec ->
                        val ply = idx + 1
                        val selected = (reviewPlyIndex ?: state.boardSnapshots.lastIndex) == ply
                        FilterChip(
                            selected = selected,
                            onClick = {
                                reviewPlyIndex = if (ply == state.boardSnapshots.lastIndex) null else ply
                            },
                            label = {
                                LtrText(
                                    text = "${(idx / 2) + 1}${if (idx % 2 == 0) "." else "..."} ${rec.notation}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = NunitoFontFamily, fontSize = 12.sp)
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    pendingPromotionMove?.let { (fromSq, toSq) ->
        AlertDialog(
            onDismissRequest = { pendingPromotionMove = null },
            title = { Text("ارتقای سرباز") },
            text = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf(
                        ChessPieceType.QUEEN,
                        ChessPieceType.ROOK,
                        ChessPieceType.BISHOP,
                        ChessPieceType.KNIGHT
                    ).forEach { type ->
                        BoardBox3DTonalButton(
                            onClick = {
                                pendingPromotionMove = null
                                selectedSquare = null
                                onAction(ChessAction(state.currentPlayerIndex, fromSq, toSq, promotion = type))
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(modifier = Modifier.size(34.dp)) {
                                    ChessPieceArt(
                                        piece = ChessPiece(state.activeColor, type),
                                        visualTokens = visual
                                    )
                                }
                                Text(type.titleFa(), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }
}

@Composable
private fun ClockPill(label: String, millis: Long, active: Boolean) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            LtrText(
                text = formatDurationFa(millis),
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = NunitoFontFamily),
                fontWeight = FontWeight.Bold,
                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
