package com.example.ui.boards

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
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
import com.example.ui.components.BoardBox3DButton
import com.example.ui.components.Dice3D
import com.example.ui.components.LtrText
import com.example.ui.theme.LocalBoardBoxTokens
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.NunitoFontFamily
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class SnakesWaypoint(
    val xNorm: Float,
    val yNorm: Float,
    val segmentDurationMs: Int
)

object SnakesMotionPath {
    fun cellCenterNormalized(num: Int): Pair<Float, Float> {
        if (num <= 0) return 0.05f to 0.975f
        val clamped = num.coerceIn(1, 100)
        val zero = clamped - 1
        val boardRow = zero / 10
        val rem = zero % 10
        val col = if (boardRow % 2 == 0) rem else (9 - rem)
        val rowFromTop = 9 - boardRow
        return ((col + 0.5f) / 10f) to ((rowFromTop + 0.5f) / 10f)
    }

    fun snakeControlPointsNormalized(
        headNum: Int,
        tailNum: Int,
        snakeIndex: Int
    ): Pair<Pair<Float, Float>, Pair<Float, Float>> {
        val (hx, hy) = cellCenterNormalized(headNum)
        val (tx, ty) = cellCenterNormalized(tailNum)
        val dx = tx - hx
        val dy = ty - hy
        val len = sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
        val nx = -dy / len
        val ny = dx / len
        val curveSign = if (snakeIndex % 2 == 0) 1f else -1f
        val cellSize = 0.1f
        val wave = minOf(len * 0.24f, cellSize * 1.05f) * curveSign
        val c1 = (hx + dx * 0.30f + nx * wave) to (hy + dy * 0.30f + ny * wave)
        val c2 = (hx + dx * 0.70f - nx * wave) to (hy + dy * 0.70f - ny * wave)
        return c1 to c2
    }

    fun sampleSnakeBezierNormalized(
        headNum: Int,
        tailNum: Int,
        snakeIndex: Int,
        samples: Int = 12
    ): List<Pair<Float, Float>> {
        val (hx, hy) = cellCenterNormalized(headNum)
        val (tx, ty) = cellCenterNormalized(tailNum)
        val (c1, c2) = snakeControlPointsNormalized(headNum, tailNum, snakeIndex)
        return (1..samples).map { i ->
            val t = i.toFloat() / samples.toFloat()
            val u = 1f - t
            val b0 = u * u * u
            val b1 = 3f * u * u * t
            val b2 = 3f * u * t * t
            val b3 = t * t * t
            val x = b0 * hx + b1 * c1.first + b2 * c2.first + b3 * tx
            val y = b0 * hy + b1 * c1.second + b2 * c2.second + b3 * ty
            x to y
        }
    }

    /**
     * Converts engine `lastTrail` into path-accurate normalized coordinates:
     * - sequential square hops (forward roll or bounce back past 100)
     * - smooth linear climb along ladders
     * - cubic Bezier glide matching `drawCartoonSnake` down snakes
     */
    fun buildPathWaypointsNormalized(startPos: Int, trail: List<Int>): List<SnakesWaypoint> {
        if (trail.isEmpty()) {
            val (x, y) = cellCenterNormalized(startPos)
            return listOf(SnakesWaypoint(x, y, 80))
        }
        val waypoints = mutableListOf<SnakesWaypoint>()
        var prev = startPos
        val snakeKeys = SnakesAndLaddersRules.SNAKES.keys.toList()

        for (step in trail) {
            when {
                SnakesAndLaddersRules.SNAKES[prev] == step -> {
                    val snakeIdx = snakeKeys.indexOf(prev).coerceAtLeast(0)
                    val curve = sampleSnakeBezierNormalized(prev, step, snakeIdx, samples = 12)
                    curve.forEach { (sx, sy) ->
                        waypoints.add(SnakesWaypoint(sx, sy, 36))
                    }
                }
                SnakesAndLaddersRules.LADDERS[prev] == step -> {
                    val (lx, ly) = cellCenterNormalized(step)
                    waypoints.add(SnakesWaypoint(lx, ly, 360))
                }
                else -> {
                    val (cx, cy) = cellCenterNormalized(step)
                    waypoints.add(SnakesWaypoint(cx, cy, 105))
                }
            }
            prev = step
        }
        return waypoints
    }
}

@Composable
fun SnakesAndLaddersBoard(
    state: SnakesAndLaddersState,
    canInteract: Boolean,
    options: GameOptionsConfig = GameOptionsConfig(),
    diceTestTag: String = "snakes_dice_3d",
    onAction: (GameAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalBoardBoxTokens.current
    val visual = tokens.forGame(GameId.SNAKES_AND_LADDERS).applyBoardStyle(options.boardStyleIndex)
    val reduceMotion = LocalReduceMotion.current

    val playerCount = state.players.size
    val animXList = remember(playerCount) {
        List(playerCount) { i ->
            val p = state.positions.getOrElse(i) { 0 }
            Animatable(SnakesMotionPath.cellCenterNormalized(p).first)
        }
    }
    val animYList = remember(playerCount) {
        List(playerCount) { i ->
            val p = state.positions.getOrElse(i) { 0 }
            Animatable(SnakesMotionPath.cellCenterNormalized(p).second)
        }
    }
    var prevPositions by remember(playerCount) { mutableStateOf(state.positions) }

    LaunchedEffect(state.stateVersion, state.positions, reduceMotion) {
        val oldPositions = prevPositions
        if (reduceMotion || state.moveCount == 0 || oldPositions.size != state.positions.size) {
            state.positions.forEachIndexed { idx, p ->
                val (nx, ny) = SnakesMotionPath.cellCenterNormalized(p)
                animXList[idx].snapTo(nx)
                animYList[idx].snapTo(ny)
            }
            prevPositions = state.positions
            return@LaunchedEffect
        }

        val movedIdx = state.positions.indices.firstOrNull { oldPositions[it] != state.positions[it] }
        // Snap any non-moving players directly if mismatched
        state.positions.forEachIndexed { idx, p ->
            if (idx != movedIdx) {
                val (nx, ny) = SnakesMotionPath.cellCenterNormalized(p)
                animXList[idx].snapTo(nx)
                animYList[idx].snapTo(ny)
            }
        }
        if (movedIdx != null) {
            val startPos = oldPositions[movedIdx]
            val waypoints = if (state.lastTrail.isNotEmpty() && state.lastTrail.last() == state.positions[movedIdx]) {
                SnakesMotionPath.buildPathWaypointsNormalized(startPos, state.lastTrail)
            } else {
                val (nx, ny) = SnakesMotionPath.cellCenterNormalized(state.positions[movedIdx])
                listOf(SnakesWaypoint(nx, ny, 260))
            }
            for (wp in waypoints) {
                val easing = if (wp.segmentDurationMs >= 250) FastOutSlowInEasing else LinearEasing
                coroutineScope {
                    launch { animXList[movedIdx].animateTo(wp.xNorm, tween(wp.segmentDurationMs, easing = easing)) }
                    launch { animYList[movedIdx].animateTo(wp.yNorm, tween(wp.segmentDurationMs, easing = easing)) }
                }
            }
        }
        prevPositions = state.positions
    }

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

        Surface(
            shape = RoundedCornerShape(tokens.cardCornerRadius + 2.dp),
            color = visual.boardInnerSurface,
            shadowElevation = 6.dp,
            border = androidx.compose.foundation.BorderStroke(tokens.frameBorderWidth, visual.boardFrame),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .testTag("snakes_board_canvas")
        ) {
            Box(modifier = Modifier.fillMaxSize().padding(5.dp)) {
                Column(modifier = Modifier.fillMaxSize()) {
                    for (rowFromTop in 0..9) {
                        val boardRow = 9 - rowFromTop
                        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            for (col in 0..9) {
                                val cellNumber = if (boardRow % 2 == 0) {
                                    boardRow * 10 + col + 1
                                } else {
                                    boardRow * 10 + (9 - col) + 1
                                }
                                val isGoal = cellNumber == 100
                                val isStart = cellNumber == 1
                                val bg = when {
                                    isGoal -> Color(0xFFFFE58F)
                                    isStart -> Color(0xFFC8F7DC)
                                    (rowFromTop + col) % 2 == 0 -> visual.cellLight
                                    else -> visual.cellDark
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .background(bg)
                                        .border(0.5.dp, visual.boardFrame.copy(alpha = 0.25f))
                                ) {
                                    LtrText(
                                        text = "$cellNumber",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = NunitoFontFamily,
                                            fontSize = 8.5.sp,
                                            fontWeight = if (isGoal || isStart) FontWeight.Bold else FontWeight.SemiBold
                                        ),
                                        color = tokens.colorScheme.onBackground.copy(alpha = 0.85f),
                                        modifier = Modifier.align(Alignment.TopStart).padding(2.dp)
                                    )
                                    if (isGoal) {
                                        Text(
                                            text = "پایان★",
                                            fontSize = 7.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFB36B00),
                                            modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Canvas(modifier = Modifier.fillMaxSize()) {
                    fun cellCenter(num: Int): Offset {
                        val (nx, ny) = SnakesMotionPath.cellCenterNormalized(num)
                        return Offset(nx * size.width, ny * size.height)
                    }

                    val cw = size.width / 10f

                    // 1. Real Wooden Ladders
                    SnakesAndLaddersRules.LADDERS.entries.forEach { (start, end) ->
                        drawCartoonLadder(
                            start = cellCenter(start),
                            end = cellCenter(end),
                            widthPx = cw * 0.42f,
                            woodColor = visual.ladderWood
                        )
                    }

                    // 2. Real Illustrated Cartoon Snakes
                    SnakesAndLaddersRules.SNAKES.entries.forEachIndexed { idx, (headNum, tailNum) ->
                        val snakeColor = visual.snakePalette[idx % visual.snakePalette.size]
                        drawCartoonSnake(
                            head = cellCenter(headNum),
                            tail = cellCenter(tailNum),
                            cellSize = cw,
                            bodyColor = snakeColor,
                            curveSign = if (idx % 2 == 0) 1f else -1f
                        )
                    }

                    // 3. Path-Animated Sculpted Player Tokens
                    state.players.forEachIndexed { pIdx, p ->
                        val normX = animXList.getOrNull(pIdx)?.value
                            ?: SnakesMotionPath.cellCenterNormalized(state.positions[pIdx]).first
                        val normY = animYList.getOrNull(pIdx)?.value
                            ?: SnakesMotionPath.cellCenterNormalized(state.positions[pIdx]).second

                        val rawCenter = Offset(normX * size.width, normY * size.height)
                        val sameCell = state.positions.indices.filter { state.positions[it] == state.positions[pIdx] }
                        val rankInCell = sameCell.indexOf(pIdx).coerceAtLeast(0)
                        val baseCenter = if (state.positions[pIdx] == 0) {
                            Offset(rawCenter.x + rankInCell * cw * 0.16f, rawCenter.y)
                        } else if (sameCell.size > 1) {
                            val angle = (rankInCell * 2f * Math.PI.toFloat()) / sameCell.size
                            Offset(rawCenter.x + cos(angle) * cw * 0.17f, rawCenter.y + sin(angle) * cw * 0.17f)
                        } else rawCenter

                        val pCol = tokens.playerColors[p.colorIndex % tokens.playerColors.size]
                        val r = cw * 0.25f
                        drawCircle(color = Color.Black.copy(alpha = 0.28f), radius = r, center = Offset(baseCenter.x, baseCenter.y + r * 0.22f))
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(lerp(pCol, Color.White, 0.42f), pCol),
                                center = Offset(baseCenter.x - r * 0.25f, baseCenter.y - r * 0.25f),
                                radius = r * 1.3f
                            ),
                            radius = r,
                            center = baseCenter
                        )
                        drawCircle(color = Color.White, radius = r, center = baseCenter, style = Stroke(width = 2.2f))
                    }
                }
            }
        }

        // Integrated 3D Dice + 3D Roll Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Dice3D(
                value = state.lastDice,
                rollTrigger = state.turnId,
                enabled = canInteract && state.status == MatchStatus.IN_PROGRESS,
                accentColor = activeColor,
                size = 64.dp,
                testTagName = diceTestTag,
                onRoll = { onAction(SnakesAndLaddersAction(state.currentPlayerIndex)) }
            )

            BoardBox3DButton(
                onClick = { onAction(SnakesAndLaddersAction(state.currentPlayerIndex)) },
                enabled = canInteract && state.status == MatchStatus.IN_PROGRESS,
                containerColor = activeColor,
                contentColor = Color.White,
                modifier = Modifier
                    .weight(1f)
                    .testTag("snakes_roll_button")
            ) {
                Icon(Icons.Default.Casino, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("پرتاب تاس", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

private fun DrawScope.drawCartoonLadder(
    start: Offset,
    end: Offset,
    widthPx: Float,
    woodColor: Color
) {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val len = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
    val nx = -dy / len
    val ny = dx / len
    val halfW = widthPx * 0.42f

    val leftStart = Offset(start.x + nx * halfW, start.y + ny * halfW)
    val leftEnd = Offset(end.x + nx * halfW, end.y + ny * halfW)
    val rightStart = Offset(start.x - nx * halfW, start.y - ny * halfW)
    val rightEnd = Offset(end.x - nx * halfW, end.y - ny * halfW)

    val railStroke = (widthPx * 0.16f).coerceIn(4f, 9f)
    val darkWood = lerp(woodColor, Color.Black, 0.28f)
    val lightWood = lerp(woodColor, Color.White, 0.24f)

    drawLine(Color.Black.copy(alpha = 0.16f), leftStart + Offset(3f, 4f), leftEnd + Offset(3f, 4f), strokeWidth = railStroke, cap = StrokeCap.Round)
    drawLine(Color.Black.copy(alpha = 0.16f), rightStart + Offset(3f, 4f), rightEnd + Offset(3f, 4f), strokeWidth = railStroke, cap = StrokeCap.Round)

    val rungCount = (len / (widthPx * 0.85f)).toInt().coerceIn(3, 10)
    for (i in 1 until rungCount) {
        val t = i.toFloat() / rungCount.toFloat()
        val lPt = Offset(leftStart.x + (leftEnd.x - leftStart.x) * t, leftStart.y + (leftEnd.y - leftStart.y) * t)
        val rPt = Offset(rightStart.x + (rightEnd.x - rightStart.x) * t, rightStart.y + (rightEnd.y - rightStart.y) * t)
        drawLine(darkWood, lPt, rPt, strokeWidth = railStroke * 0.95f, cap = StrokeCap.Round)
        drawLine(lightWood, lPt, rPt, strokeWidth = railStroke * 0.45f, cap = StrokeCap.Round)
    }

    drawLine(darkWood, leftStart, leftEnd, strokeWidth = railStroke * 1.15f, cap = StrokeCap.Round)
    drawLine(woodColor, leftStart, leftEnd, strokeWidth = railStroke * 0.72f, cap = StrokeCap.Round)
    drawLine(darkWood, rightStart, rightEnd, strokeWidth = railStroke * 1.15f, cap = StrokeCap.Round)
    drawLine(woodColor, rightStart, rightEnd, strokeWidth = railStroke * 0.72f, cap = StrokeCap.Round)
}

private fun DrawScope.drawCartoonSnake(
    head: Offset,
    tail: Offset,
    cellSize: Float,
    bodyColor: Color,
    curveSign: Float
) {
    val dx = tail.x - head.x
    val dy = tail.y - head.y
    val len = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
    val nx = -dy / len
    val ny = dx / len
    val wave = minOf(len * 0.24f, cellSize * 1.05f) * curveSign

    val c1 = Offset(head.x + dx * 0.30f + nx * wave, head.y + dy * 0.30f + ny * wave)
    val c2 = Offset(head.x + dx * 0.70f - nx * wave, head.y + dy * 0.70f - ny * wave)

    val path = Path().apply {
        moveTo(head.x, head.y)
        cubicTo(c1.x, c1.y, c2.x, c2.y, tail.x, tail.y)
    }

    val bodyW = (cellSize * 0.26f).coerceIn(8f, 18f)
    val darkOutline = lerp(bodyColor, Color.Black, 0.36f)
    val bellySpot = lerp(bodyColor, Color.White, 0.55f)

    drawPath(path, color = darkOutline.copy(alpha = 0.85f), style = Stroke(width = bodyW + 3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, color = bodyColor.copy(alpha = 0.86f), style = Stroke(width = bodyW, cap = StrokeCap.Round, join = StrokeJoin.Round))

    val pm = PathMeasure()
    pm.setPath(path, false)
    val totalLen = pm.length
    val spots = 6
    for (i in 1 until spots) {
        val pos = pm.getPosition(totalLen * (i.toFloat() / spots))
        drawCircle(color = bellySpot.copy(alpha = 0.78f), radius = bodyW * 0.22f, center = pos)
    }

    drawCircle(color = darkOutline, radius = bodyW * 0.24f, center = tail)

    val headR = bodyW * 0.72f
    val dirAngle = atan2(head.y - c1.y, head.x - c1.x)
    val tongueTip = Offset(head.x + cos(dirAngle) * headR * 1.75f, head.y + sin(dirAngle) * headR * 1.75f)
    val forkL = Offset(tongueTip.x + cos(dirAngle + 0.5f) * headR * 0.45f, tongueTip.y + sin(dirAngle + 0.5f) * headR * 0.45f)
    val forkR = Offset(tongueTip.x + cos(dirAngle - 0.5f) * headR * 0.45f, tongueTip.y + sin(dirAngle - 0.5f) * headR * 0.45f)
    drawLine(Color(0xFFE63946), head, tongueTip, strokeWidth = 2.4f, cap = StrokeCap.Round)
    drawLine(Color(0xFFE63946), tongueTip, forkL, strokeWidth = 2.0f, cap = StrokeCap.Round)
    drawLine(Color(0xFFE63946), tongueTip, forkR, strokeWidth = 2.0f, cap = StrokeCap.Round)

    drawCircle(color = darkOutline, radius = headR + 1.8f, center = head)
    drawCircle(color = lerp(bodyColor, Color.White, 0.14f), radius = headR, center = head)

    val perp = dirAngle + Math.PI.toFloat() / 2f
    val eyeOffsetFwd = headR * 0.22f
    val eyeSpread = headR * 0.42f
    val leftEye = Offset(
        head.x + cos(dirAngle) * eyeOffsetFwd + cos(perp) * eyeSpread,
        head.y + sin(dirAngle) * eyeOffsetFwd + sin(perp) * eyeSpread
    )
    val rightEye = Offset(
        head.x + cos(dirAngle) * eyeOffsetFwd - cos(perp) * eyeSpread,
        head.y + sin(dirAngle) * eyeOffsetFwd - sin(perp) * eyeSpread
    )
    drawCircle(Color.White, radius = headR * 0.30f, center = leftEye)
    drawCircle(Color.White, radius = headR * 0.30f, center = rightEye)
    drawCircle(Color(0xFF1A1E29), radius = headR * 0.16f, center = leftEye)
    drawCircle(Color(0xFF1A1E29), radius = headR * 0.16f, center = rightEye)
}
