package com.ariftxn.nexuschess.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariftxn.nexuschess.R
import com.ariftxn.nexuschess.core.Board
import com.ariftxn.nexuschess.core.FILES
import com.ariftxn.nexuschess.core.Move
import com.ariftxn.nexuschess.engine.CandidateMove
import com.ariftxn.nexuschess.ui.theme.ArrowPrimaryCyan
import com.ariftxn.nexuschess.ui.theme.ArrowSecondaryGold
import com.ariftxn.nexuschess.ui.theme.ArrowTertiaryRed
import com.ariftxn.nexuschess.ui.theme.BoardDark
import com.ariftxn.nexuschess.ui.theme.BoardLastMove
import com.ariftxn.nexuschess.ui.theme.BoardLight
import com.ariftxn.nexuschess.ui.theme.BoardSelected
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private fun pieceDrawable(ch: Char): Int? = when (ch) {
    'P' -> R.drawable.ic_piece_wp
    'N' -> R.drawable.ic_piece_wn
    'B' -> R.drawable.ic_piece_wb
    'R' -> R.drawable.ic_piece_wr
    'Q' -> R.drawable.ic_piece_wq
    'K' -> R.drawable.ic_piece_wk
    'p' -> R.drawable.ic_piece_bp
    'n' -> R.drawable.ic_piece_bn
    'b' -> R.drawable.ic_piece_bb
    'r' -> R.drawable.ic_piece_br
    'q' -> R.drawable.ic_piece_bq
    'k' -> R.drawable.ic_piece_bk
    else -> null
}

private data class ArrowPalette(val fill: Color, val border: Color)

private fun arrowPaletteForRank(rankIdx: Int): ArrowPalette = when (rankIdx) {
    0 -> ArrowPalette(ArrowPrimaryCyan, Color(0xFF062C42))
    1 -> ArrowPalette(ArrowSecondaryGold, Color(0xFF423104))
    else -> ArrowPalette(ArrowTertiaryRed, Color(0xFF4B120C))
}

@Composable
fun ChessBoardView(
    board: Board,
    flipped: Boolean,
    lastMove: Move?,
    selectedSquare: Int?,
    legalTargets: Set<Int>,
    candidates: List<CandidateMove>,
    showArrows: Boolean,
    onSquareTap: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(8.dp))
    ) {
        val sqDp = maxWidth / 8f

        // 1. Papan + highlight + titik langkah legal + koordinat
        Canvas(modifier = Modifier.fillMaxSize()) {
            val sqPx = size.width / 8f
            val coordStyleLight = TextStyle(
                color = BoardDark,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
            val coordStyleDark = TextStyle(
                color = BoardLight,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )

            for (row in 0 until 8) {
                for (col in 0 until 8) {
                    val rank = if (flipped) row else 7 - row
                    val file = if (flipped) 7 - col else col
                    val sq = rank * 8 + file
                    val isLight = (file + rank) % 2 == 1
                    val topLeft = Offset(col * sqPx, row * sqPx)

                    drawRect(
                        color = if (isLight) BoardLight else BoardDark,
                        topLeft = topLeft,
                        size = Size(sqPx, sqPx)
                    )
                    if (lastMove != null && (sq == lastMove.fromSq || sq == lastMove.toSq)) {
                        drawRect(color = BoardLastMove, topLeft = topLeft, size = Size(sqPx, sqPx))
                    }
                    if (sq == selectedSquare) {
                        drawRect(color = BoardSelected, topLeft = topLeft, size = Size(sqPx, sqPx))
                    }

                    // Koordinat rank di kolom kiri
                    if (col == 0) {
                        drawText(
                            textMeasurer = textMeasurer,
                            text = "${rank + 1}",
                            topLeft = Offset(topLeft.x + 3f, topLeft.y + 1f),
                            style = if (isLight) coordStyleLight else coordStyleDark
                        )
                    }
                    // Koordinat file di baris bawah
                    if (row == 7) {
                        val fileText = "${FILES[file]}"
                        val res = textMeasurer.measure(
                            fileText,
                            style = if (isLight) coordStyleLight else coordStyleDark
                        )
                        drawText(
                            textLayoutResult = res,
                            topLeft = Offset(
                                topLeft.x + sqPx - res.size.width - 3f,
                                topLeft.y + sqPx - res.size.height - 1f
                            )
                        )
                    }
                }
            }

            // Indikator skak pada raja
            if (board.inCheck()) {
                val kingSq = board.kingSquare(board.turn)
                val kf = kingSq % 8
                val kr = kingSq / 8
                val col = if (flipped) 7 - kf else kf
                val row = if (flipped) kr else 7 - kr
                drawCircle(
                    color = Color(0x88EF4444),
                    radius = sqPx * 0.48f,
                    center = Offset((col + 0.5f) * sqPx, (row + 0.5f) * sqPx)
                )
            }

            // Titik / ring langkah legal
            for (target in legalTargets) {
                val tf = target % 8
                val tr = target / 8
                val col = if (flipped) 7 - tf else tf
                val row = if (flipped) tr else 7 - tr
                val center = Offset((col + 0.5f) * sqPx, (row + 0.5f) * sqPx)
                if (board.squares[target] == '.') {
                    drawCircle(
                        color = Color(0x4A000000),
                        radius = sqPx * 0.16f,
                        center = center
                    )
                } else {
                    drawCircle(
                        color = Color(0x55000000),
                        radius = sqPx * 0.43f,
                        center = center,
                        style = Stroke(width = sqPx * 0.08f)
                    )
                }
            }
        }

        // 2. Bidak catur + hit-area tap per petak
        for (row in 0 until 8) {
            for (col in 0 until 8) {
                val rank = if (flipped) row else 7 - row
                val file = if (flipped) 7 - col else col
                val sq = rank * 8 + file
                val piece = board.squares[sq]
                val drawableId = pieceDrawable(piece)
                val interaction = remember(sq) { MutableInteractionSource() }

                Box(
                    modifier = Modifier
                        .offset(x = sqDp * col, y = sqDp * row)
                        .size(sqDp)
                        .clickable(
                            interactionSource = interaction,
                            indication = null
                        ) { onSquareTap(sq) }
                ) {
                    if (drawableId != null) {
                        Image(
                            painter = painterResource(drawableId),
                            contentDescription = piece.toString(),
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(1.dp)
                        )
                    }
                }
            }
        }

        // 3. Layer panah Multi-PV + badge persentase (gaya panah berwarna)
        if (showArrows && candidates.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val sqPx = size.width / 8f
                // Gambar dari ranking terendah dulu supaya panah #1 selalu paling atas
                for (i in candidates.indices.reversed()) {
                    val cand = candidates[i]
                    val palette = arrowPaletteForRank(i)
                    val fromCenter = squareCenter(cand.move.fromSq, flipped, sqPx)
                    val toCenter = squareCenter(cand.move.toSq, flipped, sqPx)
                    drawEngineArrow(
                        start = fromCenter,
                        end = toCenter,
                        sqPx = sqPx,
                        palette = palette,
                        pct = cand.probabilityPct,
                        textMeasurer = textMeasurer
                    )
                }
            }
        }
    }
}

private fun squareCenter(sq: Int, flipped: Boolean, sqPx: Float): Offset {
    val file = sq % 8
    val rank = sq / 8
    val col = if (flipped) 7 - file else file
    val row = if (flipped) rank else 7 - rank
    return Offset((col + 0.5f) * sqPx, (row + 0.5f) * sqPx)
}

private fun DrawScope.drawEngineArrow(
    start: Offset,
    end: Offset,
    sqPx: Float,
    palette: ArrowPalette,
    pct: Int,
    textMeasurer: TextMeasurer
) {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val dist = kotlin.math.hypot(dx, dy)
    if (dist < 1f) return

    val angle = atan2(dy, dx)
    val ux = cos(angle)
    val uy = sin(angle)
    val px = -uy
    val py = ux

    val headLen = sqPx * 0.34f
    val headHalfWidth = sqPx * 0.21f
    val shaftHalfWidth = sqPx * 0.08f
    val tipPullback = sqPx * 0.07f
    val tailOffset = sqPx * 0.14f

    val s = Offset(start.x + ux * tailOffset, start.y + uy * tailOffset)
    val tip = Offset(end.x - ux * tipPullback, end.y - uy * tipPullback)
    val neck = Offset(tip.x - ux * headLen, tip.y - uy * headLen)

    val arrowPath = Path().apply {
        moveTo(s.x + px * shaftHalfWidth, s.y + py * shaftHalfWidth)
        lineTo(neck.x + px * shaftHalfWidth, neck.y + py * shaftHalfWidth)
        lineTo(neck.x + px * headHalfWidth, neck.y + py * headHalfWidth)
        lineTo(tip.x, tip.y)
        lineTo(neck.x - px * headHalfWidth, neck.y - py * headHalfWidth)
        lineTo(neck.x - px * shaftHalfWidth, neck.y - py * shaftHalfWidth)
        lineTo(s.x - px * shaftHalfWidth, s.y - py * shaftHalfWidth)
        close()
    }

    drawPath(arrowPath, color = palette.fill.copy(alpha = 0.90f))
    drawPath(
        arrowPath,
        color = palette.border.copy(alpha = 0.92f),
        style = Stroke(width = sqPx * 0.042f, cap = StrokeCap.Round)
    )

    // Badge persentase di atas kotak tujuan
    val badgeText = "$pct%"
    val badgeStyle = TextStyle(
        color = palette.fill,
        fontSize = (sqPx * 0.20f).coerceIn(10f, 15f).sp,
        fontWeight = FontWeight.ExtraBold
    )
    val layout = textMeasurer.measure(badgeText, style = badgeStyle)
    val padX = 8f
    val padY = 3f
    val bw = layout.size.width + padX * 2f
    val bh = layout.size.height + padY * 2f
    val bx = (end.x - bw / 2f).coerceIn(4f, size.width - bw - 4f)
    val by = (end.y - sqPx * 0.56f - bh / 2f).let { candidateY ->
        if (candidateY < 4f) end.y + sqPx * 0.26f else candidateY
    }.coerceIn(4f, size.height - bh - 4f)

    drawRoundRect(
        color = Color(0xE8161C24),
        topLeft = Offset(bx, by),
        size = Size(bw, bh),
        cornerRadius = CornerRadius(6f, 6f)
    )
    drawRoundRect(
        color = palette.fill.copy(alpha = 0.85f),
        topLeft = Offset(bx, by),
        size = Size(bw, bh),
        cornerRadius = CornerRadius(6f, 6f),
        style = Stroke(width = 1.6f)
    )
    drawText(
        textLayoutResult = layout,
        topLeft = Offset(bx + padX, by + padY)
    )
}
