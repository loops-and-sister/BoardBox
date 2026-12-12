package com.example.ui.boards

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.engine.games.ChessColor
import com.example.engine.games.ChessPiece
import com.example.engine.games.ChessPieceType
import com.example.ui.theme.GameBoardVisualTokens

fun ChessPieceType.titleFa(): String = when (this) {
    ChessPieceType.KING -> "شاه"
    ChessPieceType.QUEEN -> "وزیر"
    ChessPieceType.ROOK -> "رخ"
    ChessPieceType.BISHOP -> "فیل"
    ChessPieceType.KNIGHT -> "اسب"
    ChessPieceType.PAWN -> "سرباز"
}

@Composable
fun ChessPieceArt(
    piece: ChessPiece,
    visualTokens: GameBoardVisualTokens,
    pieceStyleIndex: Int = 0,
    modifier: Modifier = Modifier
) {
    val fill = if (piece.color == ChessColor.WHITE) visualTokens.chessWhiteFill else visualTokens.chessBlackFill
    val stroke = when (pieceStyleIndex.coerceIn(0, 2)) {
        2 -> if (piece.color == ChessColor.WHITE) Color(0xFF9E6B1E) else Color(0xFFFFD56A)
        else -> if (piece.color == ChessColor.WHITE) visualTokens.chessWhiteStroke else visualTokens.chessBlackStroke
    }
    val highlight = when (pieceStyleIndex.coerceIn(0, 2)) {
        1 -> if (piece.color == ChessColor.WHITE) Color(0xFF4CA6FF).copy(alpha = 0.35f) else Color(0xFF60EFFF).copy(alpha = 0.32f)
        else -> if (piece.color == ChessColor.WHITE) Color.White else Color.White.copy(alpha = 0.24f)
    }
    val colorLabel = if (piece.color == ChessColor.WHITE) "سفید" else "سیاه"

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .semantics {
                contentDescription = "${piece.type.titleFa()} $colorLabel"
            }
    ) {
        val w = size.width
        val h = size.height
        val strokeW = (minOf(w, h) * if (pieceStyleIndex == 2) 0.064f else 0.055f).coerceIn(1.6f, 4.2f)

        // Soft drop shadow beneath piece
        drawOval(
            color = Color.Black.copy(alpha = 0.16f),
            topLeft = Offset(w * 0.20f, h * 0.84f),
            size = Size(w * 0.60f, h * 0.10f)
        )

        when (piece.type) {
            ChessPieceType.PAWN -> drawPawn(w, h, fill, stroke, highlight, strokeW)
            ChessPieceType.ROOK -> drawRook(w, h, fill, stroke, highlight, strokeW)
            ChessPieceType.BISHOP -> drawBishop(w, h, fill, stroke, highlight, strokeW)
            ChessPieceType.KNIGHT -> drawKnight(w, h, fill, stroke, highlight, strokeW)
            ChessPieceType.QUEEN -> drawQueen(w, h, fill, stroke, highlight, strokeW)
            ChessPieceType.KING -> drawKing(w, h, fill, stroke, highlight, strokeW)
        }
    }
}

private fun DrawScope.drawPedestal(
    w: Float,
    h: Float,
    fill: Color,
    stroke: Color,
    strokeW: Float,
    widthFraction: Float = 0.60f
) {
    val left = w * (0.5f - widthFraction * 0.5f)
    val pw = w * widthFraction
    drawRoundRect(
        color = fill,
        topLeft = Offset(left, h * 0.77f),
        size = Size(pw, h * 0.12f),
        cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
    )
    drawRoundRect(
        color = stroke,
        topLeft = Offset(left, h * 0.77f),
        size = Size(pw, h * 0.12f),
        cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
        style = Stroke(width = strokeW)
    )
}

private fun DrawScope.drawPawn(w: Float, h: Float, fill: Color, stroke: Color, highlight: Color, strokeW: Float) {
    val body = Path().apply {
        moveTo(w * 0.30f, h * 0.77f)
        quadraticTo(w * 0.38f, h * 0.58f, w * 0.42f, h * 0.44f)
        lineTo(w * 0.58f, h * 0.44f)
        quadraticTo(w * 0.62f, h * 0.58f, w * 0.70f, h * 0.77f)
        close()
    }
    drawPath(body, color = fill)
    drawPath(body, color = stroke, style = Stroke(width = strokeW, join = StrokeJoin.Round))

    // Collar
    drawRoundRect(
        color = fill,
        topLeft = Offset(w * 0.35f, h * 0.40f),
        size = Size(w * 0.30f, h * 0.07f),
        cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
    )
    drawRoundRect(
        color = stroke,
        topLeft = Offset(w * 0.35f, h * 0.40f),
        size = Size(w * 0.30f, h * 0.07f),
        cornerRadius = CornerRadius(w * 0.03f, w * 0.03f),
        style = Stroke(width = strokeW)
    )

    // Head orb
    drawCircle(color = fill, radius = w * 0.16f, center = Offset(w * 0.50f, h * 0.28f))
    drawCircle(color = stroke, radius = w * 0.16f, center = Offset(w * 0.50f, h * 0.28f), style = Stroke(width = strokeW))
    drawCircle(color = highlight, radius = w * 0.045f, center = Offset(w * 0.45f, h * 0.23f))

    drawPedestal(w, h, fill, stroke, strokeW, 0.56f)
}

private fun DrawScope.drawRook(w: Float, h: Float, fill: Color, stroke: Color, highlight: Color, strokeW: Float) {
    val tower = Path().apply {
        moveTo(w * 0.26f, h * 0.16f)
        lineTo(w * 0.36f, h * 0.16f)
        lineTo(w * 0.36f, h * 0.25f)
        lineTo(w * 0.45f, h * 0.25f)
        lineTo(w * 0.45f, h * 0.16f)
        lineTo(w * 0.55f, h * 0.16f)
        lineTo(w * 0.55f, h * 0.25f)
        lineTo(w * 0.64f, h * 0.25f)
        lineTo(w * 0.64f, h * 0.16f)
        lineTo(w * 0.74f, h * 0.16f)
        lineTo(w * 0.74f, h * 0.33f)
        lineTo(w * 0.66f, h * 0.38f)
        lineTo(w * 0.68f, h * 0.77f)
        lineTo(w * 0.32f, h * 0.77f)
        lineTo(w * 0.34f, h * 0.38f)
        lineTo(w * 0.26f, h * 0.33f)
        close()
    }
    drawPath(tower, color = fill)
    drawPath(tower, color = stroke, style = Stroke(width = strokeW, join = StrokeJoin.Round))
    drawLine(
        color = stroke.copy(alpha = 0.75f),
        start = Offset(w * 0.34f, h * 0.38f),
        end = Offset(w * 0.66f, h * 0.38f),
        strokeWidth = strokeW * 0.85f
    )
    drawLine(
        color = highlight,
        start = Offset(w * 0.40f, h * 0.46f),
        end = Offset(w * 0.39f, h * 0.70f),
        strokeWidth = strokeW * 0.9f,
        cap = StrokeCap.Round
    )
    drawPedestal(w, h, fill, stroke, strokeW, 0.62f)
}

private fun DrawScope.drawBishop(w: Float, h: Float, fill: Color, stroke: Color, highlight: Color, strokeW: Float) {
    // Miter body
    val body = Path().apply {
        moveTo(w * 0.50f, h * 0.17f)
        quadraticTo(w * 0.72f, h * 0.34f, w * 0.65f, h * 0.58f)
        lineTo(w * 0.70f, h * 0.77f)
        lineTo(w * 0.30f, h * 0.77f)
        lineTo(w * 0.35f, h * 0.58f)
        quadraticTo(w * 0.28f, h * 0.34f, w * 0.50f, h * 0.17f)
        close()
    }
    drawPath(body, color = fill)
    drawPath(body, color = stroke, style = Stroke(width = strokeW, join = StrokeJoin.Round))

    // Top finial orb
    drawCircle(color = fill, radius = w * 0.065f, center = Offset(w * 0.50f, h * 0.14f))
    drawCircle(color = stroke, radius = w * 0.065f, center = Offset(w * 0.50f, h * 0.14f), style = Stroke(width = strokeW * 0.85f))

    // Diagonal miter slit
    drawLine(
        color = stroke,
        start = Offset(w * 0.44f, h * 0.35f),
        end = Offset(w * 0.56f, h * 0.47f),
        strokeWidth = strokeW * 1.05f,
        cap = StrokeCap.Round
    )
    // Collar line
    drawLine(
        color = stroke,
        start = Offset(w * 0.36f, h * 0.58f),
        end = Offset(w * 0.64f, h * 0.58f),
        strokeWidth = strokeW * 0.85f,
        cap = StrokeCap.Round
    )
    drawCircle(color = highlight, radius = w * 0.04f, center = Offset(w * 0.42f, h * 0.31f))
    drawPedestal(w, h, fill, stroke, strokeW, 0.62f)
}

private fun DrawScope.drawKnight(w: Float, h: Float, fill: Color, stroke: Color, highlight: Color, strokeW: Float) {
    val horse = Path().apply {
        moveTo(w * 0.28f, h * 0.77f)
        quadraticTo(w * 0.30f, h * 0.56f, w * 0.37f, h * 0.44f)
        lineTo(w * 0.22f, h * 0.47f)
        quadraticTo(w * 0.18f, h * 0.38f, w * 0.30f, h * 0.26f)
        lineTo(w * 0.36f, h * 0.15f) // Ear front
        lineTo(w * 0.46f, h * 0.21f)
        quadraticTo(w * 0.68f, h * 0.21f, w * 0.74f, h * 0.46f)
        quadraticTo(w * 0.75f, h * 0.62f, w * 0.70f, h * 0.77f)
        close()
    }
    drawPath(horse, color = fill)
    drawPath(horse, color = stroke, style = Stroke(width = strokeW, join = StrokeJoin.Round))

    // Eye & muzzle detail
    drawCircle(color = stroke, radius = w * 0.032f, center = Offset(w * 0.37f, h * 0.30f))
    drawLine(
        color = highlight,
        start = Offset(w * 0.56f, h * 0.28f),
        end = Offset(w * 0.64f, h * 0.48f),
        strokeWidth = strokeW * 0.9f,
        cap = StrokeCap.Round
    )
    drawPedestal(w, h, fill, stroke, strokeW, 0.62f)
}

private fun DrawScope.drawQueen(w: Float, h: Float, fill: Color, stroke: Color, highlight: Color, strokeW: Float) {
    val crown = Path().apply {
        moveTo(w * 0.28f, h * 0.77f)
        lineTo(w * 0.20f, h * 0.30f)
        lineTo(w * 0.36f, h * 0.48f)
        lineTo(w * 0.36f, h * 0.22f)
        lineTo(w * 0.50f, h * 0.45f)
        lineTo(w * 0.64f, h * 0.22f)
        lineTo(w * 0.64f, h * 0.48f)
        lineTo(w * 0.80f, h * 0.30f)
        lineTo(w * 0.72f, h * 0.77f)
        close()
    }
    drawPath(crown, color = fill)
    drawPath(crown, color = stroke, style = Stroke(width = strokeW, join = StrokeJoin.Round))

    // Crown jewels
    val tips = listOf(
        Offset(w * 0.20f, h * 0.27f),
        Offset(w * 0.36f, h * 0.20f),
        Offset(w * 0.50f, h * 0.18f),
        Offset(w * 0.64f, h * 0.20f),
        Offset(w * 0.80f, h * 0.27f)
    )
    tips.forEach { tip ->
        drawCircle(color = fill, radius = w * 0.048f, center = tip)
        drawCircle(color = stroke, radius = w * 0.048f, center = tip, style = Stroke(width = strokeW * 0.8f))
    }
    drawLine(
        color = stroke,
        start = Offset(w * 0.32f, h * 0.65f),
        end = Offset(w * 0.68f, h * 0.65f),
        strokeWidth = strokeW * 0.8f
    )
    drawCircle(color = highlight, radius = w * 0.04f, center = Offset(w * 0.50f, h * 0.56f))
    drawPedestal(w, h, fill, stroke, strokeW, 0.64f)
}

private fun DrawScope.drawKing(w: Float, h: Float, fill: Color, stroke: Color, highlight: Color, strokeW: Float) {
    // Top royal cross
    drawLine(
        color = stroke,
        start = Offset(w * 0.50f, h * 0.10f),
        end = Offset(w * 0.50f, h * 0.26f),
        strokeWidth = strokeW * 1.4f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = stroke,
        start = Offset(w * 0.41f, h * 0.16f),
        end = Offset(w * 0.59f, h * 0.16f),
        strokeWidth = strokeW * 1.4f,
        cap = StrokeCap.Round
    )

    // Crown lobes & body
    val body = Path().apply {
        moveTo(w * 0.29f, h * 0.77f)
        lineTo(w * 0.22f, h * 0.42f)
        quadraticTo(w * 0.22f, h * 0.26f, w * 0.42f, h * 0.30f)
        lineTo(w * 0.50f, h * 0.24f)
        lineTo(w * 0.58f, h * 0.30f)
        quadraticTo(w * 0.78f, h * 0.26f, w * 0.78f, h * 0.42f)
        lineTo(w * 0.71f, h * 0.77f)
        close()
    }
    drawPath(body, color = fill)
    drawPath(body, color = stroke, style = Stroke(width = strokeW, join = StrokeJoin.Round))

    drawLine(
        color = stroke,
        start = Offset(w * 0.50f, h * 0.28f),
        end = Offset(w * 0.50f, h * 0.62f),
        strokeWidth = strokeW * 0.85f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = stroke,
        start = Offset(w * 0.32f, h * 0.64f),
        end = Offset(w * 0.68f, h * 0.64f),
        strokeWidth = strokeW * 0.9f
    )
    drawCircle(color = highlight, radius = w * 0.042f, center = Offset(w * 0.37f, h * 0.39f))
    drawPedestal(w, h, fill, stroke, strokeW, 0.66f)
}
