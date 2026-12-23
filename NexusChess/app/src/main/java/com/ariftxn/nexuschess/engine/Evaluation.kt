package com.ariftxn.nexuschess.engine

import com.ariftxn.nexuschess.core.Board
import com.ariftxn.nexuschess.core.isWhitePiece
import kotlin.math.abs

/**
 * Port 1:1 dari nexus-chess/engine/evaluation.py.
 * Mengembalikan skor dari perspektif pihak yang sedang jalan (side-to-move).
 */
fun pieceValue(kind: Char): Int = when (kind.uppercaseChar()) {
    'P' -> 100
    'N' -> 320
    'B' -> 335
    'R' -> 500
    'Q' -> 900
    else -> 0
}

fun evaluate(board: Board): Int {
    var scoreWhite = 0
    for (square in 0 until 64) {
        val piece = board.squares[square]
        if (piece == '.') continue
        val kind = piece.uppercaseChar()
        var value = pieceValue(kind)
        val fileIdx = square % 8
        val rank = square / 8
        val centerDistance = abs(3.5 - fileIdx) + abs(3.5 - rank)
        var centerBonus = ((7.0 - centerDistance) * if (kind == 'N' || kind == 'B' || kind == 'Q') 2.0 else 1.0).toInt()
        when (kind) {
            'P' -> {
                val advance = if (isWhitePiece(piece)) rank else 7 - rank
                value += advance * 7
            }
            'N', 'B' -> {
                value += centerBonus
            }
            'Q' -> {
                value += centerBonus / 2
            }
            'K' -> {
                centerBonus = if (board.fullmoveNumber < 20) {
                    -((7.0 - centerDistance) * 2.0).toInt()
                } else {
                    ((7.0 - centerDistance) * 2.0).toInt()
                }
            }
        }
        // Mempertahankan formula persis seperti evaluation.py v0.2.0
        val signed = value + centerBonus
        scoreWhite += if (isWhitePiece(piece)) signed else -signed
    }
    return if (board.turn == 'w') scoreWhite else -scoreWhite
}
