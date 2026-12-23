package com.ariftxn.nexuschess.engine

import com.ariftxn.nexuschess.core.Board

/** Port 1:1 dari nexus-chess/engine/quiescence.py. */
const val MAX_QPLY = 12
const val MATE_SCORE = 100_000
const val INF = 1_000_000

fun quiescence(
    board: Board,
    alphaInit: Int,
    beta: Int,
    ply: Int = 0,
    onNode: () -> Unit = {}
): Int {
    onNode()
    if (ply >= MAX_QPLY) {
        return evaluate(board)
    }
    var alpha = alphaInit
    val inCheck = board.inCheck()
    val standPat = evaluate(board)
    if (!inCheck) {
        if (standPat >= beta) return beta
        if (standPat > alpha) alpha = standPat
    }

    var moves = board.legalMoves()
    if (moves.isEmpty()) {
        return if (inCheck) -MATE_SCORE + ply else 0
    }

    if (!inCheck) {
        moves = moves.filter { m ->
            board.squares[m.toSq] != '.' || m.enPassant || m.promotion != null
        }
    }

    for (move in orderMoves(board, moves)) {
        val score = -quiescence(board.makeMove(move), -beta, -alpha, ply + 1, onNode)
        if (score >= beta) return beta
        if (score > alpha) alpha = score
    }
    return alpha
}
