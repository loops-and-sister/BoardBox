package com.example.ui.boards

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.GameOptionsConfig
import com.example.engine.core.GameAction
import com.example.engine.core.GameId
import com.example.engine.core.MatchStatus
import com.example.engine.games.*
import com.example.ui.components.BoardBox3DButton
import com.example.ui.components.BoardBox3DTonalButton
import com.example.ui.components.Dice3D
import com.example.ui.theme.LocalBoardBoxTokens
import com.example.ui.theme.LocalReduceMotion
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

object LudoMotionPath {
    val LOOP_COORDS: List<Pair<Int, Int>> = listOf(
        6 to 1, 6 to 2, 6 to 3, 6 to 4, 6 to 5,
        5 to 6, 4 to 6, 3 to 6, 2 to 6, 1 to 6, 0 to 6,
        0 to 7, 0 to 8,
        1 to 8, 2 to 8, 3 to 8, 4 to 8, 5 to 8,
        6 to 9, 6 to 10, 6 to 11, 6 to 12, 6 to 13, 6 to 14,
        7 to 14, 8 to 14,
        8 to 13, 8 to 12, 8 to 11, 8 to 10, 8 to 9,
        9 to 8, 10 to 8, 11 to 8, 12 to 8, 13 to 8, 14 to 8,
        14 to 7, 14 to 6,
        13 to 6, 12 to 6, 11 to 6, 10 to 6, 9 to 6,
        8 to 5, 8 to 4, 8 to 3, 8 to 2, 8 to 1, 8 to 0,
        7 to 0, 6 to 0
    )

    val YARD_SPOTS: List<List<Pair<Int, Int>>> = listOf(
        listOf(1 to 1, 1 to 4, 4 to 1, 4 to 4),
        listOf(1 to 10, 1 to 13, 4 to 10, 4 to 13),
        listOf(10 to 10, 10 to 13, 13 to 10, 13 to 13),
        listOf(10 to 1, 10 to 4, 13 to 1, 13 to 4)
    )

    val CENTER_SPOTS: List<Pair<Int, Int>> = listOf(
        7 to 6, 6 to 7, 7 to 8, 8 to 7
    )

    fun slotIdx(playerCount: Int, playerIndex: Int): Int =
        if (playerCount == 2 && playerIndex == 1) 2 else playerIndex.coerceIn(0, 3)

    fun homeColumnCoord(slotColorIdx: Int, stepInHome: Int): Pair<Int, Int> {
        val offset = stepInHome - 50
        return when (slotColorIdx) {
            0 -> 7 to offset
            1 -> offset to 7
            2 -> 7 to (14 - offset)
            else -> (14 - offset) to 7
        }
    }

    fun cellCoordForProgress(
        playerCount: Int,
        playerIndex: Int,
        tokenIndex: Int,
        progress: Int
    ): Pair<Float, Float> {
        val slot = slotIdx(playerCount, playerIndex)
        val (r, c) = when {
            progress < 0 -> YARD_SPOTS[slot][tokenIndex.coerceIn(0, 3)]
            progress in 0..50 -> {
                val gIdx = LudoRules.toGlobalTrackIndex(playerCount, playerIndex, progress)
                if (gIdx != null) LOOP_COORDS[gIdx] else YARD_SPOTS[slot][0]
            }
            progress in 51..55 -> homeColumnCoord(slot, progress)
            else -> CENTER_SPOTS[slot]
        }
        return r.toFloat() to c.toFloat()
    }

    /**
     * Generates sequential square-by-square waypoints for display-only animation:
     * - Leaving yard (-1 -> 0..): yard -> start square (and any steps)
     * - Normal track/home steps: each intermediate square one by one
     * - Captured token (from >= 0 -> -1): smoothly retraces back to its home yard spot
     */
    fun computeStepWaypoints(
        playerCount: Int,
        playerIndex: Int,
        tokenIndex: Int,
        fromProgress: Int,
        toProgress: Int
    ): List<Pair<Float, Float>> {
        if (fromProgress == toProgress) {
            return listOf(cellCoordForProgress(playerCount, playerIndex, tokenIndex, toProgress))
        }
        return when {
            fromProgress == -1 && toProgress >= 0 -> {
                (0..toProgress).map { cellCoordForProgress(playerCount, playerIndex, tokenIndex, it) }
            }
            fromProgress >= 0 && toProgress > fromProgress -> {
                ((fromProgress + 1)..toProgress).map { cellCoordForProgress(playerCount, playerIndex, tokenIndex, it) }
            }
            toProgress == -1 && fromProgress >= 0 -> {
                val returnSteps = ((fromProgress - 1) downTo 0).map {
                    cellCoordForProgress(playerCount, playerIndex, tokenIndex, it)
                }
                returnSteps + cellCoordForProgress(playerCount, playerIndex, tokenIndex, -1)
            }
            else -> listOf(cellCoordForProgress(playerCount, playerIndex, tokenIndex, toProgress))
        }
    }
}

@Composable
fun LudoBoard(
    state: LudoState,
    canInteract: Boolean,
    options: GameOptionsConfig = GameOptionsConfig(),
    diceTestTag: String = "ludo_dice_3d",
    onAction: (GameAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalBoardBoxTokens.current
    val visual = tokens.forGame(GameId.LUDO).applyBoardStyle(options.boardStyleIndex)
    val reduceMotion = LocalReduceMotion.current

    val dice = state.diceValue
    val movableTokens = remember(state.tokens, state.diceValue, state.awaitingRoll, state.currentPlayerIndex, state.status) {
        if (!state.awaitingRoll && dice != null && state.status == MatchStatus.IN_PROGRESS) {
            state.tokens[state.currentPlayerIndex].indices
                .filter { LudoRules.canMoveToken(state.tokens[state.currentPlayerIndex][it], dice) }
                .toSet()
        } else emptySet()
    }

    val pulseAlpha = if (!reduceMotion && movableTokens.isNotEmpty() && canInteract) {
        val inf = rememberInfiniteTransition(label = "ludo_pulse")
        val a by inf.animateFloat(
            initialValue = 0.45f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
            label = "ludo_ring"
        )
        a
    } else 0.9f

    val activeColor = tokens.playerColors[
        state.players[state.currentPlayerIndex].colorIndex % tokens.playerColors.size
    ]

    // Group resting tokens by board square so stacked pieces fan out cleanly
    val playerCount = state.players.size
    val groupedByTargetCoord = remember(state.tokens, playerCount) {
        val map = mutableMapOf<Pair<Int, Int>, MutableList<Pair<Int, Int>>>()
        state.tokens.forEachIndexed { pIdx, list ->
            list.forEachIndexed { tIdx, prog ->
                val (fr, fc) = LudoMotionPath.cellCoordForProgress(playerCount, pIdx, tIdx, prog)
                val key = fr.toInt() to fc.toInt()
                map.getOrPut(key) { mutableListOf() }.add(pIdx to tIdx)
            }
        }
        map
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = state.lastEventFa,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        Surface(
            shape = RoundedCornerShape(tokens.cardCornerRadius + 2.dp),
            color = visual.boardInnerSurface,
            shadowElevation = 6.dp,
            border = androidx.compose.foundation.BorderStroke(tokens.frameBorderWidth, visual.boardFrame),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .testTag("ludo_board_canvas")
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                val boardMin = minOf(maxWidth, maxHeight)
                val cellDp = boardMin / 15f
                val density = LocalDensity.current

                // 1. Static vector track, yards, pedestals, star tiles, and central plaza
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cell = size.minDimension / 15f
                    val pCols = tokens.playerColors

                    for (r in 0..14) {
                        for (c in 0..14) {
                            val inYard = (r in 0..5 && c in 0..5) ||
                                (r in 0..5 && c in 9..14) ||
                                (r in 9..14 && c in 9..14) ||
                                (r in 9..14 && c in 0..5)
                            val inCenter = r in 6..8 && c in 6..8
                            if (inYard || inCenter) continue

                            val cellBg = when {
                                r == 7 && c in 1..5 -> lerp(pCols[0], Color.White, 0.45f)
                                c == 7 && r in 1..5 -> lerp(pCols[1], Color.White, 0.45f)
                                r == 7 && c in 9..13 -> lerp(pCols[2], Color.White, 0.45f)
                                c == 7 && r in 9..13 -> lerp(pCols[3], Color.White, 0.45f)
                                r == 6 && c == 1 -> lerp(pCols[0], Color.White, 0.25f)
                                r == 1 && c == 8 -> lerp(pCols[1], Color.White, 0.25f)
                                r == 8 && c == 13 -> lerp(pCols[2], Color.White, 0.25f)
                                r == 13 && c == 6 -> lerp(pCols[3], Color.White, 0.25f)
                                else -> visual.cellLight
                            }
                            val topLeft = Offset(c * cell + 1f, r * cell + 1f)
                            val sz = Size(cell - 2f, cell - 2f)
                            drawRoundRect(
                                color = cellBg,
                                topLeft = topLeft,
                                size = sz,
                                cornerRadius = CornerRadius(cell * 0.18f, cell * 0.18f)
                            )
                            drawRoundRect(
                                color = visual.boardFrame.copy(alpha = 0.22f),
                                topLeft = topLeft,
                                size = sz,
                                cornerRadius = CornerRadius(cell * 0.18f, cell * 0.18f),
                                style = Stroke(width = 1.2f)
                            )

                            val trackIdx = LudoMotionPath.LOOP_COORDS.indexOf(r to c)
                            if (trackIdx in LudoRules.SAFE_TRACK_INDICES) {
                                drawLudoStar(
                                    center = Offset((c + 0.5f) * cell, (r + 0.5f) * cell),
                                    outerR = cell * 0.30f,
                                    color = tokens.glowAccent.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }

                    val yardSpecs = listOf(
                        Triple(0, 0, pCols[0]),
                        Triple(0, 9, pCols[1]),
                        Triple(9, 9, pCols[2]),
                        Triple(9, 0, pCols[3])
                    )
                    yardSpecs.forEach { (startR, startC, color) ->
                        val x = startC * cell + 2f
                        val y = startR * cell + 2f
                        val s = cell * 6f - 4f
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(lerp(color, Color.White, 0.22f), color),
                                start = Offset(x, y),
                                end = Offset(x + s, y + s)
                            ),
                            topLeft = Offset(x, y),
                            size = Size(s, s),
                            cornerRadius = CornerRadius(cell * 0.7f, cell * 0.7f)
                        )
                        drawRoundRect(
                            color = color.copy(alpha = 0.9f),
                            topLeft = Offset(x, y),
                            size = Size(s, s),
                            cornerRadius = CornerRadius(cell * 0.7f, cell * 0.7f),
                            style = Stroke(width = 2.5f)
                        )
                        val pad = cell * 0.78f
                        drawRoundRect(
                            color = Color(0xFFFFFCF6),
                            topLeft = Offset(x + pad, y + pad),
                            size = Size(s - pad * 2f, s - pad * 2f),
                            cornerRadius = CornerRadius(cell * 0.52f, cell * 0.52f)
                        )
                    }

                    LudoMotionPath.YARD_SPOTS.forEachIndexed { idx, list ->
                        val c = pCols[idx]
                        list.forEach { (r, col) ->
                            val center = Offset((col + 0.5f) * cell, (r + 0.5f) * cell)
                            drawCircle(color = lerp(c, Color.White, 0.70f), radius = cell * 0.42f, center = center)
                            drawCircle(color = c.copy(alpha = 0.65f), radius = cell * 0.42f, center = center, style = Stroke(2f))
                        }
                    }

                    val cx = 7.5f * cell
                    val cy = 7.5f * cell
                    val leftX = 6f * cell
                    val rightX = 9f * cell
                    val topY = 6f * cell
                    val bottomY = 9f * cell
                    val triangles = listOf(
                        Triple(Offset(leftX, topY), Offset(leftX, bottomY), pCols[0]),
                        Triple(Offset(leftX, topY), Offset(rightX, topY), pCols[1]),
                        Triple(Offset(rightX, topY), Offset(rightX, bottomY), pCols[2]),
                        Triple(Offset(leftX, bottomY), Offset(rightX, bottomY), pCols[3])
                    )
                    triangles.forEach { (a, b, color) ->
                        val p = Path().apply {
                            moveTo(a.x, a.y)
                            lineTo(b.x, b.y)
                            lineTo(cx, cy)
                            close()
                        }
                        drawPath(p, color = lerp(color, Color.White, 0.18f))
                        drawPath(p, color = Color.White, style = Stroke(width = 2f))
                    }
                    drawCircle(color = Color(0xFFFFF8DF), radius = cell * 0.58f, center = Offset(cx, cy))
                    drawCircle(color = tokens.glowAccent, radius = cell * 0.58f, center = Offset(cx, cy), style = Stroke(2.2f))
                    drawLudoStar(Offset(cx, cy), cell * 0.38f, tokens.glowAccent)
                }

                // 2. Single-pass animated overlay (renders ONLY the 8 or 16 player tokens instead of 225 grid cells)
                state.tokens.forEachIndexed { pIdx, list ->
                    val pColor = tokens.playerColors[state.players[pIdx].colorIndex % tokens.playerColors.size]
                    list.forEachIndexed { tIdx, targetProg ->
                        key(pIdx, tIdx) {
                            val targetCoord = remember(playerCount, pIdx, tIdx, targetProg) {
                                LudoMotionPath.cellCoordForProgress(playerCount, pIdx, tIdx, targetProg)
                            }
                            var prevProgress by remember { mutableIntStateOf(targetProg) }
                            val animRow = remember { Animatable(targetCoord.first) }
                            val animCol = remember { Animatable(targetCoord.second) }

                            LaunchedEffect(targetProg, state.moveCount, reduceMotion) {
                                val prev = prevProgress
                                if (reduceMotion || state.moveCount == 0 || prev == targetProg) {
                                    animRow.snapTo(targetCoord.first)
                                    animCol.snapTo(targetCoord.second)
                                } else {
                                    val waypoints = LudoMotionPath.computeStepWaypoints(
                                        playerCount = playerCount,
                                        playerIndex = pIdx,
                                        tokenIndex = tIdx,
                                        fromProgress = prev,
                                        toProgress = targetProg
                                    )
                                    val perStepMs = when {
                                        waypoints.size > 12 -> 18
                                        waypoints.size > 4 -> 75
                                        else -> 115
                                    }
                                    for ((wr, wc) in waypoints) {
                                        coroutineScope {
                                            launch { animRow.animateTo(wr, tween(perStepMs, easing = LinearEasing)) }
                                            launch { animCol.animateTo(wc, tween(perStepMs, easing = LinearEasing)) }
                                        }
                                    }
                                }
                                prevProgress = targetProg
                            }

                            val discreteKey = targetCoord.first.toInt() to targetCoord.second.toInt()
                            val stack = groupedByTargetCoord[discreteKey].orEmpty()
                            val isAtRest = abs(animRow.value - targetCoord.first) < 0.08f &&
                                abs(animCol.value - targetCoord.second) < 0.08f
                            val rank = stack.indexOf(pIdx to tIdx).coerceAtLeast(0)
                            val fanFraction = if (isAtRest && stack.size > 1) {
                                val angle = (rank * 2f * Math.PI.toFloat()) / stack.size.toFloat()
                                Offset(cos(angle) * 0.22f, sin(angle) * 0.22f)
                            } else Offset.Zero

                            val isCurrentMovable = canInteract && pIdx == state.currentPlayerIndex && tIdx in movableTokens
                            val tokenDp = if (isAtRest && stack.size > 1) cellDp * 0.82f else cellDp * 0.94f
                            val hitDp = maxOf(cellDp, 28.dp)
                            val centerX = cellDp * (animCol.value + 0.5f + fanFraction.x)
                            val centerY = cellDp * (animRow.value + 0.5f + fanFraction.y)

                            Box(
                                modifier = Modifier
                                    .offset(x = centerX - hitDp / 2f, y = centerY - hitDp / 2f)
                                    .size(hitDp)
                                    .zIndex(if (isCurrentMovable) 3f else 1f)
                                    .clip(CircleShape)
                                    .clickable(enabled = isCurrentMovable) {
                                        onAction(LudoAction.MoveToken(state.currentPlayerIndex, tIdx))
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(tokenDp)
                                        .clip(CircleShape)
                                        .then(
                                            if (isCurrentMovable) {
                                                Modifier.border(2.2.dp, Color(0xFFFFD644).copy(alpha = pulseAlpha), CircleShape)
                                            } else Modifier
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val radius = size.minDimension * 0.43f
                                        val c = Offset(size.width / 2f, size.height / 2f)
                                        drawCircle(
                                            color = Color.Black.copy(alpha = 0.24f),
                                            radius = radius,
                                            center = Offset(c.x, c.y + radius * 0.16f)
                                        )
                                        drawCircle(
                                            brush = Brush.radialGradient(
                                                colors = listOf(lerp(pColor, Color.White, 0.42f), pColor, lerp(pColor, Color.Black, 0.25f)),
                                                center = Offset(c.x - radius * 0.25f, c.y - radius * 0.25f),
                                                radius = radius * 1.4f
                                            ),
                                            radius = radius,
                                            center = c
                                        )
                                        drawCircle(color = Color.White, radius = radius, center = c, style = Stroke(width = 1.8f))
                                        drawCircle(
                                            color = Color.White.copy(alpha = 0.35f),
                                            radius = radius * 0.36f,
                                            center = Offset(c.x - radius * 0.15f, c.y - radius * 0.15f)
                                        )
                                    }
                                    val fontPx = with(density) { (tokenDp * 0.42f).toSp() }
                                    Text(
                                        text = "${tIdx + 1}",
                                        fontSize = fontPx,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Integrated 3D Cube Dice + 3D Roll Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Dice3D(
                value = state.diceValue,
                rollTrigger = state.turnId,
                enabled = canInteract && state.awaitingRoll && state.status == MatchStatus.IN_PROGRESS,
                accentColor = activeColor,
                size = 64.dp,
                testTagName = diceTestTag,
                onRoll = { onAction(LudoAction.RollDice(state.currentPlayerIndex)) }
            )

            BoardBox3DButton(
                onClick = { onAction(LudoAction.RollDice(state.currentPlayerIndex)) },
                enabled = canInteract && state.awaitingRoll && state.status == MatchStatus.IN_PROGRESS,
                containerColor = activeColor,
                contentColor = Color.White,
                modifier = Modifier
                    .weight(1f)
                    .testTag("ludo_roll_button")
            ) {
                Icon(Icons.Default.Casino, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (state.awaitingRoll) "انداختن تاس" else "تاس: ${state.diceValue ?: "-"}",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }

        if (canInteract && !state.awaitingRoll && movableTokens.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                for (tIdx in movableTokens.sorted()) {
                    BoardBox3DTonalButton(
                        onClick = { onAction(LudoAction.MoveToken(state.currentPlayerIndex, tIdx)) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f).testTag("ludo_token_btn_$tIdx")
                    ) {
                        Box(
                            modifier = Modifier.size(12.dp).clip(CircleShape).background(activeColor)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("مهره ${tIdx + 1}", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawLudoStar(center: Offset, outerR: Float, color: Color) {
    val innerR = outerR * 0.45f
    val path = Path()
    for (i in 0 until 10) {
        val angle = (-90.0 + i * 36.0) * Math.PI / 180.0
        val r = if (i % 2 == 0) outerR else innerR
        val x = center.x + (r * cos(angle)).toFloat()
        val y = center.y + (r * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color = color)
}
