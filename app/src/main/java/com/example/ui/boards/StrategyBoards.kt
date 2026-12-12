package com.example.ui.boards

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LastPage
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameOptionsConfig
import com.example.engine.core.GameAction
import com.example.engine.core.GameId
import com.example.engine.core.MatchStatus
import com.example.engine.games.*
import com.example.ui.components.BoardBox3DIconButton
import com.example.ui.components.BoardBox3DTonalButton
import com.example.ui.components.LtrText
import com.example.ui.motion.AnimatedPopIn
import com.example.ui.motion.AnimationController
import com.example.ui.theme.LocalBoardBoxTokens
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.NunitoFontFamily
import kotlin.math.abs

@Composable
fun TicTacToeBoard(
    state: TicTacToeState,
    canInteract: Boolean,
    options: GameOptionsConfig = GameOptionsConfig(),
    onAction: (GameAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalBoardBoxTokens.current
    val visual = tokens.forGame(GameId.TIC_TAC_TOE).applyBoardStyle(options.boardStyleIndex)
    val reduceMotion = LocalReduceMotion.current
    val p0Color = tokens.playerColors[state.players[0].colorIndex % tokens.playerColors.size]
    val p1Color = tokens.playerColors[state.players[1].colorIndex % tokens.playerColors.size]

    val strikeProgress = remember(state.winningLine) { Animatable(0f) }
    LaunchedEffect(state.winningLine) {
        if (state.winningLine.size >= 3) {
            strikeProgress.snapTo(0f)
            strikeProgress.animateTo(1f, AnimationController.crispTween(reduceMotion, 360))
        }
    }

    Surface(
        shape = RoundedCornerShape(tokens.cardCornerRadius + 2.dp),
        color = visual.boardInnerSurface,
        shadowElevation = 5.dp,
        border = androidx.compose.foundation.BorderStroke(tokens.frameBorderWidth, visual.boardFrame),
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                for (r in 0..2) {
                    Row(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        for (c in 0..2) {
                            val idx = r * 3 + c
                            val valCell = state.board[idx]
                            val isWinCell = idx in state.winningLine
                            val cellBg = if (isWinCell) {
                                lerp(tokens.glowAccent, Color.White, 0.72f)
                            } else {
                                visual.cellLight
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(cellBg)
                                    .border(
                                        width = if (isWinCell) 2.5.dp else 1.5.dp,
                                        color = if (isWinCell) tokens.glowAccent else visual.boardFrame.copy(alpha = 0.28f),
                                        shape = RoundedCornerShape(18.dp)
                                    )
                                    .testTag("ttt_cell_$idx")
                                    .clickable(enabled = canInteract && valCell == -1 && state.status == MatchStatus.IN_PROGRESS) {
                                        onAction(TicTacToeAction(state.currentPlayerIndex, idx))
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (valCell != -1) {
                                    AnimatedPopIn(triggerKey = "${idx}_${valCell}_${state.moveCount}") {
                                        Canvas(modifier = Modifier.fillMaxSize(0.58f)) {
                                            val stroke = size.minDimension * if (options.pieceStyleIndex == 2) 0.22f else 0.18f
                                            if (valCell == 0) {
                                                drawLine(
                                                    color = p0Color,
                                                    start = Offset(0f, 0f),
                                                    end = Offset(size.width, size.height),
                                                    strokeWidth = stroke,
                                                    cap = StrokeCap.Round
                                                )
                                                drawLine(
                                                    color = p0Color,
                                                    start = Offset(size.width, 0f),
                                                    end = Offset(0f, size.height),
                                                    strokeWidth = stroke,
                                                    cap = StrokeCap.Round
                                                )
                                            } else {
                                                drawCircle(
                                                    color = p1Color,
                                                    radius = size.minDimension * 0.44f,
                                                    style = Stroke(width = stroke)
                                                )
                                                if (options.pieceStyleIndex == 1) {
                                                    drawCircle(
                                                        color = p1Color.copy(alpha = 0.35f),
                                                        radius = size.minDimension * 0.20f
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (state.winningLine.size >= 3) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val startCell = state.winningLine.first()
                    val endCell = state.winningLine.last()
                    fun centerOf(cell: Int): Offset {
                        val rr = cell / 3
                        val cc = cell % 3
                        val cw = size.width / 3f
                        val ch = size.height / 3f
                        return Offset((cc + 0.5f) * cw, (rr + 0.5f) * ch)
                    }
                    val a = centerOf(startCell)
                    val b = centerOf(endCell)
                    val t = strikeProgress.value
                    val curB = Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
                    drawLine(
                        color = tokens.glowAccent,
                        start = a,
                        end = curB,
                        strokeWidth = 14f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

@Composable
fun DotsAndBoxesBoard(
    state: DotsAndBoxesState,
    canInteract: Boolean,
    options: GameOptionsConfig = GameOptionsConfig(),
    onAction: (GameAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalBoardBoxTokens.current
    val visual = tokens.forGame(GameId.DOTS_AND_BOXES).applyBoardStyle(options.boardStyleIndex)
    val reduceMotion = LocalReduceMotion.current
    val n = state.gridSize

    val boardWoodBg = if (options.boardStyleIndex == 0) Color(0xFFF3DEC0) else visual.boardInnerSurface

    val lastLineProgress = remember { Animatable(1f) }
    LaunchedEffect(state.stateVersion, reduceMotion) {
        if (reduceMotion || state.moveCount == 0 || state.lastLineIndex < 0) {
            lastLineProgress.snapTo(1f)
        } else {
            lastLineProgress.snapTo(0.15f)
            lastLineProgress.animateTo(1f, AnimationController.crispTween(false, 220))
        }
    }

    Surface(
        shape = RoundedCornerShape(tokens.cardCornerRadius + 2.dp),
        color = boardWoodBg,
        shadowElevation = 6.dp,
        border = androidx.compose.foundation.BorderStroke(tokens.frameBorderWidth, visual.boardFrame),
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .testTag("dots_and_boxes_canvas")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
                .pointerInput(state.stateVersion, canInteract) {
                    if (!canInteract || state.status != MatchStatus.IN_PROGRESS) return@pointerInput
                    detectTapGestures { tap ->
                        val stepX = size.width / n.toFloat()
                        val stepY = size.height / n.toFloat()
                        var bestDist = Float.MAX_VALUE
                        var bestIsH = true
                        var bestIdx = -1

                        for (r in 0..n) {
                            for (c in 0 until n) {
                                val idx = r * n + c
                                if (state.hLines[idx] != -1) continue
                                val cx = (c + 0.5f) * stepX
                                val cy = r * stepY
                                val d = abs(tap.x - cx) + abs(tap.y - cy)
                                if (abs(tap.x - cx) <= stepX * 0.48f && abs(tap.y - cy) <= stepY * 0.36f && d < bestDist) {
                                    bestDist = d
                                    bestIsH = true
                                    bestIdx = idx
                                }
                            }
                        }

                        for (r in 0 until n) {
                            for (c in 0..n) {
                                val idx = r * (n + 1) + c
                                if (state.vLines[idx] != -1) continue
                                val cx = c * stepX
                                val cy = (r + 0.5f) * stepY
                                val d = abs(tap.x - cx) + abs(tap.y - cy)
                                if (abs(tap.y - cy) <= stepY * 0.48f && abs(tap.x - cx) <= stepX * 0.36f && d < bestDist) {
                                    bestDist = d
                                    bestIsH = false
                                    bestIdx = idx
                                }
                            }
                        }

                        if (bestIdx != -1) {
                            onAction(DotsAndBoxesAction(state.currentPlayerIndex, bestIsH, bestIdx))
                        }
                    }
                }
        ) {
            val stepX = size.width / n.toFloat()
            val stepY = size.height / n.toFloat()

            // Subtle wood grain strips for Reference Image 2 tabletop feel
            for (g in 0..8) {
                val y = g * (size.height / 9f)
                drawLine(
                    color = visual.boardFrame.copy(alpha = 0.05f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 3f
                )
            }

            // Claimed boxes (Reference Image 2 bold solid player color tiles)
            for (r in 0 until n) {
                for (c in 0 until n) {
                    val owner = state.boxes[r * n + c]
                    if (owner != -1) {
                        val pColor = tokens.playerColors[state.players[owner].colorIndex % tokens.playerColors.size]
                        val topLeft = Offset(c * stepX + 6f, r * stepY + 6f)
                        val boxSize = Size(stepX - 12f, stepY - 12f)
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(lerp(pColor, Color.White, 0.25f), pColor.copy(alpha = 0.85f)),
                                start = topLeft,
                                end = Offset(topLeft.x + boxSize.width, topLeft.y + boxSize.height)
                            ),
                            topLeft = topLeft,
                            size = boxSize,
                            cornerRadius = CornerRadius(12f, 12f)
                        )
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.45f),
                            topLeft = topLeft,
                            size = boxSize,
                            cornerRadius = CornerRadius(12f, 12f),
                            style = Stroke(width = 2f)
                        )
                    }
                }
            }

            // Horizontal bars
            for (r in 0..n) {
                for (c in 0 until n) {
                    val idx = r * n + c
                    val owner = state.hLines[idx]
                    val start = Offset(c * stepX, r * stepY)
                    val end = Offset((c + 1) * stepX, r * stepY)
                    if (owner == -1) {
                        drawLine(
                            color = visual.boardFrame.copy(alpha = 0.20f),
                            start = start,
                            end = end,
                            strokeWidth = 6f,
                            cap = StrokeCap.Round
                        )
                    } else {
                        val pColor = tokens.playerColors[state.players[owner].colorIndex % tokens.playerColors.size]
                        val isNewest = state.lastLineHorizontal == true && state.lastLineIndex == idx
                        val isLast = options.showLegalAndLastMoves && isNewest
                        val drawFrac = if (isNewest) lastLineProgress.value else 1f
                        val animEnd = Offset(
                            start.x + (end.x - start.x) * drawFrac,
                            start.y + (end.y - start.y) * drawFrac
                        )
                        drawLine(
                            color = Color.Black.copy(alpha = 0.18f),
                            start = start + Offset(0f, 3f),
                            end = animEnd + Offset(0f, 3f),
                            strokeWidth = 14f,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = pColor,
                            start = start,
                            end = animEnd,
                            strokeWidth = if (isLast) 16f else 13f,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            // Vertical bars
            for (r in 0 until n) {
                for (c in 0..n) {
                    val idx = r * (n + 1) + c
                    val owner = state.vLines[idx]
                    val start = Offset(c * stepX, r * stepY)
                    val end = Offset(c * stepX, (r + 1) * stepY)
                    if (owner == -1) {
                        drawLine(
                            color = visual.boardFrame.copy(alpha = 0.20f),
                            start = start,
                            end = end,
                            strokeWidth = 6f,
                            cap = StrokeCap.Round
                        )
                    } else {
                        val pColor = tokens.playerColors[state.players[owner].colorIndex % tokens.playerColors.size]
                        val isNewest = state.lastLineHorizontal == false && state.lastLineIndex == idx
                        val isLast = options.showLegalAndLastMoves && isNewest
                        val drawFrac = if (isNewest) lastLineProgress.value else 1f
                        val animEnd = Offset(
                            start.x + (end.x - start.x) * drawFrac,
                            start.y + (end.y - start.y) * drawFrac
                        )
                        drawLine(
                            color = Color.Black.copy(alpha = 0.18f),
                            start = start + Offset(2f, 3f),
                            end = animEnd + Offset(2f, 3f),
                            strokeWidth = 14f,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = pColor,
                            start = start,
                            end = animEnd,
                            strokeWidth = if (isLast) 16f else 13f,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            // 3D Peg Dots (Reference Image 2)
            for (r in 0..n) {
                for (c in 0..n) {
                    val pt = Offset(c * stepX, r * stepY)
                    drawCircle(color = Color.Black.copy(alpha = 0.22f), radius = 12f, center = pt + Offset(1f, 3f))
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF4D79FF), Color(0xFF102A8A)),
                            center = pt - Offset(3f, 3f),
                            radius = 18f
                        ),
                        radius = 11.5f,
                        center = pt
                    )
                    drawCircle(color = Color.White.copy(alpha = 0.72f), radius = 3.5f, center = pt - Offset(3f, 3f))
                }
            }
        }
    }
}

@Composable
fun ReversiBoard(
    state: ReversiState,
    canInteract: Boolean,
    options: GameOptionsConfig = GameOptionsConfig(),
    onAction: (GameAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalBoardBoxTokens.current
    val visual = tokens.forGame(GameId.REVERSI).applyBoardStyle(options.boardStyleIndex)
    val reduceMotion = LocalReduceMotion.current
    val legalSet = remember(state.board, state.currentPlayerIndex, state.status) {
        if (state.status == MatchStatus.IN_PROGRESS) {
            ReversiRules.legalCells(state.board, state.currentPlayerIndex).toSet()
        } else emptySet()
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Text(
                text = "${state.players[0].name}: ${state.countDisks(0)} مهره",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = tokens.playerColors[0]
            )
            Text(
                text = "${state.players[1].name}: ${state.countDisks(1)} مهره",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = tokens.playerColors[1]
            )
        }

        Surface(
            shape = RoundedCornerShape(tokens.cardCornerRadius + 2.dp),
            color = visual.boardInnerSurface,
            shadowElevation = 5.dp,
            border = androidx.compose.foundation.BorderStroke(tokens.frameBorderWidth, visual.boardFrame),
            modifier = Modifier.fillMaxWidth().aspectRatio(1f)
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                for (r in 0..7) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        for (c in 0..7) {
                            val idx = r * 8 + c
                            val disk = state.board[idx]
                            val isLegal = canInteract && idx in legalSet
                            val isDarkSq = (r + c) % 2 == 1

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .padding(1.5.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isDarkSq) visual.cellDark else visual.cellLight)
                                    .border(
                                        width = if (options.showLegalAndLastMoves && idx == state.lastMoveCell) 2.dp else 0.5.dp,
                                        color = if (options.showLegalAndLastMoves && idx == state.lastMoveCell) tokens.glowAccent else visual.boardFrame.copy(alpha = 0.25f),
                                        shape = RoundedCornerShape(6.dp)
                                    )
                                    .testTag("reversi_cell_$idx")
                                    .clickable(enabled = isLegal) {
                                        onAction(ReversiAction(state.currentPlayerIndex, idx))
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (disk != -1) {
                                    val targetRot = if (disk == 0) 0f else 180f
                                    val rotY by animateFloatAsState(
                                        targetValue = targetRot,
                                        animationSpec = AnimationController.crispTween(reduceMotion, 320),
                                        label = "rev_flip_$idx"
                                    )
                                    val showWhite = rotY > 90f
                                    val faceColor = if (showWhite) Color(0xFFFFFEFA) else Color(0xFF232836)
                                    val ring = tokens.playerColors[disk % tokens.playerColors.size]
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize(0.78f)
                                            .graphicsLayer {
                                                rotationY = rotY
                                                cameraDistance = 10f * density
                                            }
                                            .clip(CircleShape)
                                            .background(faceColor)
                                            .border(if (options.pieceStyleIndex == 2) 3.dp else 2.2.dp, ring, CircleShape)
                                    )
                                } else if (isLegal && options.showLegalAndLastMoves) {
                                    Box(
                                        modifier = Modifier
                                            .size(13.dp)
                                            .clip(CircleShape)
                                            .background(tokens.glowAccent.copy(alpha = 0.72f))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CheckersBoard(
    state: CheckersState,
    canInteract: Boolean,
    options: GameOptionsConfig = GameOptionsConfig(),
    onUndo: (() -> Unit)? = null,
    onAction: (GameAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalBoardBoxTokens.current
    val visual = tokens.forGame(GameId.CHECKERS).applyBoardStyle(options.boardStyleIndex)
    var selectedCell by remember(state.stateVersion) { mutableStateOf(state.forcedChainCell.takeIf { it != -1 }) }
    var showReviewPanel by remember { mutableStateOf(false) }
    var reviewPlyIndex by remember(state.moveHistory.size) { mutableStateOf<Int?>(null) }

    val activeBoard = if (reviewPlyIndex != null && reviewPlyIndex in state.boardSnapshots.indices) {
        state.boardSnapshots[reviewPlyIndex!!]
    } else state.board
    val isReviewing = reviewPlyIndex != null && reviewPlyIndex != state.boardSnapshots.lastIndex

    val legalMoves = remember(state.board, state.currentPlayerIndex, state.forcedChainCell, state.status, state.forcedCaptures) {
        if (state.status == MatchStatus.IN_PROGRESS) {
            CheckersRules.allLegalMoves(state.board, state.currentPlayerIndex, state.forcedChainCell, state.forcedCaptures)
        } else emptyList()
    }

    val destinationsForSelected = remember(selectedCell, legalMoves) {
        legalMoves.filter { it.from == selectedCell }.associateBy { it.to }
    }
    val movableFroms = remember(legalMoves) { legalMoves.map { it.from }.toSet() }

    val p0Color = tokens.playerColors[state.players[0].colorIndex % tokens.playerColors.size]
    val p1Color = tokens.playerColors[state.players[1].colorIndex % tokens.playerColors.size]

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (state.forcedChainCell != -1) {
            Text(
                text = "پرش زنجیره‌ای فعال است! با همین مهره ادامه دهید.",
                style = MaterialTheme.typography.labelLarge,
                color = tokens.glowAccent,
                fontWeight = FontWeight.Bold
            )
        }

        // Captured pieces & Review/Undo bar (Reference Image 1)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                CapturedDiscChip(color = p1Color, count = state.capturedByP0, label = "خورده P1")
                CapturedDiscChip(color = p0Color, count = state.capturedByP1, label = "خورده P2")
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (state.moveHistory.isNotEmpty()) {
                    BoardBox3DTonalButton(
                        onClick = { showReviewPanel = !showReviewPanel },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("checkers_review_toggle")
                    ) {
                        Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("مرور (${state.moveHistory.size})", fontSize = 11.sp)
                    }
                }
                if (options.showUndoButton && onUndo != null && state.undoStack.isNotEmpty()) {
                    BoardBox3DTonalButton(
                        onClick = onUndo,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("checkers_undo_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("بازگشت", fontSize = 11.sp)
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(tokens.cardCornerRadius + 2.dp),
            color = visual.boardInnerSurface,
            shadowElevation = 5.dp,
            border = androidx.compose.foundation.BorderStroke(tokens.frameBorderWidth, visual.boardFrame),
            modifier = Modifier.fillMaxWidth().aspectRatio(1f)
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                for (r in 0..7) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        for (c in 0..7) {
                            val idx = r * 8 + c
                            val piece = activeBoard[idx]
                            val isDark = (r + c) % 2 == 1
                            val targetAction = if (!isReviewing) destinationsForSelected[idx] else null
                            val isSelected = !isReviewing && selectedCell == idx
                            val isMovable = canInteract && !isReviewing && idx in movableFroms
                            val isLastSq = options.showLegalAndLastMoves && (state.lastFrom == idx || state.lastTo == idx)

                            val sqBg = when {
                                isSelected -> tokens.glowAccent.copy(alpha = 0.48f)
                                targetAction != null -> tokens.colorScheme.primary.copy(alpha = 0.34f)
                                isLastSq -> tokens.colorScheme.primary.copy(alpha = 0.22f)
                                isDark -> visual.cellDark
                                else -> visual.cellLight
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .background(sqBg)
                                    .testTag("checkers_cell_$idx")
                                    .clickable(enabled = canInteract && !isReviewing && (targetAction != null || isMovable)) {
                                        if (targetAction != null) {
                                            selectedCell = null
                                            onAction(targetAction)
                                        } else if (isMovable) {
                                            selectedCell = idx
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                // Optional 1..32 Square Numbers (Reference Image 3 option)
                                val sqNum = if (options.showSquareNumbers) CheckersRules.squareNumber(idx) else null
                                if (sqNum != null) {
                                    LtrText(
                                        text = "$sqNum",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = NunitoFontFamily,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = visual.cellLight.copy(alpha = 0.85f),
                                        modifier = Modifier.align(Alignment.TopStart).padding(2.dp)
                                    )
                                }

                                if (piece != 0) {
                                    val color = if (piece > 0) p0Color else p1Color
                                    val isKing = abs(piece) == 2
                                    Canvas(modifier = Modifier.fillMaxSize(0.80f)) {
                                        val rPx = size.minDimension * 0.46f
                                        val center = Offset(size.width / 2f, size.height / 2f)
                                        drawCircle(color = Color.Black.copy(alpha = 0.22f), radius = rPx, center = Offset(center.x, center.y + rPx * 0.14f))
                                        drawCircle(
                                            brush = Brush.radialGradient(
                                                colors = listOf(lerp(color, Color.White, 0.35f), color),
                                                center = Offset(center.x - rPx * 0.22f, center.y - rPx * 0.22f),
                                                radius = rPx * 1.4f
                                            ),
                                            radius = rPx,
                                            center = center
                                        )
                                        val rimColor = when {
                                            isMovable -> Color(0xFFFFD84D)
                                            options.pieceStyleIndex == 2 -> Color(0xFFFFD166)
                                            else -> Color.White
                                        }
                                        drawCircle(
                                            color = rimColor,
                                            radius = rPx,
                                            center = center,
                                            style = Stroke(width = if (isMovable) 4f else 2.2f)
                                        )
                                        if (options.pieceStyleIndex == 1) {
                                            drawCircle(color = Color.White.copy(alpha = 0.48f), radius = rPx * 0.34f, center = center)
                                        } else {
                                            drawCircle(
                                                color = Color.White.copy(alpha = 0.32f),
                                                radius = rPx * 0.68f,
                                                center = center,
                                                style = Stroke(width = 1.6f)
                                            )
                                        }
                                        if (isKing) {
                                            val crown = Path().apply {
                                                moveTo(center.x - rPx * 0.42f, center.y + rPx * 0.24f)
                                                lineTo(center.x - rPx * 0.46f, center.y - rPx * 0.22f)
                                                lineTo(center.x - rPx * 0.16f, center.y + rPx * 0.02f)
                                                lineTo(center.x, center.y - rPx * 0.34f)
                                                lineTo(center.x + rPx * 0.16f, center.y + rPx * 0.02f)
                                                lineTo(center.x + rPx * 0.46f, center.y - rPx * 0.22f)
                                                lineTo(center.x + rPx * 0.42f, center.y + rPx * 0.24f)
                                                close()
                                            }
                                            drawPath(crown, color = Color(0xFFFFDF59))
                                            drawPath(crown, color = Color(0xFF704B00), style = Stroke(width = 1.5f, join = StrokeJoin.Round))
                                        }
                                    }
                                } else if (targetAction != null && options.showLegalAndLastMoves) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(tokens.colorScheme.primary)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Move Review Panel (Reference Image 8: numbered list + < << >> > navigation)
        if (showReviewPanel && state.moveHistory.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = tokens.cardGradientStart,
                border = androidx.compose.foundation.BorderStroke(1.dp, visual.boardFrame.copy(alpha = 0.30f)),
                modifier = Modifier.fillMaxWidth().testTag("checkers_review_panel")
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val curPly = reviewPlyIndex ?: state.boardSnapshots.lastIndex
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "مرور حرکت $curPly از ${state.moveHistory.size}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            BoardBox3DIconButton(
                                onClick = { reviewPlyIndex = 0 },
                                contentDescription = "ابتدا",
                                size = 48.dp
                            ) {
                                Icon(Icons.Default.FirstPage, contentDescription = "ابتدا")
                            }
                            BoardBox3DIconButton(
                                onClick = { reviewPlyIndex = (curPly - 1).coerceAtLeast(0) },
                                contentDescription = "قبلی",
                                size = 48.dp
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "قبلی")
                            }
                            BoardBox3DIconButton(
                                onClick = {
                                    val next = (curPly + 1).coerceAtMost(state.boardSnapshots.lastIndex)
                                    reviewPlyIndex = if (next == state.boardSnapshots.lastIndex) null else next
                                },
                                contentDescription = "بعدی",
                                size = 48.dp
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "بعدی")
                            }
                            BoardBox3DIconButton(
                                onClick = { reviewPlyIndex = null },
                                contentDescription = "آخر",
                                size = 48.dp
                            ) {
                                Icon(Icons.Default.LastPage, contentDescription = "آخر")
                            }
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        itemsIndexed(state.moveHistory) { idx, rec ->
                            val ply = idx + 1
                            FilterChip(
                                selected = curPly == ply,
                                onClick = { reviewPlyIndex = if (ply == state.boardSnapshots.lastIndex) null else ply },
                                label = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(if (rec.playerIndex == 0) p0Color else p1Color)
                                        )
                                        LtrText(
                                            text = "${ply}: ${rec.notation}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = NunitoFontFamily, fontSize = 11.sp)
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CapturedDiscChip(color: Color, count: Int, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.5.dp, Color.White, CircleShape)
        )
        Text(
            text = "×$count",
            fontFamily = NunitoFontFamily,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelMedium
        )
    }
}
