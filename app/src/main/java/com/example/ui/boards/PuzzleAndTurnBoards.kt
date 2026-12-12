package com.example.ui.boards

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameOptionsConfig
import com.example.engine.core.GameAction
import com.example.engine.core.GameId
import com.example.engine.core.MatchStatus
import com.example.engine.games.*
import com.example.ui.components.BoardBox3DButton
import com.example.ui.components.BoardBox3DIconButton
import com.example.ui.components.BoardBox3DTonalButton
import com.example.ui.components.LtrText
import com.example.ui.motion.AnimatedPopIn
import com.example.ui.motion.AnimationController
import com.example.ui.theme.LocalBoardBoxTokens
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.NunitoFontFamily
import kotlinx.coroutines.delay
import kotlin.math.abs

private val LIGHT_CONNECT_PALETTE = listOf(
    Color(0xFFE53935), // Red
    Color(0xFF1E88E5), // Blue
    Color(0xFF43A047), // Green
    Color(0xFFF9A825), // Yellow / Gold
    Color(0xFF8E24AA), // Purple
    Color(0xFFFB8C00), // Orange
    Color(0xFF00ACC1), // Cyan
    Color(0xFFD81B60), // Pink
    Color(0xFF5E35B1), // Deep Indigo
    Color(0xFF6D4C41)  // Brown
)

@Composable
fun LightConnectBoard(
    state: LightConnectState,
    canInteract: Boolean,
    options: GameOptionsConfig = GameOptionsConfig(),
    onAction: (GameAction) -> Unit,
    onSelectLevel: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tokens = LocalBoardBoxTokens.current
    val visual = tokens.forGame(GameId.LIGHT_CONNECT).applyBoardStyle(options.boardStyleIndex)
    val n = state.gridSize

    // Active finger-drag state so tracing flows smoothly at 60fps before committing SetPath
    var activeDragColor by remember(state.levelNumber) { mutableStateOf<Int?>(null) }
    var activeDragPath by remember(state.levelNumber) { mutableStateOf<List<Int>>(emptyList()) }

    val displayedPaths: List<List<Int>> = remember(state.paths, activeDragColor, activeDragPath) {
        val dc = activeDragColor
        if (dc != null && dc in state.paths.indices) {
            state.paths.toMutableList().apply { this[dc] = activeDragPath }
        } else {
            state.paths
        }
    }

    fun colorOfEndpoint(cell: Int): Int? =
        state.pairs.indexOfFirst { it.startCell == cell || it.endCell == cell }.takeIf { it >= 0 }

    fun colorOfPathCell(paths: List<List<Int>>, cell: Int): Int? =
        paths.indexOfFirst { cell in it }.takeIf { it >= 0 }

    fun isAdjacent(a: Int, b: Int): Boolean {
        val dr = abs((a / n) - (b / n))
        val dc = abs((a % n) - (b % n))
        return dr + dc == 1
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Reference Image 4 Header: Glowing Bulb + Moves | Best | Pipe %
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = tokens.cardGradientStart,
            border = androidx.compose.foundation.BorderStroke(1.5.dp, visual.boardFrame.copy(alpha = 0.35f)),
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlowingLampBadge(
                        lit = state.levelCompleted,
                        progressFraction = state.connectedCount.toFloat() / state.pairs.size.coerceAtLeast(1),
                        modifier = Modifier.size(34.dp)
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "مرحله ${state.levelNumber}/${state.totalLevels}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MetricPill("حرکت", "${state.moveCount}", "light_moves_text")
                    MetricPill("رکورد", "${state.bestMoves ?: "-"}", "light_best_text")
                    MetricPill("تکمیل", "${state.completionPercent}%", "light_percent_text")
                }
            }
        }

        // Interactive Flow Grid (Supports Drag & Tap!)
        Surface(
            shape = RoundedCornerShape(tokens.cardCornerRadius),
            color = visual.boardInnerSurface,
            shadowElevation = 5.dp,
            border = androidx.compose.foundation.BorderStroke(tokens.frameBorderWidth, visual.boardFrame),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .testTag("light_connect_canvas")
        ) {
            Box(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(state.levelNumber, state.stateVersion, canInteract) {
                            if (!canInteract || state.status != MatchStatus.IN_PROGRESS) return@pointerInput

                            fun cellFromOffset(pos: Offset): Int? {
                                val cellSize = size.width / n.toFloat()
                                val c = (pos.x / cellSize).toInt()
                                val r = (pos.y / cellSize).toInt()
                                return if (r in 0 until n && c in 0 until n) r * n + c else null
                            }

                            detectDragGestures(
                                onDragStart = { offset ->
                                    val cell = cellFromOffset(offset) ?: return@detectDragGestures
                                    val endColor = colorOfEndpoint(cell)
                                    if (endColor != null) {
                                        activeDragColor = endColor
                                        activeDragPath = listOf(cell)
                                    } else {
                                        val existingColor = colorOfPathCell(state.paths, cell)
                                        if (existingColor != null) {
                                            val cur = state.paths[existingColor]
                                            val cutIdx = cur.indexOf(cell)
                                            if (cutIdx >= 0) {
                                                activeDragColor = existingColor
                                                activeDragPath = cur.take(cutIdx + 1)
                                            }
                                        }
                                    }
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val cIdx = activeDragColor ?: return@detectDragGestures
                                    val cell = cellFromOffset(change.position) ?: return@detectDragGestures
                                    val cur = activeDragPath
                                    if (cur.isEmpty()) return@detectDragGestures
                                    val last = cur.last()
                                    if (cell == last) return@detectDragGestures

                                    val existingInOwn = cur.indexOf(cell)
                                    if (existingInOwn >= 0) {
                                        // Backtrack smoothly
                                        activeDragPath = cur.take(existingInOwn + 1)
                                        return@detectDragGestures
                                    }

                                    // Don't extend past target endpoint once pair is connected
                                    val pair = state.pairs[cIdx]
                                    if (cur.size >= 2 && (last == pair.startCell || last == pair.endCell) && last != cur.first()) {
                                        return@detectDragGestures
                                    }

                                    if (!isAdjacent(last, cell)) return@detectDragGestures

                                    // Block stepping onto another color's endpoint
                                    val epOwner = colorOfEndpoint(cell)
                                    if (epOwner != null && epOwner != cIdx) return@detectDragGestures

                                    // Block crossing an existing path of another color
                                    val occupiedByOther = state.paths.indices.any { other ->
                                        other != cIdx && cell in state.paths[other]
                                    }
                                    if (occupiedByOther) return@detectDragGestures

                                    activeDragPath = cur + cell
                                },
                                onDragEnd = {
                                    val cIdx = activeDragColor
                                    val path = activeDragPath
                                    activeDragColor = null
                                    activeDragPath = emptyList()
                                    if (cIdx != null) {
                                        if (path.size >= 2) {
                                            onAction(LightConnectAction.SetPath(0, cIdx, path))
                                        } else if (state.paths.getOrNull(cIdx)?.isNotEmpty() == true) {
                                            onAction(LightConnectAction.ClearPath(0, cIdx))
                                        }
                                    }
                                },
                                onDragCancel = {
                                    activeDragColor = null
                                    activeDragPath = emptyList()
                                }
                            )
                        }
                        .pointerInput(state.levelNumber, state.stateVersion, canInteract) {
                            if (!canInteract || state.status != MatchStatus.IN_PROGRESS) return@pointerInput
                            detectTapGestures { offset ->
                                val cellSize = size.width / n.toFloat()
                                val c = (offset.x / cellSize).toInt()
                                val r = (offset.y / cellSize).toInt()
                                if (r !in 0 until n || c !in 0 until n) return@detectTapGestures
                                val cell = r * n + c
                                val epColor = colorOfEndpoint(cell)
                                if (epColor != null && state.paths.getOrNull(epColor)?.isNotEmpty() == true) {
                                    onAction(LightConnectAction.ClearPath(0, epColor))
                                    return@detectTapGestures
                                }
                                // Tap cell adjacent to an open path tip extends it by 1 step (accessibility/tap support)
                                val candidates = state.paths.indices.filter { idx ->
                                    val p = state.paths[idx]
                                    if (p.isEmpty()) false
                                    else {
                                        val pair = state.pairs[idx]
                                        val alreadyDone = p.size >= 2 && (p.last() == pair.startCell || p.last() == pair.endCell)
                                        !alreadyDone && isAdjacent(p.last(), cell)
                                    }
                                }
                                if (candidates.size == 1) {
                                    val cIdx = candidates.first()
                                    onAction(LightConnectAction.SetPath(0, cIdx, state.paths[cIdx] + cell))
                                } else {
                                    val pathOwner = colorOfPathCell(state.paths, cell)
                                    if (pathOwner != null) {
                                        onAction(LightConnectAction.ClearPath(0, pathOwner))
                                    }
                                }
                            }
                        }
                ) {
                    val cellW = size.width / n.toFloat()

                    // Grid Cells & Crisp Lattice Lines
                    for (r in 0 until n) {
                        for (c in 0 until n) {
                            val bg = if ((r + c) % 2 == 0) visual.cellLight else visual.cellDark.copy(alpha = 0.22f)
                            drawRect(
                                color = bg,
                                topLeft = Offset(c * cellW, r * cellW),
                                size = Size(cellW, cellW)
                            )
                            drawRect(
                                color = visual.boardFrame.copy(alpha = 0.30f),
                                topLeft = Offset(c * cellW, r * cellW),
                                size = Size(cellW, cellW),
                                style = Stroke(width = 1.6f)
                            )
                        }
                    }

                    // Soft cell glow beneath connected paths
                    displayedPaths.forEachIndexed { colorIdx, path ->
                        if (path.size >= 2) {
                            val color = LIGHT_CONNECT_PALETTE[colorIdx % LIGHT_CONNECT_PALETTE.size]
                            path.forEach { cell ->
                                val r = cell / n
                                val c = cell % n
                                drawRect(
                                    color = color.copy(alpha = 0.14f),
                                    topLeft = Offset(c * cellW + 2f, r * cellW + 2f),
                                    size = Size(cellW - 4f, cellW - 4f)
                                )
                            }
                        }
                    }

                    // Smooth Orthogonal Glowing Cables (Reference Image 4)
                    displayedPaths.forEachIndexed { colorIdx, path ->
                        if (path.size >= 2) {
                            val color = LIGHT_CONNECT_PALETTE[colorIdx % LIGHT_CONNECT_PALETTE.size]
                            val p = Path()
                            path.forEachIndexed { i, cell ->
                                val cx = ((cell % n) + 0.5f) * cellW
                                val cy = ((cell / n) + 0.5f) * cellW
                                if (i == 0) p.moveTo(cx, cy) else p.lineTo(cx, cy)
                            }
                            // Outer glow + bold cable + bright core
                            drawPath(
                                path = p,
                                color = color.copy(alpha = 0.28f),
                                style = Stroke(width = cellW * 0.44f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                            drawPath(
                                path = p,
                                color = color,
                                style = Stroke(width = cellW * 0.27f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                            drawPath(
                                path = p,
                                color = Color.White.copy(alpha = 0.45f),
                                style = Stroke(width = cellW * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                    }

                    // Endpoint Glowing Bulbs
                    state.pairs.forEachIndexed { idx, pair ->
                        val color = LIGHT_CONNECT_PALETTE[idx % LIGHT_CONNECT_PALETTE.size]
                        val curPath = displayedPaths.getOrNull(idx) ?: emptyList()
                        val connected = curPath.size >= 2 &&
                            ((curPath.first() == pair.startCell && curPath.last() == pair.endCell) ||
                                (curPath.first() == pair.endCell && curPath.last() == pair.startCell))
                        val radius = cellW * 0.34f
                        listOf(pair.startCell, pair.endCell).forEach { cell ->
                            val center = Offset(((cell % n) + 0.5f) * cellW, ((cell / n) + 0.5f) * cellW)
                            if (connected) {
                                drawCircle(color = color.copy(alpha = 0.32f), radius = radius * 1.45f, center = center)
                            }
                            drawCircle(color = color, radius = radius, center = center)
                            drawCircle(color = Color.White, radius = radius, center = center, style = Stroke(width = 2.4f))
                            drawCircle(
                                color = Color.White.copy(alpha = if (connected) 0.72f else 0.42f),
                                radius = radius * 0.36f,
                                center = Offset(center.x - radius * 0.22f, center.y - radius * 0.22f)
                            )
                        }
                    }
                }
            }
        }

        // Bottom 3D Circular Control Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (options.showUndoButton) {
                BoardBox3DIconButton(
                    onClick = { onAction(LightConnectAction.Undo(0)) },
                    enabled = canInteract && state.historyStack.isNotEmpty() && !state.levelCompleted,
                    contentDescription = "بازگشت حرکت",
                    modifier = Modifier.testTag("light_undo_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "بازگشت حرکت")
                }
            }

            BoardBox3DIconButton(
                onClick = { onSelectLevel((state.levelNumber - 1).coerceAtLeast(1)) },
                enabled = state.levelNumber > 1,
                contentDescription = "مرحله قبل",
                modifier = Modifier.testTag("light_prev_level_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "مرحله قبل")
            }

            BoardBox3DIconButton(
                onClick = { onAction(LightConnectAction.RestartLevel(0)) },
                enabled = canInteract,
                contentDescription = "شروع مجدد مرحله",
                modifier = Modifier.testTag("light_restart_btn")
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "شروع مجدد مرحله")
            }

            BoardBox3DTonalButton(
                onClick = { onAction(LightConnectAction.UseHint(0)) },
                enabled = canInteract && !state.levelCompleted && state.hintsUsed < state.maxHints,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier.testTag("light_hint_btn")
            ) {
                Icon(Icons.Default.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("راهنما (${state.maxHints - state.hintsUsed})", style = MaterialTheme.typography.labelLarge)
            }

            val canNext = state.levelNumber < state.totalLevels
            if (state.levelCompleted && canNext) {
                BoardBox3DButton(
                    onClick = { onSelectLevel(state.levelNumber + 1) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("light_next_level_btn")
                ) {
                    Text("مرحله بعد", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            } else {
                BoardBox3DIconButton(
                    onClick = { if (canNext) onSelectLevel(state.levelNumber + 1) },
                    enabled = canNext,
                    contentDescription = "مرحله بعد",
                    modifier = Modifier.testTag("light_next_level_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "مرحله بعد")
                }
            }
        }
    }
}

@Composable
private fun MetricPill(label: String, value: String, tag: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LtrText(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = NunitoFontFamily),
            fontWeight = FontWeight.Bold,
            modifier = Modifier.testTag(tag)
        )
    }
}

@Composable
private fun GlowingLampBadge(lit: Boolean, progressFraction: Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val bulbColor = if (lit) Color(0xFFFFD54F) else lerp(Color(0xFFE0E5EC), Color(0xFFFFD54F), progressFraction.coerceIn(0f, 1f))
        if (lit) {
            drawCircle(color = Color(0xFFFFC107).copy(alpha = 0.35f), radius = w * 0.48f, center = Offset(w * 0.5f, h * 0.42f))
        }
        drawCircle(color = bulbColor, radius = w * 0.28f, center = Offset(w * 0.5f, h * 0.40f))
        drawCircle(color = Color(0xFF455A64), radius = w * 0.28f, center = Offset(w * 0.5f, h * 0.40f), style = Stroke(width = 2.2f))
        drawRoundRect(
            color = Color(0xFF78909C),
            topLeft = Offset(w * 0.38f, h * 0.68f),
            size = Size(w * 0.24f, h * 0.16f),
            cornerRadius = CornerRadius(4f, 4f)
        )
    }
}

@Composable
fun RockPaperScissorsBoard(
    state: RockPaperScissorsState,
    canInteract: Boolean,
    localPlayerIndex: Int,
    isNetworkMatch: Boolean,
    options: GameOptionsConfig = GameOptionsConfig(),
    onAction: (GameAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalBoardBoxTokens.current
    val activeIdx = if (isNetworkMatch) localPlayerIndex else state.currentPlayerIndex
    val alreadyPicked = state.pendingChoices.getOrNull(activeIdx) != null

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = tokens.cardGradientStart,
            border = androidx.compose.foundation.BorderStroke(1.5.dp, tokens.boardBorder.copy(alpha = 0.35f)),
            shadowElevation = 2.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${state.players[0].name}: ${state.scores[0]}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = tokens.playerColors[0])
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(
                        "دور ${state.currentRound} از ${state.totalRounds}",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text("${state.players[1].name}: ${state.scores[1]}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = tokens.playerColors[1])
            }
        }

        if (state.history.isNotEmpty()) {
            val last = state.history.last()
            val verdict = when (last.winnerIndex) {
                null -> "دور ${last.roundNumber} مساوی شد!"
                else -> "برنده دور ${last.roundNumber}: ${state.players[last.winnerIndex].name}"
            }
            AnimatedPopIn(triggerKey = last.roundNumber) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                RpsVectorIllustration(last.p0Choice, tokens.playerColors[0], options.pieceStyleIndex, modifier = Modifier.size(46.dp))
                                Text("${state.players[0].name}: ${last.p0Choice.titleFa}", style = MaterialTheme.typography.labelMedium)
                            }
                            Text("در برابر", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                RpsVectorIllustration(last.p1Choice, tokens.playerColors[1], options.pieceStyleIndex, modifier = Modifier.size(46.dp))
                                Text("${state.players[1].name}: ${last.p1Choice.titleFa}", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        Text(verdict, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Text(
            text = if (alreadyPicked) "انتخاب شما مخفیانه ثبت شد؛ منتظر حریف..."
            else "نوبت انتخاب مخفی ${state.players[activeIdx].name}:",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RpsChoice.entries.forEachIndexed { i, choice ->
                val tint = tokens.playerColors[i % tokens.playerColors.size]
                ElevatedCard(
                    onClick = {
                        if (canInteract && !alreadyPicked && state.status == MatchStatus.IN_PROGRESS) {
                            onAction(RockPaperScissorsAction(activeIdx, choice))
                        }
                    },
                    enabled = canInteract && !alreadyPicked && state.status == MatchStatus.IN_PROGRESS,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(148.dp)
                        .testTag("rps_${choice.name.lowercase()}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(tint.copy(alpha = 0.14f), tokens.cardGradientStart)
                                )
                            )
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        RpsVectorIllustration(choice = choice, accent = tint, styleIndex = options.pieceStyleIndex, modifier = Modifier.size(62.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(choice.titleFa, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun RpsVectorIllustration(
    choice: RpsChoice,
    accent: Color,
    styleIndex: Int = 0,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val darkEdge = lerp(accent, Color.Black, 0.35f)
        val trim = if (styleIndex == 2) Color(0xFFD99B26) else darkEdge
        when (choice) {
            RpsChoice.ROCK -> {
                val rock = Path().apply {
                    moveTo(w * 0.22f, h * 0.72f)
                    lineTo(w * 0.16f, h * 0.48f)
                    lineTo(w * 0.34f, h * 0.22f)
                    lineTo(w * 0.66f, h * 0.20f)
                    lineTo(w * 0.84f, h * 0.45f)
                    lineTo(w * 0.76f, h * 0.76f)
                    close()
                }
                drawPath(rock, brush = Brush.linearGradient(listOf(lerp(accent, Color.White, 0.35f), accent)))
                drawPath(rock, color = trim, style = Stroke(width = 3.5f, join = StrokeJoin.Round))
                drawLine(Color.White.copy(alpha = 0.55f), Offset(w * 0.35f, h * 0.32f), Offset(w * 0.58f, h * 0.30f), strokeWidth = 3f, cap = StrokeCap.Round)
            }
            RpsChoice.PAPER -> {
                drawRoundRect(
                    color = Color(0xFFFFFDF8),
                    topLeft = Offset(w * 0.22f, h * 0.14f),
                    size = Size(w * 0.56f, h * 0.72f),
                    cornerRadius = CornerRadius(10f, 10f)
                )
                drawRoundRect(
                    color = trim,
                    topLeft = Offset(w * 0.22f, h * 0.14f),
                    size = Size(w * 0.56f, h * 0.72f),
                    cornerRadius = CornerRadius(10f, 10f),
                    style = Stroke(width = 3.2f)
                )
                drawLine(accent, Offset(w * 0.32f, h * 0.34f), Offset(w * 0.68f, h * 0.34f), strokeWidth = 4f, cap = StrokeCap.Round)
                drawLine(accent.copy(alpha = 0.7f), Offset(w * 0.32f, h * 0.50f), Offset(w * 0.68f, h * 0.50f), strokeWidth = 4f, cap = StrokeCap.Round)
                drawLine(accent.copy(alpha = 0.5f), Offset(w * 0.32f, h * 0.66f), Offset(w * 0.56f, h * 0.66f), strokeWidth = 4f, cap = StrokeCap.Round)
            }
            RpsChoice.SCISSORS -> {
                drawLine(Color(0xFF4F5D75), Offset(w * 0.32f, h * 0.58f), Offset(w * 0.78f, h * 0.20f), strokeWidth = 6.5f, cap = StrokeCap.Round)
                drawLine(Color(0xFF4F5D75), Offset(w * 0.32f, h * 0.42f), Offset(w * 0.78f, h * 0.80f), strokeWidth = 6.5f, cap = StrokeCap.Round)
                drawCircle(color = accent, radius = w * 0.13f, center = Offset(w * 0.25f, h * 0.34f), style = Stroke(width = 5f))
                drawCircle(color = accent, radius = w * 0.13f, center = Offset(w * 0.25f, h * 0.66f), style = Stroke(width = 5f))
                drawCircle(color = trim, radius = w * 0.045f, center = Offset(w * 0.48f, h * 0.50f))
            }
        }
    }
}

@Composable
fun MemoryMatchBoard(
    state: MemoryMatchState,
    canInteract: Boolean,
    options: GameOptionsConfig = GameOptionsConfig(),
    onAction: (GameAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalBoardBoxTokens.current
    val visual = tokens.forGame(GameId.MEMORY_MATCH).applyBoardStyle(options.boardStyleIndex)
    val reduceMotion = LocalReduceMotion.current

    val icons: List<ImageVector> = listOf(
        Icons.Default.Star, Icons.Default.Favorite, Icons.Default.Bolt, Icons.Default.Shield,
        Icons.Default.Diamond, Icons.Default.RocketLaunch, Icons.Default.AutoAwesome, Icons.Default.MusicNote,
        Icons.Default.Pets, Icons.Default.LocalFireDepartment, Icons.Default.WbSunny, Icons.Default.Anchor
    )

    var peekSeconds by remember(state.turnId) { mutableIntStateOf(4) }
    LaunchedEffect(state.peekPhase) {
        if (state.peekPhase) {
            for (s in 4 downTo 1) {
                peekSeconds = s
                delay(1000L)
            }
            onAction(MemoryMatchAction.FinishPeek(state.currentPlayerIndex))
        }
    }

    val cols = 4
    val rows = (state.symbols.size + cols - 1) / cols

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (state.peekPhase) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("جای کارت‌ها را حفظ کنید! ($peekSeconds ثانیه)", style = MaterialTheme.typography.titleSmall)
                    BoardBox3DTonalButton(
                        onClick = { onAction(MemoryMatchAction.FinishPeek(state.currentPlayerIndex)) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text("شروع فوری")
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (r in 0 until rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (c in 0 until cols) {
                        val idx = r * cols + c
                        if (idx >= state.symbols.size) {
                            Spacer(Modifier.weight(1f))
                        } else {
                            val isRevealed = state.peekPhase || state.matched[idx] || idx in state.flippedIndices
                            val sym = state.symbols[idx]
                            val flipAngle by animateFloatAsState(
                                targetValue = if (isRevealed) 180f else 0f,
                                animationSpec = AnimationController.crispTween(reduceMotion, 320),
                                label = "mem_flip_$idx"
                            )
                            val showFront = flipAngle > 90f

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(0.90f)
                                    .graphicsLayer {
                                        rotationY = flipAngle
                                        cameraDistance = 10f * density
                                    }
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        when {
                                            state.matched[idx] -> tokens.colorScheme.primaryContainer
                                            showFront -> Color(0xFFFFFFFF)
                                            else -> visual.cardBackPrimary
                                        }
                                    )
                                    .border(
                                        width = if (state.matched[idx]) 2.5.dp else 1.5.dp,
                                        color = if (state.matched[idx]) tokens.colorScheme.primary else visual.boardFrame.copy(alpha = 0.55f),
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .testTag("memory_card_$idx")
                                    .clickable(
                                        enabled = canInteract && !state.peekPhase && !isRevealed &&
                                            state.flippedIndices.size < 2 && state.status == MatchStatus.IN_PROGRESS
                                    ) {
                                        onAction(MemoryMatchAction.FlipCard(state.currentPlayerIndex, idx))
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (showFront && sym >= 0) {
                                    val tint = tokens.playerColors[sym % tokens.playerColors.size]
                                    Box(
                                        modifier = Modifier
                                            .graphicsLayer { rotationY = 180f }
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(tint.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = icons[sym % icons.size],
                                            contentDescription = "نماد $sym",
                                            tint = tint,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = if (options.pieceStyleIndex == 1) Icons.Default.Diamond else Icons.Default.AutoAwesome,
                                        contentDescription = "پشت کارت",
                                        tint = visual.cardBackAccent.copy(alpha = 0.72f),
                                        modifier = Modifier.size(24.dp)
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
