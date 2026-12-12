package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalBoardBoxTokens
import com.example.ui.theme.LocalReduceMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class Vec3(val x: Float, val y: Float, val z: Float)

private fun rotateVec(v: Vec3, rx: Float, ry: Float, rz: Float): Vec3 {
    // Rotate X
    val cosX = cos(rx)
    val sinX = sin(rx)
    val y1 = v.y * cosX - v.z * sinX
    val z1 = v.y * sinX + v.z * cosX
    // Rotate Y
    val cosY = cos(ry)
    val sinY = sin(ry)
    val x2 = v.x * cosY + z1 * sinY
    val z2 = -v.x * sinY + z1 * cosY
    // Rotate Z
    val cosZ = cos(rz)
    val sinZ = sin(rz)
    val x3 = x2 * cosZ - y1 * sinZ
    val y3 = x2 * sinZ + y1 * cosZ
    return Vec3(x3, y3, z2)
}

private fun dot(a: Vec3, b: Vec3): Float = a.x * b.x + a.y * b.y + a.z * b.z

private fun cross(a: Vec3, b: Vec3): Vec3 = Vec3(
    a.y * b.z - a.z * b.y,
    a.z * b.x - a.x * b.z,
    a.x * b.y - a.y * b.x
)

private fun sub(a: Vec3, b: Vec3) = Vec3(a.x - b.x, a.y - b.y, a.z - b.z)

private fun normalize(v: Vec3): Vec3 {
    val len = kotlin.math.sqrt(v.x * v.x + v.y * v.y + v.z * v.z).coerceAtLeast(1e-5f)
    return Vec3(v.x / len, v.y / len, v.z / len)
}

/**
 * Target Euler angles (radians) so face `1..6` faces cleanly forward (+Z) with a slight attractive 3D isometric tilt.
 */
private fun targetAnglesForFace(face: Int): Triple<Float, Float, Float> {
    val tiltX = 0.28f
    val tiltY = -0.32f
    return when (face) {
        1 -> Triple(tiltX, tiltY, 0f)
        2 -> Triple(tiltX, tiltY - (PI.toFloat() / 2f), 0f)
        3 -> Triple(tiltX + (PI.toFloat() / 2f), tiltY, 0f)
        4 -> Triple(tiltX - (PI.toFloat() / 2f), tiltY, 0f)
        5 -> Triple(tiltX, tiltY + (PI.toFloat() / 2f), 0f)
        6 -> Triple(tiltX, tiltY + PI.toFloat(), 0f)
        else -> Triple(0.45f, 0.58f, 0.25f)
    }
}

private fun pipOffsetsForFace(face: Int): List<Pair<Float, Float>> = when (face) {
    1 -> listOf(0f to 0f)
    2 -> listOf(-0.46f to -0.46f, 0.46f to 0.46f)
    3 -> listOf(-0.48f to -0.48f, 0f to 0f, 0.48f to 0.48f)
    4 -> listOf(-0.45f to -0.45f, 0.45f to -0.45f, -0.45f to 0.45f, 0.45f to 0.45f)
    5 -> listOf(-0.46f to -0.46f, 0.46f to -0.46f, 0f to 0f, -0.46f to 0.46f, 0.46f to 0.46f)
    6 -> listOf(
        -0.44f to -0.52f, 0.44f to -0.52f,
        -0.44f to 0f, 0.44f to 0f,
        -0.44f to 0.52f, 0.44f to 0.52f
    )
    else -> emptyList()
}

private data class CubeFaceSpec(
    val faceNumber: Int,
    val cornerIndices: List<Int>
)

private val CUBE_VERTICES = listOf(
    Vec3(-1f, -1f, 1f),  // 0: top-left-front
    Vec3(1f, -1f, 1f),   // 1: top-right-front
    Vec3(1f, 1f, 1f),    // 2: bottom-right-front
    Vec3(-1f, 1f, 1f),   // 3: bottom-left-front
    Vec3(-1f, -1f, -1f), // 4: top-left-back
    Vec3(1f, -1f, -1f),  // 5: top-right-back
    Vec3(1f, 1f, -1f),   // 6: bottom-right-back
    Vec3(-1f, 1f, -1f)   // 7: bottom-left-back
)

private val CUBE_FACES = listOf(
    CubeFaceSpec(1, listOf(0, 1, 2, 3)), // Front (+Z)
    CubeFaceSpec(2, listOf(1, 5, 6, 2)), // Right (+X)
    CubeFaceSpec(3, listOf(4, 5, 1, 0)), // Top (-Y)
    CubeFaceSpec(4, listOf(3, 2, 6, 7)), // Bottom (+Y)
    CubeFaceSpec(5, listOf(4, 0, 3, 7)), // Left (-X)
    CubeFaceSpec(6, listOf(5, 4, 7, 6))  // Back (-Z)
)

/**
 * True perspective-projected 3D Cube Dice with 6 faces, standard pips (1..6),
 * surface lighting, shadow, and lift-spin-land animation synchronized to rollTrigger.
 */
@Composable
fun Dice3D(
    value: Int?,
    rollTrigger: Any?,
    enabled: Boolean,
    accentColor: Color,
    size: Dp = 74.dp,
    testTagName: String = "dice_3d_cube",
    onRoll: (() -> Unit)? = null
) {
    val tokens = LocalBoardBoxTokens.current
    val reduceMotion = LocalReduceMotion.current

    val target = targetAnglesForFace(value ?: 0)
    val rollAnim = remember { Animatable(1f) }
    val rxAnim = remember { Animatable(target.first) }
    val ryAnim = remember { Animatable(target.second) }
    val rzAnim = remember { Animatable(target.third) }

    LaunchedEffect(rollTrigger, value, reduceMotion) {
        if (value == null) {
            rxAnim.snapTo(target.first)
            ryAnim.snapTo(target.second)
            rzAnim.snapTo(target.third)
            rollAnim.snapTo(1f)
            return@LaunchedEffect
        }
        if (reduceMotion) {
            rxAnim.snapTo(target.first)
            ryAnim.snapTo(target.second)
            rzAnim.snapTo(target.third)
            rollAnim.snapTo(1f)
        } else {
            val spinX = target.first + 2f * PI.toFloat() * 2f
            val spinY = target.second + 2f * PI.toFloat() * 2f
            val spinZ = target.third + 2f * PI.toFloat()
            rollAnim.snapTo(0f)
            // Start tumble from slightly shifted angle for visible physical spin
            rxAnim.snapTo(target.first - 0.5f)
            ryAnim.snapTo(target.second - 0.7f)
            rzAnim.snapTo(target.third - 0.3f)

            val animSpec = tween<Float>(durationMillis = 620, easing = FastOutSlowInEasing)
            rollAnim.animateTo(1f, animSpec) {
                // interpolate rotation values alongside lift progress
            }
            rxAnim.snapTo(spinX)
            ryAnim.snapTo(spinY)
            rzAnim.snapTo(spinZ)
        }
    }

    // Drive smooth simultaneous rotation during rollAnim
    val curRx = if (reduceMotion || rollAnim.value >= 0.999f) target.first
    else target.first + (1f - rollAnim.value) * (2f * PI.toFloat() * 2f)
    val curRy = if (reduceMotion || rollAnim.value >= 0.999f) target.second
    else target.second + (1f - rollAnim.value) * (2f * PI.toFloat() * 2.5f)
    val curRz = if (reduceMotion || rollAnim.value >= 0.999f) target.third
    else target.third + (1f - rollAnim.value) * (2f * PI.toFloat())

    val liftFactor = if (reduceMotion) 0f else sin(rollAnim.value * PI.toFloat()).coerceAtLeast(0f)

    val desc = if (value != null) "تاس سه‌بعدی با عدد $value" else "تاس سه‌بعدی آماده پرتاب"

    Box(
        modifier = Modifier
            .size(size)
            .testTag(testTagName)
            .semantics { contentDescription = desc }
            .then(
                if (enabled && onRoll != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = onRoll
                    )
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val minDim = minOf(w, h)
            val cubeScale = minDim * (0.28f + 0.04f * liftFactor)
            val centerYOffset = -minDim * 0.08f * liftFactor
            val cameraDist = 4.3f

            // Ground shadow
            drawOval(
                color = Color(0xFF1F2433).copy(alpha = (0.18f - 0.07f * liftFactor).coerceAtLeast(0.06f)),
                topLeft = Offset(w * (0.20f + 0.04f * liftFactor), h * 0.78f),
                size = androidx.compose.ui.geometry.Size(
                    w * (0.60f - 0.08f * liftFactor),
                    h * (0.15f - 0.03f * liftFactor)
                )
            )

            val transformed = CUBE_VERTICES.map { rotateVec(it, curRx, curRy, curRz) }
            val lightDir = normalize(Vec3(-0.38f, -0.65f, 0.88f))

            fun project(v: Vec3): Offset {
                val factor = cameraDist / (cameraDist - v.z)
                return Offset(
                    x = w * 0.5f + v.x * cubeScale * factor,
                    y = h * 0.48f + centerYOffset + v.y * cubeScale * factor
                )
            }

            // Painter's algorithm: draw visible faces back-to-front
            val visibleFaces = CUBE_FACES.mapNotNull { spec ->
                val v0 = transformed[spec.cornerIndices[0]]
                val v1 = transformed[spec.cornerIndices[1]]
                val v2 = transformed[spec.cornerIndices[2]]
                val v3 = transformed[spec.cornerIndices[3]]
                val normal = normalize(cross(sub(v1, v0), sub(v2, v0)))
                if (normal.z <= -0.02f) return@mapNotNull null // backface culled
                val avgZ = (v0.z + v1.z + v2.z + v3.z) / 4f
                Triple(spec, listOf(v0, v1, v2, v3), normal to avgZ)
            }.sortedBy { it.third.second }

            val baseFaceColor = Color(0xFFFFFEFA)
            val shadeColor = lerp(tokens.boardCellDark, Color(0xFFD5D9E4), 0.55f)
            val edgeColor = accentColor.copy(alpha = 0.65f)

            visibleFaces.forEach { (spec, verts, meta) ->
                val normal = meta.first
                val lightIntensity = dot(normal, lightDir).coerceIn(0f, 1f)
                val faceColor = lerp(shadeColor, baseFaceColor, 0.42f + 0.58f * lightIntensity)
                val pts = verts.map { project(it) }

                val path = Path().apply {
                    moveTo(pts[0].x, pts[0].y)
                    lineTo(pts[1].x, pts[1].y)
                    lineTo(pts[2].x, pts[2].y)
                    lineTo(pts[3].x, pts[3].y)
                    close()
                }
                drawPath(path = path, color = faceColor)
                drawPath(path = path, color = edgeColor, style = Stroke(width = 2.2f))

                // Draw pips transformed onto the 3D face plane
                val faceCenter = Vec3(
                    (verts[0].x + verts[2].x) * 0.5f,
                    (verts[0].y + verts[2].y) * 0.5f,
                    (verts[0].z + verts[2].z) * 0.5f
                )
                val uAxis = Vec3(
                    (verts[1].x - verts[0].x) * 0.5f,
                    (verts[1].y - verts[0].y) * 0.5f,
                    (verts[1].z - verts[0].z) * 0.5f
                )
                val vAxis = Vec3(
                    (verts[3].x - verts[0].x) * 0.5f,
                    (verts[3].y - verts[0].y) * 0.5f,
                    (verts[3].z - verts[0].z) * 0.5f
                )

                val pipBaseRadius = (minDim * 0.044f) * (0.65f + 0.35f * normal.z.coerceIn(0f, 1f))
                val pipColor = if (spec.faceNumber == 1) Color(0xFFE53946) else Color(0xFF23293A)
                pipOffsetsForFace(spec.faceNumber).forEach { (pu, pv) ->
                    val pip3D = Vec3(
                        faceCenter.x + uAxis.x * pu + vAxis.x * pv,
                        faceCenter.y + uAxis.y * pu + vAxis.y * pv,
                        faceCenter.z + uAxis.z * pu + vAxis.z * pv
                    )
                    val p2 = project(pip3D)
                    drawCircle(
                        color = pipColor.copy(alpha = 0.94f),
                        radius = pipBaseRadius,
                        center = p2
                    )
                }
            }
        }
    }
}
