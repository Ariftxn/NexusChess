package com.ariftxn.nexuschess.engine

import com.ariftxn.nexuschess.core.Board
import com.ariftxn.nexuschess.core.Move

/** Port 1:1 dari nexus-chess/engine/transposition.py. */
const val TT_EXACT = 0
const val TT_LOWER = 1
const val TT_UPPER = 2

data class TTEntry(
    val depth: Int,
    val score: Int,
    val flag: Int,
    val bestMove: Move?
)

class TranspositionTable(private val maxEntries: Int = 250_000) {
    private val entries = HashMap<String, TTEntry>(16_384)

    fun clear() {
        entries.clear()
    }

    fun get(board: Board): TTEntry? = entries[board.positionKey()]

    fun put(board: Board, depth: Int, score: Int, flag: Int, bestMove: Move?) {
        if (entries.size >= maxEntries) {
            entries.clear()
        }
        val key = board.positionKey()
        val old = entries[key]
        if (old == null || depth >= old.depth) {
            entries[key] = TTEntry(depth, score, flag, bestMove)
        }
    }
}
