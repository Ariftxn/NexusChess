package com.ariftxn.nexuschess.engine

import com.ariftxn.nexuschess.core.Board
import com.ariftxn.nexuschess.core.Move

/** Port 1:1 dari nexus-chess/engine/ordering.py. */
fun orderMoves(board: Board, moves: List<Move>, ttMove: Move? = null): List<Move> {
    if (moves.size <= 1) return moves
    return moves.sortedByDescending { move ->
        if (ttMove != null && move == ttMove) {
            10_000_000
        } else {
            val moving = board.squares[move.fromSq].uppercaseChar()
            val captured = board.squares[move.toSq]
            var score = 0
            val capturedValue = if (move.enPassant) 100 else pieceValue(captured)
            if (captured != '.' || move.enPassant) {
                score += 1_000_000 + capturedValue * 10 - pieceValue(moving)
            }
            if (move.promotion != null) {
                score += 800_000 + pieceValue(move.promotion)
            }
            if (move.castle) {
                score += 100
            }
            score
        }
    }
}
