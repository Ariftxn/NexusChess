package com.ariftxn.nexuschess.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class ArchivedGame(
    val id: String,
    val url: String,
    val whiteUsername: String,
    val whiteRating: Int,
    val whiteResult: String,
    val blackUsername: String,
    val blackRating: Int,
    val blackResult: String,
    val timeClass: String,
    val endTimeSec: Long,
    val pgn: String
)

/**
 * Mengambil arsip game yang SUDAH SELESAI melalui Published-Data API publik Chess.com.
 * Hanya membutuhkan username publik — tanpa login, tanpa password, dan tanpa token sesi.
 */
object ChessComApi {
    private const val USER_AGENT = "NexusChessAndroid/0.2.0 (post-game analysis)"

    private fun httpGet(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code == 404) {
                throw IllegalStateException("Username tidak ditemukan di arsip publik Chess.com.")
            }
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code saat memuat arsip Chess.com.")
            }
            body
        } finally {
            conn.disconnect()
        }
    }

    suspend fun fetchRecentFinishedGames(username: String, limit: Int = 25): List<ArchivedGame> =
        withContext(Dispatchers.IO) {
            val clean = username.trim().lowercase()
            require(clean.isNotEmpty()) { "Masukkan username Chess.com terlebih dahulu." }
            val encoded = URLEncoder.encode(clean, "UTF-8")
            val archivesJson = JSONObject(
                httpGet("https://api.chess.com/pub/player/$encoded/games/archives")
            )
            val archives = archivesJson.optJSONArray("archives")
                ?: throw IllegalStateException("Tidak ada arsip game publik untuk '$clean'.")

            val results = ArrayList<ArchivedGame>(limit)
            var idx = archives.length() - 1
            while (idx >= 0 && results.size < limit) {
                val monthUrl = archives.optString(idx)
                if (monthUrl.isNotBlank()) {
                    val monthJson = JSONObject(httpGet(monthUrl))
                    val games = monthJson.optJSONArray("games")
                    if (games != null) {
                        for (gIdx in games.length() - 1 downTo 0) {
                            if (results.size >= limit) break
                            val obj = games.optJSONObject(gIdx) ?: continue
                            val pgn = obj.optString("pgn", "")
                            if (pgn.isBlank()) continue
                            val white = obj.optJSONObject("white") ?: continue
                            val black = obj.optJSONObject("black") ?: continue
                            results.add(
                                ArchivedGame(
                                    id = obj.optString("uuid", obj.optString("url", "$idx-$gIdx")),
                                    url = obj.optString("url", ""),
                                    whiteUsername = white.optString("username", "White"),
                                    whiteRating = white.optInt("rating", 0),
                                    whiteResult = white.optString("result", ""),
                                    blackUsername = black.optString("username", "Black"),
                                    blackRating = black.optInt("rating", 0),
                                    blackResult = black.optString("result", ""),
                                    timeClass = obj.optString("time_class", "game"),
                                    endTimeSec = obj.optLong("end_time", 0L),
                                    pgn = pgn
                                )
                            )
                        }
                    }
                }
                idx--
                if (archives.length() - 1 - idx >= 2) break // Maksimal 2 bulan terakhir
            }
            results
        }
}
