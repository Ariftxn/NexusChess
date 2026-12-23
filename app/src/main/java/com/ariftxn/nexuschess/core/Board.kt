package com.ariftxn.nexuschess.core

import kotlin.math.abs

/**
 * Port 1:1 dari nexus-chess/core/board.py dengan tambahan parseSanMove()
 * untuk mendukung import PGN / arsip publik Chess.com.
 */
class Board(
    val squares: CharArray,
    val turn: Char = 'w',
    val castling: String = "KQkq",
    val epSquare: Int = -1,
    val halfmoveClock: Int = 0,
    val fullmoveNumber: Int = 1
) {
    companion object {
        private val KNIGHT_OFFSETS = arrayOf(
            intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(2, -1), intArrayOf(1, -2),
            intArrayOf(-1, -2), intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, 2)
        )
        private val ROOK_DIRS = arrayOf(
            intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1)
        )
        private val BISHOP_DIRS = arrayOf(
            intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1)
        )
        private const val VALID_PIECES = "prnbqkPRNBQK"

        fun start(): Board = fromFen(START_FEN)

        fun fromFen(fen: String): Board {
            val fields = fen.trim().split(Regex("\\s+"))
            require(fields.size == 6) { "FEN must contain exactly six fields." }
            val placement = fields[0]
            val turnStr = fields[1]
            val castlingStr = fields[2]
            val epStr = fields[3]
            val halfStr = fields[4]
            val fullStr = fields[5]
            require(turnStr == "w" || turnStr == "b") { "Invalid FEN active color." }
            if (castlingStr != "-") {
                require(castlingStr.all { it in "KQkq" } && castlingStr.toSet().size == castlingStr.length) {
                    "Invalid FEN castling field."
                }
            }
            if (epStr != "-") {
                require(epStr.length == 2 && epStr[0] in FILES && (epStr[1] == '3' || epStr[1] == '6')) {
                    "Invalid FEN en-passant square."
                }
            }
            val half = halfStr.toIntOrNull() ?: throw IllegalArgumentException("Invalid halfmove clock.")
            val full = fullStr.toIntOrNull() ?: throw IllegalArgumentException("Invalid fullmove number.")
            require(half >= 0 && full >= 1) { "Invalid FEN move counters." }

            val ranks = placement.split("/")
            require(ranks.size == 8) { "FEN piece placement must have eight ranks." }
            val squares = CharArray(64) { '.' }
            for (fenRank in 0 until 8) {
                val row = ranks[fenRank]
                var fileIdx = 0
                for (ch in row) {
                    if (ch in '1'..'8') {
                        fileIdx += (ch - '0')
                    } else if (ch in VALID_PIECES) {
                        require(fileIdx < 8) { "Too many squares in FEN rank." }
                        val rankIdx = 7 - fenRank
                        squares[rankIdx * 8 + fileIdx] = ch
                        fileIdx++
                    } else {
                        throw IllegalArgumentException("Invalid FEN piece: $ch")
                    }
                    require(fileIdx <= 8) { "Too many squares in FEN rank." }
                }
                require(fileIdx == 8) { "Each FEN rank must describe eight squares." }
            }

            require(squares.count { it == 'K' } == 1 && squares.count { it == 'k' } == 1) {
                "Position must contain exactly one king of each color."
            }
            val ep = if (epStr == "-") -1 else parseSquare(epStr)
            val castling = if (castlingStr == "-") "" else castlingStr
            return Board(squares, turnStr[0], castling, ep, half, full)
        }
    }

    fun copy(): Board = Board(squares.copyOf(), turn, castling, epSquare, halfmoveClock, fullmoveNumber)

    fun toFen(): String {
        val sb = StringBuilder(80)
        for (rank in 7 downTo 0) {
            var empty = 0
            for (fileIdx in 0 until 8) {
                val piece = squares[rank * 8 + fileIdx]
                if (piece == '.') {
                    empty++
                } else {
                    if (empty > 0) {
                        sb.append(empty)
                        empty = 0
                    }
                    sb.append(piece)
                }
            }
            if (empty > 0) sb.append(empty)
            if (rank > 0) sb.append('/')
        }
        sb.append(' ').append(turn)
        sb.append(' ').append(castling.ifEmpty { "-" })
        sb.append(' ').append(if (epSquare >= 0) squareName(epSquare) else "-")
        sb.append(' ').append(halfmoveClock)
        sb.append(' ').append(fullmoveNumber)
        return sb.toString()
    }

    /** Key posisi tanpa halfmove/fullmove (sesuai TranspositionTable.key di Python). */
    fun positionKey(): String {
        val sb = StringBuilder(72)
        for (rank in 7 downTo 0) {
            var empty = 0
            for (fileIdx in 0 until 8) {
                val piece = squares[rank * 8 + fileIdx]
                if (piece == '.') {
                    empty++
                } else {
                    if (empty > 0) {
                        sb.append(empty)
                        empty = 0
                    }
                    sb.append(piece)
                }
            }
            if (empty > 0) sb.append(empty)
            if (rank > 0) sb.append('/')
        }
        sb.append(' ').append(turn)
        sb.append(' ').append(castling.ifEmpty { "-" })
        sb.append(' ').append(if (epSquare >= 0) squareName(epSquare) else "-")
        return sb.toString()
    }

    fun kingSquare(color: Char): Int {
        val king = if (color == 'w') 'K' else 'k'
        for (i in 0 until 64) {
            if (squares[i] == king) return i
        }
        error("Missing $color king.")
    }

    fun isAttacked(target: Int, byColor: Char): Boolean {
        val tf = target % 8
        val tr = target / 8
        val byWhite = byColor == 'w'

        val pawn = if (byWhite) 'P' else 'p'
        val pawnSrcRank = tr - if (byWhite) 1 else -1
        if (pawnSrcRank in 0..7) {
            if (tf - 1 >= 0 && squares[pawnSrcRank * 8 + (tf - 1)] == pawn) return true
            if (tf + 1 < 8 && squares[pawnSrcRank * 8 + (tf + 1)] == pawn) return true
        }

        val knight = if (byWhite) 'N' else 'n'
        for (d in KNIGHT_OFFSETS) {
            val f = tf + d[0]
            val r = tr + d[1]
            if (f in 0..7 && r in 0..7 && squares[r * 8 + f] == knight) return true
        }

        val king = if (byWhite) 'K' else 'k'
        for (df in -1..1) {
            for (dr in -1..1) {
                if (df == 0 && dr == 0) continue
                val f = tf + df
                val r = tr + dr
                if (f in 0..7 && r in 0..7 && squares[r * 8 + f] == king) return true
            }
        }

        val rook = if (byWhite) 'R' else 'r'
        val queen = if (byWhite) 'Q' else 'q'
        for (d in ROOK_DIRS) {
            var f = tf + d[0]
            var r = tr + d[1]
            while (f in 0..7 && r in 0..7) {
                val p = squares[r * 8 + f]
                if (p != '.') {
                    if (p == rook || p == queen) return true
                    break
                }
                f += d[0]
                r += d[1]
            }
        }

        val bishop = if (byWhite) 'B' else 'b'
        for (d in BISHOP_DIRS) {
            var f = tf + d[0]
            var r = tr + d[1]
            while (f in 0..7 && r in 0..7) {
                val p = squares[r * 8 + f]
                if (p != '.') {
                    if (p == bishop || p == queen) return true
                    break
                }
                f += d[0]
                r += d[1]
            }
        }
        return false
    }

    fun inCheck(color: Char = turn): Boolean {
        val enemy = if (color == 'w') 'b' else 'w'
        return isAttacked(kingSquare(color), enemy)
    }

    fun pseudoLegalMoves(): List<Move> {
        val moves = ArrayList<Move>(40)
        val color = turn
        val white = color == 'w'
        val forward = if (white) 1 else -1
        val startRank = if (white) 1 else 6
        val promoRank = if (white) 7 else 0

        fun addMove(origin: Int, kind: Char, toSq: Int, ep: Boolean = false, castle: Boolean = false) {
            val targetPiece = squares[toSq]
            if (targetPiece != '.' && isWhitePiece(targetPiece) == white) return
            if (targetPiece == 'K' || targetPiece == 'k') return
            if (kind == 'P' && toSq / 8 == promoRank) {
                for (promo in PROMOTIONS) {
                    moves.add(Move(origin, toSq, promo, ep, castle))
                }
            } else {
                moves.add(Move(origin, toSq, null, ep, castle))
            }
        }

        for (origin in 0 until 64) {
            val piece = squares[origin]
            if (piece == '.' || isWhitePiece(piece) != white) continue
            val kind = piece.uppercaseChar()
            val fileIdx = origin % 8
            val rank = origin / 8

            when (kind) {
                'P' -> {
                    val oneRank = rank + forward
                    if (oneRank in 0..7) {
                        val one = oneRank * 8 + fileIdx
                        if (squares[one] == '.') {
                            addMove(origin, kind, one)
                            val twoRank = rank + 2 * forward
                            if (rank == startRank && twoRank in 0..7) {
                                val two = twoRank * 8 + fileIdx
                                if (squares[two] == '.') addMove(origin, kind, two)
                            }
                        }
                        for (df in intArrayOf(-1, 1)) {
                            val f = fileIdx + df
                            if (f !in 0..7) continue
                            val target = oneRank * 8 + f
                            val victim = squares[target]
                            if (victim != '.' && isWhitePiece(victim) != white) {
                                addMove(origin, kind, target)
                            } else if (target == epSquare) {
                                addMove(origin, kind, target, ep = true)
                            }
                        }
                    }
                }
                'N' -> {
                    for (d in KNIGHT_OFFSETS) {
                        val f = fileIdx + d[0]
                        val r = rank + d[1]
                        if (f in 0..7 && r in 0..7) addMove(origin, kind, r * 8 + f)
                    }
                }
                'K' -> {
                    for (df in -1..1) {
                        for (dr in -1..1) {
                            if (df == 0 && dr == 0) continue
                            val f = fileIdx + df
                            val r = rank + dr
                            if (f in 0..7 && r in 0..7) addMove(origin, kind, r * 8 + f)
                        }
                    }
                    addCastles(moves, origin, color)
                }
                'B' -> {
                    for (d in BISHOP_DIRS) slideMoves(moves, origin, kind, fileIdx, rank, d[0], d[1], white)
                }
                'R' -> {
                    for (d in ROOK_DIRS) slideMoves(moves, origin, kind, fileIdx, rank, d[0], d[1], white)
                }
                'Q' -> {
                    for (d in BISHOP_DIRS) slideMoves(moves, origin, kind, fileIdx, rank, d[0], d[1], white)
                    for (d in ROOK_DIRS) slideMoves(moves, origin, kind, fileIdx, rank, d[0], d[1], white)
                }
            }
        }
        return moves
    }

    private fun slideMoves(
        moves: MutableList<Move>,
        origin: Int,
        kind: Char,
        fileIdx: Int,
        rank: Int,
        df: Int,
        dr: Int,
        white: Boolean
    ) {
        var f = fileIdx + df
        var r = rank + dr
        while (f in 0..7 && r in 0..7) {
            val target = r * 8 + f
            val tp = squares[target]
            if (tp == '.') {
                moves.add(Move(origin, target))
            } else {
                if (isWhitePiece(tp) != white && tp != 'K' && tp != 'k') {
                    moves.add(Move(origin, target))
                }
                break
            }
            f += df
            r += dr
        }
    }

    private fun addCastles(moves: MutableList<Move>, origin: Int, color: Char) {
        val enemy = if (color == 'w') 'b' else 'w'
        val home = if (color == 'w') 4 else 60
        if (origin != home || inCheck(color)) return
        val kingSide = if (color == 'w') 'K' else 'k'
        val queenSide = if (color == 'w') 'Q' else 'q'
        val rook = if (color == 'w') 'R' else 'r'
        if (kingSide in castling) {
            if (squares[home + 1] == '.' && squares[home + 2] == '.' &&
                squares[home + 3] == rook &&
                !isAttacked(home + 1, enemy) && !isAttacked(home + 2, enemy)
            ) {
                moves.add(Move(home, home + 2, castle = true))
            }
        }
        if (queenSide in castling) {
            if (squares[home - 1] == '.' && squares[home - 2] == '.' &&
                squares[home - 3] == '.' && squares[home - 4] == rook &&
                !isAttacked(home - 1, enemy) && !isAttacked(home - 2, enemy)
            ) {
                moves.add(Move(home, home - 2, castle = true))
            }
        }
    }

    fun makeMove(move: Move): Board {
        val next = squares.copyOf()
        val piece = next[move.fromSq]
        val captured = next[move.toSq]
        next[move.fromSq] = '.'
        next[move.toSq] = if (move.promotion != null) {
            if (turn == 'w') move.promotion.uppercaseChar() else move.promotion.lowercaseChar()
        } else {
            piece
        }
        if (move.enPassant) {
            val capturedSq = if (turn == 'w') move.toSq - 8 else move.toSq + 8
            next[capturedSq] = '.'
        }
        if (move.castle) {
            val (rookFrom, rookTo) = if (move.toSq > move.fromSq) {
                (move.fromSq + 3) to (move.fromSq + 1)
            } else {
                (move.fromSq - 4) to (move.fromSq - 1)
            }
            next[rookTo] = next[rookFrom]
            next[rookFrom] = '.'
        }

        val rights = castling.toSet().toMutableSet()
        if (piece == 'K') { rights.remove('K'); rights.remove('Q') }
        if (piece == 'k') { rights.remove('k'); rights.remove('q') }
        fun dropRookRight(sq: Int) {
            when (sq) {
                0 -> rights.remove('Q')
                7 -> rights.remove('K')
                56 -> rights.remove('q')
                63 -> rights.remove('k')
            }
        }
        if (piece.uppercaseChar() == 'R') dropRookRight(move.fromSq)
        if (captured.uppercaseChar() == 'R') dropRookRight(move.toSq)
        val newCastling = buildString {
            for (c in "KQkq") if (c in rights) append(c)
        }

        val newEp = if (piece.uppercaseChar() == 'P' && abs(move.toSq - move.fromSq) == 16) {
            (move.fromSq + move.toSq) / 2
        } else -1
        val newHalf = if (piece.uppercaseChar() == 'P' || captured != '.' || move.enPassant) {
            0
        } else {
            halfmoveClock + 1
        }
        val newFull = fullmoveNumber + if (turn == 'b') 1 else 0
        val newTurn = if (turn == 'w') 'b' else 'w'
        return Board(next, newTurn, newCastling, newEp, newHalf, newFull)
    }

    fun legalMoves(): List<Move> {
        val mover = turn
        val pseudo = pseudoLegalMoves()
        val legal = ArrayList<Move>(pseudo.size)
        for (m in pseudo) {
            val child = makeMove(m)
            if (!child.inCheck(mover)) legal.add(m)
        }
        return legal
    }

    fun parseUciMove(text: String): Move {
        val norm = text.trim().lowercase()
        return legalMoves().firstOrNull { it.uci() == norm }
            ?: throw IllegalArgumentException("Illegal move: $norm")
    }

    fun parseSanMove(rawSan: String): Move {
        var s = rawSan.trim().replace("+", "").replace("#", "")
            .replace("!", "").replace("?", "")
        val legal = legalMoves()
        if (s == "O-O" || s == "0-0") {
            return legal.firstOrNull { it.castle && it.toSq > it.fromSq }
                ?: throw IllegalArgumentException("Illegal castle: $rawSan")
        }
        if (s == "O-O-O" || s == "0-0-0") {
            return legal.firstOrNull { it.castle && it.toSq < it.fromSq }
                ?: throw IllegalArgumentException("Illegal castle: $rawSan")
        }

        var promo: Char? = null
        val eqIdx = s.indexOf('=')
        if (eqIdx >= 0 && eqIdx + 1 < s.length) {
            promo = s[eqIdx + 1].lowercaseChar()
            s = s.substring(0, eqIdx)
        }
        s = s.replace("x", "")
        require(s.length >= 2) { "Invalid SAN: $rawSan" }

        val targetStr = s.substring(s.length - 2)
        val toSq = parseSquare(targetStr)
        val head = s.substring(0, s.length - 2)

        val pieceKind: Char
        val disambig: String
        if (head.isNotEmpty() && head[0] in "NBRQK") {
            pieceKind = head[0]
            disambig = head.substring(1)
        } else {
            pieceKind = 'P'
            disambig = head
        }

        val reqFile = disambig.firstOrNull { it in FILES }?.let { FILES.indexOf(it) }
        val reqRank = disambig.firstOrNull { it in '1'..'8' }?.let { it - '1' }

        val matches = legal.filter { m ->
            val p = squares[m.fromSq].uppercaseChar()
            p == pieceKind &&
                m.toSq == toSq &&
                m.promotion == promo &&
                (reqFile == null || m.fromSq % 8 == reqFile) &&
                (reqRank == null || m.fromSq / 8 == reqRank)
        }
        if (matches.size == 1) return matches[0]
        if (matches.isEmpty()) throw IllegalArgumentException("No legal move matches SAN '$rawSan' in ${toFen()}")
        throw IllegalArgumentException("Ambiguous SAN '$rawSan'")
    }

    fun toSan(move: Move): String {
        if (move.castle) {
            val base = if (move.toSq > move.fromSq) "O-O" else "O-O-O"
            return base + checkSuffix(move)
        }
        val piece = squares[move.fromSq].uppercaseChar()
        val isCapture = squares[move.toSq] != '.' || move.enPassant
        val sb = StringBuilder()
        if (piece == 'P') {
            if (isCapture) sb.append(FILES[move.fromSq % 8]).append('x')
        } else {
            sb.append(piece)
            val others = legalMoves().filter {
                it != move && it.toSq == move.toSq && squares[it.fromSq].uppercaseChar() == piece
            }
            if (others.isNotEmpty()) {
                val sameFile = others.any { it.fromSq % 8 == move.fromSq % 8 }
                val sameRank = others.any { it.fromSq / 8 == move.fromSq / 8 }
                if (!sameFile) {
                    sb.append(FILES[move.fromSq % 8])
                } else if (!sameRank) {
                    sb.append((move.fromSq / 8) + 1)
                } else {
                    sb.append(FILES[move.fromSq % 8]).append((move.fromSq / 8) + 1)
                }
            }
            if (isCapture) sb.append('x')
        }
        sb.append(squareName(move.toSq))
        if (move.promotion != null) sb.append('=').append(move.promotion.uppercaseChar())
        sb.append(checkSuffix(move))
        return sb.toString()
    }

    private fun checkSuffix(move: Move): String {
        val next = makeMove(move)
        return if (next.inCheck()) {
            if (next.legalMoves().isEmpty()) "#" else "+"
        } else ""
    }
}

fun perft(board: Board, depth: Int): Long {
    require(depth >= 0) { "Depth cannot be negative." }
    if (depth == 0) return 1L
    var total = 0L
    for (m in board.legalMoves()) {
        total += perft(board.makeMove(m), depth - 1)
    }
    return total
}
