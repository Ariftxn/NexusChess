package com.ariftxn.nexuschess.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import com.ariftxn.nexuschess.connected.chesscom.CompletedGameSummary
import com.ariftxn.nexuschess.connected.chesscom.GameTimeClass
import com.ariftxn.nexuschess.engine.CandidateMove
import com.ariftxn.nexuschess.engine.formatScore
import com.ariftxn.nexuschess.ui.components.ChessBoardView
import com.ariftxn.nexuschess.ui.components.ChessComWebView
import com.ariftxn.nexuschess.ui.theme.ArrowPrimaryCyan
import com.ariftxn.nexuschess.ui.theme.ArrowSecondaryGold
import com.ariftxn.nexuschess.ui.theme.ArrowTertiaryRed
import com.ariftxn.nexuschess.ui.theme.BgCard
import com.ariftxn.nexuschess.ui.theme.BgCardAlt
import com.ariftxn.nexuschess.ui.theme.BgDeep
import com.ariftxn.nexuschess.ui.theme.BorderSoft
import com.ariftxn.nexuschess.ui.theme.TextMain
import com.ariftxn.nexuschess.ui.theme.TextMuted

@Composable
fun MainScreen(viewModel: MainViewModel) {
    val state by viewModel.state.collectAsState()
    var showArchiveDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var lastUsername by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDeep)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "NexusChess v1.0.0",
                    color = TextMain,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = state.gameTitle,
                    color = TextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = { showArchiveDialog = true }) {
                    Icon(Icons.Rounded.CloudDownload, "Arsip Chess.com", tint = ArrowPrimaryCyan)
                }
                IconButton(onClick = { showImportDialog = true }) {
                    Icon(Icons.Rounded.ContentPaste, "Import FEN/PGN", tint = TextMain)
                }
                IconButton(onClick = { viewModel.toggleFlip() }) {
                    Icon(Icons.Rounded.SwapVert, "Putar Papan", tint = TextMain)
                }
            }
        }

        // Mode chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppMode.entries.forEach { mode ->
                FilterChip(
                    selected = state.mode == mode,
                    onClick = { viewModel.setMode(mode) },
                    label = { Text(mode.label, fontSize = 12.sp, maxLines = 1, softWrap = false) },
                    leadingIcon = {
                        Icon(
                            imageVector = when (mode) {
                                AppMode.ANALYZE -> Icons.Rounded.AutoAwesome
                                AppMode.PLAY -> Icons.Rounded.SportsEsports
                                AppMode.CHESS_COM -> Icons.Rounded.Public
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ArrowPrimaryCyan.copy(alpha = 0.22f),
                        selectedLabelColor = ArrowPrimaryCyan,
                        selectedLeadingIconColor = ArrowPrimaryCyan
                    )
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            IconButton(onClick = { viewModel.toggleArrows() }) {
                Icon(
                    imageVector = if (state.showArrows) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    contentDescription = "Tampilkan Panah",
                    tint = if (state.showArrows) ArrowPrimaryCyan else TextMuted
                )
            }
            IconButton(onClick = { viewModel.resetBoard() }) {
                Icon(Icons.Rounded.Refresh, "Reset Papan", tint = TextMuted)
            }
        }

        if (state.mode == AppMode.CHESS_COM) {
            ChessComWebView(modifier = Modifier.weight(1f).fillMaxWidth())
        } else {
        // Bar nama pemain atas
        PlayerBar(
            name = if (state.flipped) state.whiteLabel else state.blackLabel,
            isActive = (state.flipped && state.currentBoard.turn == 'w') ||
                (!state.flipped && state.currentBoard.turn == 'b')
        )

        // Papan Catur + Panah Multi-PV
        ChessBoardView(
            board = state.currentBoard,
            flipped = state.flipped,
            lastMove = state.lastMove,
            selectedSquare = state.selectedSquare,
            legalTargets = state.legalTargets,
            candidates = state.candidates,
            showArrows = state.showArrows && state.mode == AppMode.ANALYZE,
            onSquareTap = { viewModel.onSquareTap(it) },
            modifier = Modifier.fillMaxWidth()
        )

        // Bar nama pemain bawah
        PlayerBar(
            name = if (state.flipped) state.blackLabel else state.whiteLabel,
            isActive = (state.flipped && state.currentBoard.turn == 'b') ||
                (!state.flipped && state.currentBoard.turn == 'w')
        )

        // Kontrol navigasi langkah
        Surface(
            color = BgCard,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, BorderSoft),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { viewModel.goToStart() }, enabled = state.currentIndex > 0) {
                    Icon(Icons.Rounded.SkipPrevious, "Awal")
                }
                IconButton(onClick = { viewModel.stepBack() }, enabled = state.currentIndex > 0) {
                    Icon(Icons.Rounded.ChevronLeft, "Mundur")
                }
                Text(
                    text = "${state.currentIndex}/${state.moves.size}",
                    color = TextMain,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(
                    onClick = { viewModel.stepForward() },
                    enabled = state.currentIndex < state.moves.size
                ) {
                    Icon(Icons.Rounded.ChevronRight, "Maju")
                }
                IconButton(
                    onClick = { viewModel.goToEnd() },
                    enabled = state.currentIndex < state.moves.size
                ) {
                    Icon(Icons.Rounded.SkipNext, "Akhir")
                }
            }
        }

        // Daftar langkah (horizontal)
        if (state.sans.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                state.sans.forEachIndexed { idx, san ->
                    val moveNo = idx / 2 + 1
                    val prefix = if (idx % 2 == 0) "$moveNo. " else ""
                    val active = state.currentIndex == idx + 1
                    Surface(
                        color = if (active) ArrowPrimaryCyan.copy(alpha = 0.25f) else BgCard,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, if (active) ArrowPrimaryCyan else BorderSoft),
                        modifier = Modifier.clickable { viewModel.goToIndex(idx + 1) }
                    ) {
                        Text(
                            text = "$prefix$san",
                            color = if (active) ArrowPrimaryCyan else TextMain,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Status & Kandidat Engine
        Surface(
            color = BgCard,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, BorderSoft),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (state.isSearching) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = ArrowPrimaryCyan
                            )
                        }
                        Text(
                            text = state.statusText,
                            color = TextMain,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (state.mode == AppMode.ANALYZE) {
                        if (state.isSearching) {
                            TextButton(onClick = { viewModel.stopSearch() }) {
                                Icon(Icons.Rounded.Stop, null, tint = ArrowTertiaryRed, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Stop", color = ArrowTertiaryRed, fontSize = 12.sp)
                            }
                        } else {
                            Button(
                                onClick = { viewModel.startAnalysis() },
                                colors = ButtonDefaults.buttonColors(containerColor = ArrowPrimaryCyan),
                                modifier = Modifier.height(32.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                            ) {
                                Text("Analisis", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = { viewModel.togglePlayerColorInPlayMode() },
                            modifier = Modifier.height(32.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                        ) {
                            Text(
                                text = if (state.enginePlaysBlack) "Anda: Putih" else "Anda: Hitam",
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                if (state.mode == AppMode.ANALYZE && state.candidates.isNotEmpty()) {
                    Text(
                        text = "Kandidat Nexus (% = bobot softmax dari skor engine)",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                    state.candidates.forEachIndexed { idx, cand ->
                        CandidateRow(rank = idx, cand = cand)
                    }
                }

                // Pengaturan Depth & Auto
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Depth: ${state.searchDepth}", color = TextMain, fontSize = 12.sp)
                    Slider(
                        value = state.searchDepth.toFloat(),
                        onValueChange = { viewModel.setDepth(it.roundToInt()) },
                        valueRange = 1f..5f,
                        steps = 3,
                        colors = SliderDefaults.colors(thumbColor = ArrowPrimaryCyan, activeTrackColor = ArrowPrimaryCyan),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp)
                    )
                    if (state.mode == AppMode.ANALYZE) {
                        Text("Auto", color = TextMuted, fontSize = 11.sp)
                        Spacer(Modifier.width(4.dp))
                        Switch(
                            checked = state.autoAnalyze,
                            onCheckedChange = { viewModel.toggleAutoAnalyze() }
                        )
                    }
                }

                if (state.mode == AppMode.ANALYZE) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Panah:", color = TextMuted, fontSize = 12.sp)
                        listOf(1, 2, 3).forEach { count ->
                            FilterChip(
                                selected = state.multiPv == count,
                                onClick = { viewModel.setMultiPv(count) },
                                label = { Text("Top $count", fontSize = 11.sp) }
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        }
    }

    // Dialog Promosi Pion
    if (state.pendingPromotion != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissPromotion() },
            title = { Text("Pilih Promosi Pion") },
            text = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf('q' to "Q", 'r' to "R", 'b' to "B", 'n' to "N").forEach { (ch, lbl) ->
                        Button(onClick = { viewModel.confirmPromotion(ch) }) {
                            Text(lbl, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.dismissPromotion() }) {
                    Text("Batal")
                }
            }
        )
    }

    // Dialog Arsip Publik Chess.com (tanpa login)
    if (showArchiveDialog) {
        ChessComArchiveDialog(
            initialUsername = lastUsername,
            isLoading = state.isLoadingArchive,
            error = state.archiveError,
            games = state.archiveGames,
            onFetch = { user ->
                lastUsername = user
                viewModel.fetchChessComArchive(user)
            },
            onSelectGame = { game ->
                viewModel.loadArchivedGame(game, lastUsername)
                showArchiveDialog = false
            },
            onDismiss = { showArchiveDialog = false }
        )
    }

    // Dialog Import FEN / PGN
    if (showImportDialog) {
        ImportDialog(
            currentFen = state.currentBoard.toFen(),
            onImportFen = { fen -> viewModel.importFen(fen) },
            onImportPgn = { pgn -> viewModel.importPgn(pgn) },
            onDismiss = { showImportDialog = false }
        )
    }
}

@Composable
private fun PlayerBar(name: String, isActive: Boolean) {
    Surface(
        color = if (isActive) BgCardAlt else BgCard,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, if (isActive) ArrowPrimaryCyan else BorderSoft),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isActive) ArrowPrimaryCyan else TextMuted.copy(alpha = 0.4f))
            )
            Text(
                text = name,
                color = TextMain,
                fontSize = 13.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CandidateRow(rank: Int, cand: CandidateMove) {
    val accent = when (rank) {
        0 -> ArrowPrimaryCyan
        1 -> ArrowSecondaryGold
        else -> ArrowTertiaryRed
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(BgCardAlt)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            color = accent.copy(alpha = 0.2f),
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.dp, accent)
        ) {
            Text(
                text = "${cand.probabilityPct}%",
                color = accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
            )
        }
        Text(
            text = cand.san,
            color = TextMain,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
        Text(
            text = formatScore(cand.score),
            color = accent,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = cand.pv.joinToString(" ") { it.uci() },
            color = TextMuted,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ChessComArchiveDialog(
    initialUsername: String,
    isLoading: Boolean,
    error: String?,
    games: List<CompletedGameSummary>,
    onFetch: (String) -> Unit,
    onSelectGame: (CompletedGameSummary) -> Unit,
    onDismiss: () -> Unit
) {
    var username by remember { mutableStateOf(initialUsername) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Arsip Publik Chess.com") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Masukkan username publik untuk mengambil game yang sudah selesai (tanpa password atau login).",
                    color = TextMuted,
                    fontSize = 12.sp
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Username") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onFetch(username) },
                        enabled = !isLoading && username.isNotBlank()
                    ) {
                        Text("Muat")
                    }
                }
                if (isLoading) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text("Mengambil arsip...", fontSize = 12.sp)
                    }
                }
                if (error != null) {
                    Text(error, color = ArrowTertiaryRed, fontSize = 12.sp)
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(games, key = { it.gameId }) { g ->
                        Surface(
                            color = BgCardAlt,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, BorderSoft),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectGame(g) }
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(
                                    text = "${g.whiteUsername} (${g.whiteRating}) vs ${g.blackUsername} (${g.blackRating})",
                                    color = TextMain,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${g.timeClass.displayName.uppercase()} • ${g.whiteResult} / ${g.blackResult}",
                                    color = TextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}

@Composable
private fun ImportDialog(
    currentFen: String,
    onImportFen: (String) -> Result<Unit>,
    onImportPgn: (String) -> Result<Unit>,
    onDismiss: () -> Unit
) {
    var modeFen by remember { mutableStateOf(true) }
    var text by remember { mutableStateOf(currentFen) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import Posisi") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = modeFen,
                        onClick = { modeFen = true; text = currentFen; errorMsg = null },
                        label = { Text("FEN") }
                    )
                    FilterChip(
                        selected = !modeFen,
                        onClick = { modeFen = false; text = ""; errorMsg = null },
                        label = { Text("PGN") }
                    )
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; errorMsg = null },
                    label = { Text(if (modeFen) "Tempel FEN" else "Tempel PGN") },
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, color = ArrowTertiaryRed, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val res = if (modeFen) onImportFen(text) else onImportPgn(text)
                    res.onSuccess { onDismiss() }
                        .onFailure { errorMsg = it.message ?: "Format tidak valid." }
                }
            ) {
                Text("Muat")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
