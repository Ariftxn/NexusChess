package com.ariftxn.nexuschess.engine

import com.ariftxn.nexuschess.core.Board
import com.ariftxn.nexuschess.core.Move
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

data class CandidateMove(
    val move: Move,
    val san: String,
    val score: Int,
    val probabilityPct: Int,
    val pv: List<Move>
)

data class SearchResult(
    val bestMove: Move?,
    val score: Int,
    val depth: Int,
    val nodes: Long,
    val elapsedMs: Long,
    val pv: List<Move>,
    val candidates: List<CandidateMove> = emptyList()
)

private class SearchAbortedException : RuntimeException()

/**
 * Port dari nexus-chess/engine/search.py (Negamax + Alpha-Beta + Iterative Deepening + TT),
 * dilengkapi:
 * - Pembatalan kooperatif (stop bisa memotong pencarian yang sedang berjalan)
 * - Mode Multi-PV top-N dengan konversi bobot softmax (%) untuk panah kandidat
 */
class Searcher {
    val tt = TranspositionTable()
    var nodes: Long = 0L
        private set
    private var deadlineMs: Long? = null

    @Volatile
    var cancelled: Boolean = false

    fun stop() {
        cancelled = true
    }

    fun newGame() {
        tt.clear()
        cancelled = false
    }

    private fun checkAbort() {
        if (cancelled) throw SearchAbortedException()
        val limit = deadlineMs
        if (limit != null && System.currentTimeMillis() >= limit) {
            throw SearchAbortedException()
        }
    }

    private fun onNodeVisit() {
        nodes++
        if ((nodes and 1023L) == 0L) checkAbort()
    }

    private fun negamax(board: Board, depth: Int, alphaInit: Int, betaInit: Int, ply: Int): Int {
        onNodeVisit()
        val originalAlpha = alphaInit
        var alpha = alphaInit
        var beta = betaInit

        val entry = tt.get(board)
        val ttMove = entry?.bestMove
        if (entry != null && entry.depth >= depth) {
            when (entry.flag) {
                TT_EXACT -> return entry.score
                TT_LOWER -> alpha = maxOf(alpha, entry.score)
                TT_UPPER -> beta = minOf(beta, entry.score)
            }
            if (alpha >= beta) return entry.score
        }

        if (depth <= 0) {
            return quiescence(board, alpha, beta, ply, ::onNodeVisit)
        }

        val moves = board.legalMoves()
        if (moves.isEmpty()) {
            return if (board.inCheck()) -MATE_SCORE + ply else 0
        }

        var bestScore = -INF
        var bestMove: Move? = null
        for (move in orderMoves(board, moves, ttMove)) {
            val score = -negamax(board.makeMove(move), depth - 1, -beta, -alpha, ply + 1)
            if (score > bestScore) {
                bestScore = score
                bestMove = move
            }
            if (score > alpha) alpha = score
            if (alpha >= beta) break
        }

        val flag = when {
            bestScore <= originalAlpha -> TT_UPPER
            bestScore >= beta -> TT_LOWER
            else -> TT_EXACT
        }
        tt.put(board, depth, bestScore, flag, bestMove)
        return bestScore
    }

    private fun extractPv(board: Board, maxLen: Int): List<Move> {
        val pv = ArrayList<Move>()
        var current = board
        val seen = HashSet<String>()
        repeat(maxLen) {
            val entry = tt.get(current) ?: return pv
            val move = entry.bestMove ?: return pv
            if (move.uci() in seen || move !in current.legalMoves()) return pv
            pv.add(move)
            seen.add(move.uci())
            current = current.makeMove(move)
        }
        return pv
    }

    fun search(
        board: Board,
        maxDepth: Int = 4,
        timeLimitMs: Long? = null
    ): SearchResult {
        val startMs = System.currentTimeMillis()
        nodes = 0L
        cancelled = false
        deadlineMs = timeLimitMs?.let { startMs + it }

        val legal = board.legalMoves()
        if (legal.isEmpty()) {
            val score = if (board.inCheck()) -MATE_SCORE else 0
            return SearchResult(null, score, 0, 0L, 0L, emptyList())
        }

        var bestMove: Move = legal[0]
        var bestScore = evaluate(board)
        var completedDepth = 0

        try {
            for (depth in 1..maxDepth.coerceAtLeast(1)) {
                checkAbort()
                val score = negamax(board, depth, -INF, INF, 0)
                val entry = tt.get(board)
                if (entry?.bestMove != null) bestMove = entry.bestMove
                bestScore = score
                completedDepth = depth
                if (abs(score) >= MATE_SCORE - 1000) break
            }
        } catch (_: SearchAbortedException) {
            // Kembalikan hasil depth penuh terakhir
        }

        val elapsed = System.currentTimeMillis() - startMs
        val pv = extractPv(board, completedDepth).ifEmpty { listOf(bestMove) }
        return SearchResult(bestMove, bestScore, completedDepth, nodes, elapsed, pv)
    }

    /**
     * Menghasilkan hingga [multiPv] kandidat langkah terbaik lengkap dengan
     * persentase bobot softmax dari seluruh langkah legal di posisi ini.
     */
    fun analyzeMultiPv(
        board: Board,
        maxDepth: Int = 3,
        multiPv: Int = 3,
        timeLimitMs: Long? = 4500L,
        onProgress: ((SearchResult) -> Unit)? = null
    ): SearchResult {
        val startMs = System.currentTimeMillis()
        nodes = 0L
        cancelled = false
        deadlineMs = timeLimitMs?.let { startMs + it }

        val legal = board.legalMoves()
        if (legal.isEmpty()) {
            val score = if (board.inCheck()) -MATE_SCORE else 0
            return SearchResult(null, score, 0, 0L, 0L, emptyList(), emptyList())
        }

        var orderedRoot = orderMoves(board, legal, tt.get(board)?.bestMove)
        var bestCandidates: List<CandidateMove> = emptyList()
        var completedDepth = 0

        try {
            for (depth in 1..maxDepth.coerceAtLeast(1)) {
                checkAbort()
                val rootScored = ArrayList<Pair<Move, Int>>(orderedRoot.size)
                for (move in orderedRoot) {
                    checkAbort()
                    val child = board.makeMove(move)
                    val score = -negamax(child, depth - 1, -INF, INF, 1)
                    rootScored.add(move to score)
                }
                rootScored.sortByDescending { it.second }
                orderedRoot = rootScored.map { it.first }
                completedDepth = depth

                val probs = softmaxPercentages(rootScored.map { it.second })
                val topCount = minOf(multiPv.coerceAtLeast(1), rootScored.size)
                bestCandidates = (0 until topCount).map { idx ->
                    val (mv, sc) = rootScored[idx]
                    val pv = listOf(mv) + extractPv(board.makeMove(mv), (depth - 1).coerceAtLeast(0))
                    CandidateMove(
                        move = mv,
                        san = board.toSan(mv),
                        score = sc,
                        probabilityPct = probs[idx],
                        pv = pv
                    )
                }

                val best = bestCandidates.first()
                tt.put(board, depth, best.score, TT_EXACT, best.move)
                val partial = SearchResult(
                    bestMove = best.move,
                    score = best.score,
                    depth = completedDepth,
                    nodes = nodes,
                    elapsedMs = System.currentTimeMillis() - startMs,
                    pv = best.pv,
                    candidates = bestCandidates
                )
                onProgress?.invoke(partial)
                if (abs(best.score) >= MATE_SCORE - 1000 && depth >= 2) break
            }
        } catch (_: SearchAbortedException) {
            // Kembalikan hasil depth penuh terakhir
        }

        val elapsed = System.currentTimeMillis() - startMs
        val top = bestCandidates.firstOrNull()
        return if (top != null) {
            SearchResult(top.move, top.score, completedDepth, nodes, elapsed, top.pv, bestCandidates)
        } else {
            val fallback = legal[0]
            val score = evaluate(board)
            val cand = CandidateMove(fallback, board.toSan(fallback), score, 100, listOf(fallback))
            SearchResult(fallback, score, 0, nodes, elapsed, listOf(fallback), listOf(cand))
        }
    }

    private fun softmaxPercentages(scores: List<Int>, temperature: Double = 90.0): List<Int> {
        if (scores.isEmpty()) return emptyList()
        val clamped = scores.map { it.coerceIn(-1200, 1200) / temperature }
        val maxVal = clamped.maxOrNull() ?: 0.0
        val exps = clamped.map { exp(it - maxVal) }
        val sum = exps.sum().coerceAtLeast(1e-9)
        return exps.map { ((it / sum) * 100.0).roundToInt().coerceIn(0, 100) }
    }
}

fun formatScore(score: Int): String {
    return if (abs(score) >= MATE_SCORE - 1000) {
        val plies = MATE_SCORE - abs(score)
        val moves = (plies + 1) / 2
        if (score > 0) "M$moves" else "-M$moves"
    } else {
        val pawns = score / 100.0
        if (score > 0) String.format("+%.2f", pawns) else String.format("%.2f", pawns)
    }
}
