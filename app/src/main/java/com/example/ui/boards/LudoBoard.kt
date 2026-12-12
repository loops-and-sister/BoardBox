package com.example.ui.boards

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
import com.example.ui.components.Dice3D
import com.example.ui.theme.LocalBoardBoxTokens
import com.example.ui.theme.LocalReduceMotion
import kotlin.math.cos
import kotlin.math.sin

private val LUDO_LOOP_COORDS: List<Pair<Int, Int>> = listOf(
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

private fun ludoHomeColumnCoord(slotColorIdx: Int, stepInHome: Int): Pair<Int, Int> {
    val offset = stepInHome - 50
    return when (slotColorIdx) {
        0 -> 7 to offset
        1 -> offset to 7
        2 -> 7 to (14 - offset)
        else -> (14 - offset) to 7
    }
}

private fun ludoSlotIdx(playerCount: Int, playerIndex: Int): Int =
    if (playerCount == 2 && playerIndex == 1) 2 else playerIndex

@Composable
fun LudoBoard(
    state: LudoState,
    canInteract: Boolean,
    options: GameOptionsConfig = GameOptionsConfig(),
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

        // Completely Redesigned Fantasy Ludo Board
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
            Box(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                // Vector-illustrated track, yards, pedestals, star tiles, and central crown goal
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cell = size.minDimension / 15f
                    val pCols = tokens.playerColors

                    // Draw outer cell grid & track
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

                            val trackIdx = LUDO_LOOP_COORDS.indexOf(r to c)
                            if (trackIdx in LudoRules.SAFE_TRACK_INDICES) {
                                drawLudoStar(
                                    center = Offset((c + 0.5f) * cell, (r + 0.5f) * cell),
                                    outerR = cell * 0.30f,
                                    color = tokens.glowAccent.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }

                    // 4 Fantasy Courtyard Enclosures (Yards)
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
                        // Cream inner medallion tray
                        val pad = cell * 0.78f
                        drawRoundRect(
                            color = Color(0xFFFFFCF6),
                            topLeft = Offset(x + pad, y + pad),
                            size = Size(s - pad * 2f, s - pad * 2f),
                            cornerRadius = CornerRadius(cell * 0.52f, cell * 0.52f)
                        )
                    }

                    // 4 Yard Pedestal circles
                    val yardSpots = listOf(
                        listOf(1 to 1, 1 to 4, 4 to 1, 4 to 4),
                        listOf(1 to 10, 1 to 13, 4 to 10, 4 to 13),
                        listOf(10 to 10, 10 to 13, 13 to 10, 13 to 13),
                        listOf(10 to 1, 10 to 4, 13 to 1, 13 to 4)
                    )
                    yardSpots.forEachIndexed { idx, list ->
                        val c = pCols[idx]
                        list.forEach { (r, col) ->
                            val center = Offset((col + 0.5f) * cell, (r + 0.5f) * cell)
                            drawCircle(color = lerp(c, Color.White, 0.70f), radius = cell * 0.42f, center = center)
                            drawCircle(color = c.copy(alpha = 0.65f), radius = cell * 0.42f, center = center, style = Stroke(2f))
                        }
                    }

                    // Central 3x3 Goal Plaza (4 colored finish triangles + center crown star)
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

                // Sculpted Interactive Tokens Overlay aligned to 15x15 cells
                Column(modifier = Modifier.fillMaxSize()) {
                    for (r in 0..14) {
                        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            for (c in 0..14) {
                                Box(
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    LudoCellTokensOverlay(
                                        r = r,
                                        c = c,
                                        state = state,
                                        canInteract = canInteract,
                                        movableTokens = movableTokens,
                                        pulseAlpha = pulseAlpha,
                                        onSelectToken = { tIdx ->
                                            onAction(LudoAction.MoveToken(state.currentPlayerIndex, tIdx))
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Integrated 3D Cube Dice + Roll Button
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
                testTagName = "ludo_dice_3d",
                onRoll = { onAction(LudoAction.RollDice(state.currentPlayerIndex)) }
            )

            Button(
                onClick = { onAction(LudoAction.RollDice(state.currentPlayerIndex)) },
                enabled = canInteract && state.awaitingRoll && state.status == MatchStatus.IN_PROGRESS,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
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
                    FilledTonalButton(
                        onClick = { onAction(LudoAction.MoveToken(state.currentPlayerIndex, tIdx)) },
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

@Composable
private fun LudoCellTokensOverlay(
    r: Int,
    c: Int,
    state: LudoState,
    canInteract: Boolean,
    movableTokens: Set<Int>,
    pulseAlpha: Float,
    onSelectToken: (Int) -> Unit
) {
    val tokens = LocalBoardBoxTokens.current
    val yardSpots = listOf(
        listOf(1 to 1, 1 to 4, 4 to 1, 4 to 4),
        listOf(1 to 10, 1 to 13, 4 to 10, 4 to 13),
        listOf(10 to 10, 10 to 13, 13 to 10, 13 to 13),
        listOf(10 to 1, 10 to 4, 13 to 1, 13 to 4)
    )
    val centerSpots = listOf(7 to 6, 6 to 7, 7 to 8, 8 to 7)

    val matching = mutableListOf<Pair<Int, Int>>()
    state.tokens.forEachIndexed { pIdx, list ->
        val slot = ludoSlotIdx(state.players.size, pIdx)
        list.forEachIndexed { tIdx, prog ->
            val coord = when {
                prog == -1 -> yardSpots[slot][tIdx]
                prog in 0..50 -> {
                    val globalIdx = LudoRules.toGlobalTrackIndex(state.players.size, pIdx, prog)
                    if (globalIdx != null) LUDO_LOOP_COORDS[globalIdx] else (-1 to -1)
                }
                prog in 51..55 -> ludoHomeColumnCoord(slot, prog)
                else -> centerSpots[slot]
            }
            if (coord == r to c) matching.add(pIdx to tIdx)
        }
    }
    if (matching.isEmpty()) return

    val activeMatch = matching.firstOrNull { (p, t) ->
        p == state.currentPlayerIndex && t in movableTokens
    } ?: matching.first()
    val (pIdx, tIdx) = activeMatch
    val isCurrentMovable = canInteract && pIdx == state.currentPlayerIndex && tIdx in movableTokens
    val color = tokens.playerColors[state.players[pIdx].colorIndex % tokens.playerColors.size]

    Box(
        modifier = Modifier
            .fillMaxSize(0.92f)
            .clip(CircleShape)
            .then(
                if (isCurrentMovable) {
                    Modifier.border(2.2.dp, Color(0xFFFFD644).copy(alpha = pulseAlpha), CircleShape)
                } else Modifier
            )
            .clickable(enabled = isCurrentMovable) { onSelectToken(tIdx) },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension * 0.42f
            val center = Offset(size.width / 2f, size.height / 2f)
            // Soft bottom drop shadow
            drawCircle(
                color = Color.Black.copy(alpha = 0.22f),
                radius = radius,
                center = Offset(center.x, center.y + radius * 0.16f)
            )
            // Main 3D sculpted pawn body
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(lerp(color, Color.White, 0.42f), color, lerp(color, Color.Black, 0.25f)),
                    center = Offset(center.x - radius * 0.25f, center.y - radius * 0.25f),
                    radius = radius * 1.4f
                ),
                radius = radius,
                center = center
            )
            drawCircle(color = Color.White, radius = radius, center = center, style = Stroke(width = 1.8f))
            // Inner glossy cap
            drawCircle(color = Color.White.copy(alpha = 0.35f), radius = radius * 0.36f, center = Offset(center.x - radius * 0.15f, center.y - radius * 0.15f))
        }
        Text(
            text = if (matching.size > 1) "×${matching.size}" else "${tIdx + 1}",
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}
