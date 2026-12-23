package com.ariftxn.nexuschess.core

/**
 * Port 1:1 dari nexus-chess/core/move.py.
 * Index petak: 0..63, dengan a1 = 0 dan h8 = 63.
 */
data class Move(
    val fromSq: Int,
    val toSq: Int,
    val promotion: Char? = null,
    val enPassant: Boolean = false,
    val castle: Boolean = false
) {
    fun uci(): String {
        val base = squareName(fromSq) + squareName(toSq)
        return if (promotion != null) base + promotion.lowercaseChar() else base
    }
}

const val FILES = "abcdefgh"
const val PROMOTIONS = "qrbn"
const val START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

fun squareName(square: Int): String {
    require(square in 0..63) { "Invalid square index: $square" }
    val file = square % 8
    val rank = square / 8 + 1
    return "${FILES[file]}$rank"
}

fun parseSquare(name: String): Int {
    require(name.length == 2 && name[0] in FILES && name[1] in '1'..'8') {
        "Invalid square: $name"
    }
    return (name[1] - '1') * 8 + FILES.indexOf(name[0])
}

fun isWhitePiece(c: Char): Boolean = c in 'A'..'Z'
fun isBlackPiece(c: Char): Boolean = c in 'a'..'z'
fun pieceColor(c: Char): Char = when {
    c in 'A'..'Z' -> 'w'
    c in 'a'..'z' -> 'b'
    else -> '.'
}
