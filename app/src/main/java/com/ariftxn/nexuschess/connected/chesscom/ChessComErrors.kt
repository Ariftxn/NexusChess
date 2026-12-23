package com.ariftxn.nexuschess.connected.chesscom

sealed class ChessComError(val userMessage: String) {
    object Disconnected : ChessComError("Belum ada akun Chess.com yang terhubung.")
    object UserNotFound : ChessComError("Username Chess.com tidak ditemukan.")
    object NetworkTimeout : ChessComError("Permintaan ke Chess.com melebihi batas waktu.")
    object EmptyHistory : ChessComError("Belum ada riwayat pertandingan selesai yang tersedia.")
    object InvalidPgn : ChessComError("Data PGN kosong atau formatnya tidak valid.")
    data class RateLimited(val retryAfterSec: Int?) : ChessComError(
        if (retryAfterSec != null) "Batas akses API tercapai. Coba lagi dalam ${retryAfterSec} detik."
        else "Batas akses API Chess.com tercapai. Tunggu sebentar lalu coba lagi."
    )
    data class HttpError(val code: Int) : ChessComError("Gagal mengambil data Chess.com (HTTP $code).")
    data class ParseError(val reason: String) : ChessComError("Gagal membaca respons API: $reason")
}

sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()
    data class Failure(val error: ChessComError) : ApiResult<Nothing>()
}
