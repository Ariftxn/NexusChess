package com.ariftxn.nexuschess.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ariftxn.nexuschess.core.Board
import com.ariftxn.nexuschess.core.Move
import com.ariftxn.nexuschess.core.PgnParser
import com.ariftxn.nexuschess.connected.chesscom.ApiResult
import com.ariftxn.nexuschess.connected.chesscom.ChessComPublicRepository
import com.ariftxn.nexuschess.connected.chesscom.CompletedGameSummary
import com.ariftxn.nexuschess.connected.chesscom.ConnectedProfile
import com.ariftxn.nexuschess.connected.chesscom.GameTimeClass
import com.ariftxn.nexuschess.connected.history.LocalGameHistoryStore
import com.ariftxn.nexuschess.connected.settings.ConnectionSettingsStore
import com.ariftxn.nexuschess.engine.CandidateMove
import com.ariftxn.nexuschess.engine.SearchResult
import com.ariftxn.nexuschess.engine.Searcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppMode(val label: String) {
    ANALYZE("Analisis"),
    PLAY("Lawan Nexus"),
    CHESS_COM("Chess.com")
}

data class PendingPromotion(
    val fromSq: Int,
    val toSq: Int
)

data class UiState(
    val mode: AppMode = AppMode.ANALYZE,
    val boards: List<Board> = listOf(Board.start()),
    val moves: List<Move> = emptyList(),
    val sans: List<String> = emptyList(),
    val currentIndex: Int = 0,
    val flipped: Boolean = false,
    val selectedSquare: Int? = null,
    val legalTargets: Set<Int> = emptySet(),
    val pendingPromotion: PendingPromotion? = null,
    val searchDepth: Int = 3,
    val multiPv: Int = 3,
    val autoAnalyze: Boolean = true,
    val showArrows: Boolean = true,
    val isSearching: Boolean = false,
    val lastResult: SearchResult? = null,
    val candidates: List<CandidateMove> = emptyList(),
    val enginePlaysBlack: Boolean = true,
    val statusText: String = "Siap menganalisis posisi",
    val gameTitle: String = "Posisi Awal",
    val whiteLabel: String = "Putih",
    val blackLabel: String = "Hitam",
    val isLoadingArchive: Boolean = false,
    val archiveError: String? = null,
    val archiveGames: List<CompletedGameSummary> = emptyList(),
    val connectedProfile: ConnectedProfile? = null,
    val savedUsername: String = "",
    val timeClassFilter: GameTimeClass = GameTimeClass.ALL
) {
    val currentBoard: Board get() = boards[currentIndex.coerceIn(0, boards.lastIndex)]
    val lastMove: Move? get() = if (currentIndex > 0) moves.getOrNull(currentIndex - 1) else null
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val chessRepo = ChessComPublicRepository()
    private val settingsStore = ConnectionSettingsStore(application)
    private val historyStore = LocalGameHistoryStore(application)
    private val searcher = Searcher()
    private var searchJob: Job? = null

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        _state.update {
            it.copy(
                savedUsername = settingsStore.publicUsername,
                timeClassFilter = settingsStore.defaultTimeClassFilter
            )
        }
        triggerAnalysisIfNeeded()
    }

    fun setMode(mode: AppMode) {
        stopSearch()
        _state.update {
            it.copy(
                mode = mode,
                selectedSquare = null,
                legalTargets = emptySet(),
                pendingPromotion = null
            )
        }
        if (mode == AppMode.ANALYZE) {
            triggerAnalysisIfNeeded()
        } else {
            maybePlayEngineTurn()
        }
    }

    fun setDepth(depth: Int) {
        _state.update { it.copy(searchDepth = depth.coerceIn(1, 5)) }
        if (_state.value.mode == AppMode.ANALYZE && _state.value.autoAnalyze) {
            startAnalysis()
        }
    }

    fun setMultiPv(count: Int) {
        _state.update { it.copy(multiPv = count.coerceIn(1, 3)) }
        if (_state.value.mode == AppMode.ANALYZE && _state.value.autoAnalyze) {
            startAnalysis()
        }
    }

    fun toggleAutoAnalyze() {
        val next = !_state.value.autoAnalyze
        _state.update { it.copy(autoAnalyze = next) }
        if (next && _state.value.mode == AppMode.ANALYZE) startAnalysis()
    }

    fun toggleArrows() {
        _state.update { it.copy(showArrows = !it.showArrows) }
    }

    fun toggleFlip() {
        _state.update { it.copy(flipped = !it.flipped) }
    }

    fun resetBoard() {
        stopSearch()
        searcher.newGame()
        _state.update {
            it.copy(
                boards = listOf(Board.start()),
                moves = emptyList(),
                sans = emptyList(),
                currentIndex = 0,
                selectedSquare = null,
                legalTargets = emptySet(),
                pendingPromotion = null,
                candidates = emptyList(),
                lastResult = null,
                gameTitle = "Posisi Awal",
                whiteLabel = "Putih",
                blackLabel = "Hitam",
                statusText = "Papan direset ke posisi awal"
            )
        }
        if (_state.value.mode == AppMode.ANALYZE) {
            triggerAnalysisIfNeeded()
        } else {
            maybePlayEngineTurn()
        }
    }

    fun togglePlayerColorInPlayMode() {
        stopSearch()
        _state.update {
            val playBlack = !it.enginePlaysBlack
            it.copy(
                enginePlaysBlack = playBlack,
                flipped = !playBlack
            )
        }
        maybePlayEngineTurn()
    }

    fun goToIndex(index: Int) {
        stopSearch()
        _state.update { st ->
            val clamped = index.coerceIn(0, st.boards.lastIndex)
            st.copy(
                currentIndex = clamped,
                selectedSquare = null,
                legalTargets = emptySet(),
                pendingPromotion = null,
                candidates = emptyList(),
                statusText = buildTurnStatus(st.boards[clamped])
            )
        }
        triggerAnalysisIfNeeded()
    }

    fun stepBack() = goToIndex(_state.value.currentIndex - 1)
    fun stepForward() = goToIndex(_state.value.currentIndex + 1)
    fun goToStart() = goToIndex(0)
    fun goToEnd() = goToIndex(_state.value.boards.lastIndex)

    fun onSquareTap(sq: Int) {
        val st = _state.value
        val board = st.currentBoard

        if (st.mode == AppMode.PLAY && isEngineTurn(st)) return

        val selected = st.selectedSquare
        if (selected != null && sq in st.legalTargets) {
            val matching = board.legalMoves().filter { it.fromSq == selected && it.toSq == sq }
            if (matching.any { it.promotion != null }) {
                _state.update { it.copy(pendingPromotion = PendingPromotion(selected, sq)) }
            } else if (matching.isNotEmpty()) {
                applyUserMove(matching.first())
            }
            return
        }

        val piece = board.squares[sq]
        val isOwnPiece = (board.turn == 'w' && piece in 'A'..'Z') ||
            (board.turn == 'b' && piece in 'a'..'z')
        if (isOwnPiece) {
            val targets = board.legalMoves().filter { it.fromSq == sq }.map { it.toSq }.toSet()
            _state.update { it.copy(selectedSquare = sq, legalTargets = targets) }
        } else {
            _state.update { it.copy(selectedSquare = null, legalTargets = emptySet()) }
        }
    }

    fun confirmPromotion(promoChar: Char) {
        val pending = _state.value.pendingPromotion ?: return
        val board = _state.value.currentBoard
        val move = board.legalMoves().firstOrNull {
            it.fromSq == pending.fromSq && it.toSq == pending.toSq && it.promotion == promoChar.lowercaseChar()
        } ?: return
        _state.update { it.copy(pendingPromotion = null) }
        applyUserMove(move)
    }

    fun dismissPromotion() {
        _state.update { it.copy(pendingPromotion = null) }
    }

    private fun applyUserMove(move: Move) {
        stopSearch()
        _state.update { st ->
            val board = st.currentBoard
            val san = board.toSan(move)
            val nextBoard = board.makeMove(move)
            val newBoards = st.boards.subList(0, st.currentIndex + 1) + nextBoard
            val newMoves = st.moves.subList(0, st.currentIndex) + move
            val newSans = st.sans.subList(0, st.currentIndex) + san
            st.copy(
                boards = newBoards,
                moves = newMoves,
                sans = newSans,
                currentIndex = newBoards.lastIndex,
                selectedSquare = null,
                legalTargets = emptySet(),
                candidates = emptyList(),
                lastResult = null,
                statusText = buildTurnStatus(nextBoard)
            )
        }
        if (_state.value.mode == AppMode.ANALYZE) {
            triggerAnalysisIfNeeded()
        } else {
            maybePlayEngineTurn()
        }
    }

    private fun isEngineTurn(st: UiState): Boolean {
        return (st.enginePlaysBlack && st.currentBoard.turn == 'b') ||
            (!st.enginePlaysBlack && st.currentBoard.turn == 'w')
    }

    private fun maybePlayEngineTurn() {
        val st = _state.value
        if (st.mode != AppMode.PLAY) return
        val board = st.currentBoard
        if (board.legalMoves().isEmpty() || !isEngineTurn(st)) return

        searchJob = viewModelScope.launch {
            _state.update { it.copy(isSearching = true, statusText = "Nexus sedang berpikir...") }
            val result = withContext(Dispatchers.Default) {
                searcher.search(board, maxDepth = st.searchDepth, timeLimitMs = 3000L)
            }
            val best = result.bestMove
            if (best != null && _state.value.mode == AppMode.PLAY && _state.value.currentBoard.toFen() == board.toFen()) {
                _state.update { cur ->
                    val san = board.toSan(best)
                    val next = board.makeMove(best)
                    val nb = cur.boards.subList(0, cur.currentIndex + 1) + next
                    val nm = cur.moves.subList(0, cur.currentIndex) + best
                    val ns = cur.sans.subList(0, cur.currentIndex) + san
                    cur.copy(
                        boards = nb,
                        moves = nm,
                        sans = ns,
                        currentIndex = nb.lastIndex,
                        isSearching = false,
                        lastResult = result,
                        candidates = emptyList(),
                        statusText = "Nexus jalan $san • ${buildTurnStatus(next)}"
                    )
                }
            } else {
                _state.update { it.copy(isSearching = false) }
            }
        }
    }

    fun startAnalysis() {
        stopSearch()
        val st = _state.value
        val board = st.currentBoard
        val legal = board.legalMoves()
        if (legal.isEmpty()) {
            _state.update {
                it.copy(
                    isSearching = false,
                    candidates = emptyList(),
                    statusText = buildTurnStatus(board)
                )
            }
            return
        }

        val depth = st.searchDepth
        val multiPv = st.multiPv
        searchJob = viewModelScope.launch {
            _state.update {
                it.copy(isSearching = true, statusText = "Menganalisis depth 1..$depth...")
            }
            val finalResult = withContext(Dispatchers.Default) {
                searcher.analyzeMultiPv(
                    board = board,
                    maxDepth = depth,
                    multiPv = multiPv,
                    timeLimitMs = 5000L
                ) { partial ->
                    _state.update { cur ->
                        if (cur.currentBoard.toFen() == board.toFen()) {
                            cur.copy(
                                lastResult = partial,
                                candidates = partial.candidates,
                                statusText = "Depth ${partial.depth}/$depth • ${partial.nodes} node"
                            )
                        } else cur
                    }
                }
            }
            _state.update { cur ->
                if (cur.currentBoard.toFen() == board.toFen()) {
                    cur.copy(
                        isSearching = false,
                        lastResult = finalResult,
                        candidates = finalResult.candidates,
                        statusText = "Depth ${finalResult.depth} • ${finalResult.nodes} node • ${finalResult.elapsedMs} ms"
                    )
                } else {
                    cur.copy(isSearching = false)
                }
            }
        }
    }

    fun stopSearch() {
        searcher.stop()
        searchJob?.cancel()
        searchJob = null
        _state.update { it.copy(isSearching = false) }
    }

    private fun triggerAnalysisIfNeeded() {
        val st = _state.value
        if (st.mode == AppMode.ANALYZE && st.autoAnalyze) {
            startAnalysis()
        }
    }

    fun importFen(fen: String): Result<Unit> {
        return runCatching {
            val board = Board.fromFen(fen.trim())
            stopSearch()
            searcher.newGame()
            _state.update {
                it.copy(
                    mode = AppMode.ANALYZE,
                    boards = listOf(board),
                    moves = emptyList(),
                    sans = emptyList(),
                    currentIndex = 0,
                    selectedSquare = null,
                    legalTargets = emptySet(),
                    pendingPromotion = null,
                    candidates = emptyList(),
                    lastResult = null,
                    gameTitle = "Custom FEN",
                    whiteLabel = "Putih",
                    blackLabel = "Hitam",
                    statusText = buildTurnStatus(board)
                )
            }
            triggerAnalysisIfNeeded()
        }
    }

    fun importPgn(pgn: String, title: String = "Imported PGN"): Result<Unit> {
        return runCatching {
            val parsed = PgnParser.parse(pgn)
            stopSearch()
            searcher.newGame()
            val w = parsed.headers["White"] ?: "Putih"
            val b = parsed.headers["Black"] ?: "Hitam"
            _state.update {
                it.copy(
                    mode = AppMode.ANALYZE,
                    boards = parsed.boards,
                    moves = parsed.moves,
                    sans = parsed.sans,
                    currentIndex = 0,
                    selectedSquare = null,
                    legalTargets = emptySet(),
                    pendingPromotion = null,
                    candidates = emptyList(),
                    lastResult = null,
                    gameTitle = title,
                    whiteLabel = w,
                    blackLabel = b,
                    statusText = "${parsed.moves.size} langkah dimuat"
                )
            }
            triggerAnalysisIfNeeded()
        }
    }

    fun setTimeClassFilter(filter: GameTimeClass) {
        settingsStore.defaultTimeClassFilter = filter
        _state.update { it.copy(timeClassFilter = filter) }
    }

    fun fetchChessComArchive(username: String, filter: GameTimeClass = _state.value.timeClassFilter) {
        val clean = username.trim()
        if (clean.isEmpty()) return
        settingsStore.publicUsername = clean
        settingsStore.defaultTimeClassFilter = filter
        viewModelScope.launch {
            _state.update {
                it.copy(
                    isLoadingArchive = true,
                    archiveError = null,
                    savedUsername = clean,
                    timeClassFilter = filter
                )
            }
            val profileRes = chessRepo.fetchProfileWithStats(clean)
            val gamesRes = chessRepo.fetchRecentCompletedGames(clean, filter = filter, maxMonths = 2)
            val profile = (profileRes as? ApiResult.Success)?.data
            when (gamesRes) {
                is ApiResult.Success -> {
                    settingsStore.lastSyncEpochMs = System.currentTimeMillis()
                    _state.update {
                        it.copy(
                            isLoadingArchive = false,
                            connectedProfile = profile ?: it.connectedProfile,
                            archiveGames = gamesRes.data,
                            archiveError = null
                        )
                    }
                }
                is ApiResult.Failure -> {
                    _state.update {
                        it.copy(
                            isLoadingArchive = false,
                            connectedProfile = profile ?: it.connectedProfile,
                            archiveGames = emptyList(),
                            archiveError = gamesRes.error.userMessage
                        )
                    }
                }
            }
        }
    }

    fun loadArchivedGame(game: CompletedGameSummary, targetUsername: String) {
        val cleanTarget = targetUsername.trim().lowercase()
        val playBlackPerspective = game.blackUsername.lowercase() == cleanTarget
        val res = importPgn(
            game.pgn,
            title = "${game.timeClass.displayName} • ${game.whiteUsername} vs ${game.blackUsername}"
        )
        res.onSuccess {
            historyStore.upsertFromChessCom(game)
            _state.update {
                it.copy(
                    flipped = playBlackPerspective,
                    whiteLabel = "${game.whiteUsername} (${game.whiteRating})",
                    blackLabel = "${game.blackUsername} (${game.blackRating})"
                )
            }
        }.onFailure { exc ->
            _state.update { it.copy(archiveError = "Gagal parse PGN: ${exc.message}") }
        }
    }

    private fun buildTurnStatus(board: Board): String {
        val legal = board.legalMoves()
        val side = if (board.turn == 'w') "Putih" else "Hitam"
        return when {
            legal.isEmpty() && board.inCheck() -> {
                val winner = if (board.turn == 'w') "Hitam" else "Putih"
                "Skakmat! $winner menang"
            }
            legal.isEmpty() -> "Seri (Stalemate)"
            board.inCheck() -> "Giliran $side (Skak!)"
            else -> "Giliran $side"
        }
    }

    override fun onCleared() {
        searcher.stop()
        super.onCleared()
    }
}
