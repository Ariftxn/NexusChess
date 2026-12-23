package com.ariftxn.nexuschess.connected.chesscom

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder

/**
 * Akses resmi read-only ke Chess.com Published Data API (api.chess.com/pub/).
 * - Hanya mengambil profil publik, statistik, dan arsip game yang SUDAH SELESAI.
 * - Tidak mengakses endpoint internal, WebSocket live, atau scraping.
 */
class ChessComPublicRepository(
    private val userAgent: String = "NexusChess-Android/1.0.0 (contact: github.com/Ariftxn/NexusChess)",
    private val connectTimeoutMs: Int = 10_000,
    private val readTimeoutMs: Int = 15_000
) {
    private val baseUrl = "https://api.chess.com/pub/player"

    suspend fun fetchProfileWithStats(rawUsername: String): ApiResult<ConnectedProfile> {
        val username = normalizeUsername(rawUsername)
            ?: return ApiResult.Failure(ChessComError.Disconnected)

        val profileRes = getJson("$baseUrl/${encodeSegment(username)}")
        if (profileRes is ApiResult.Failure) return profileRes
        val profileObj = (profileRes as ApiResult.Success).data

        val statsRes = getJson("$baseUrl/${encodeSegment(username)}/stats")
        val ratings = when (statsRes) {
            is ApiResult.Success -> parseRatings(statsRes.data)
            is ApiResult.Failure -> GameRatings()
        }

        val archiveRes = fetchArchiveUrls(username)
        val totalRecentGames = if (archiveRes is ApiResult.Success && archiveRes.data.isNotEmpty()) {
            val latest = fetchGamesFromArchiveUrl(archiveRes.data.last())
            if (latest is ApiResult.Success) latest.data.size else 0
        } else {
            0
        }

        return ApiResult.Success(
            ConnectedProfile(
                username = profileObj.optString("username", username),
                avatarUrl = profileObj.optString("avatar", "").ifBlank { null },
                title = profileObj.optString("title", "").ifBlank { null },
                url = profileObj.optString("url", "").ifBlank { null },
                ratings = ratings,
                totalCompletedGamesSampled = totalRecentGames
            )
        )
    }

    suspend fun fetchArchiveUrls(rawUsername: String): ApiResult<List<String>> {
        val username = normalizeUsername(rawUsername)
            ?: return ApiResult.Failure(ChessComError.Disconnected)

        val res = getJson("$baseUrl/${encodeSegment(username)}/games/archives")
        if (res is ApiResult.Failure) return res
        val arr = (res as ApiResult.Success).data.optJSONArray("archives") ?: JSONArray()
        val list = buildList {
            for (i in 0 until arr.length()) {
                val u = arr.optString(i, "")
                if (u.startsWith("https://api.chess.com/pub/")) add(u)
            }
        }
        return if (list.isEmpty()) {
            ApiResult.Failure(ChessComError.EmptyHistory)
        } else {
            ApiResult.Success(list)
        }
    }

    suspend fun fetchRecentCompletedGames(
        rawUsername: String,
        filter: GameTimeClass = GameTimeClass.ALL,
        maxMonths: Int = 2
    ): ApiResult<List<CompletedGameSummary>> {
        val archivesRes = fetchArchiveUrls(rawUsername)
        if (archivesRes is ApiResult.Failure) return archivesRes

        val urls = (archivesRes as ApiResult.Success).data.takeLast(maxMonths.coerceIn(1, 12)).reversed()
        val collected = mutableListOf<CompletedGameSummary>()
        for (url in urls) {
            when (val res = fetchGamesFromArchiveUrl(url)) {
                is ApiResult.Success -> collected += res.data
                is ApiResult.Failure -> {
                    if (collected.isEmpty()) return res
                }
            }
        }

        val filtered = collected
            .filter { filter == GameTimeClass.ALL || it.timeClass == filter }
            .sortedByDescending { it.endTimeEpochSec }

        return if (filtered.isEmpty()) {
            ApiResult.Failure(ChessComError.EmptyHistory)
        } else {
            ApiResult.Success(filtered)
        }
    }

    suspend fun fetchGamesFromArchiveUrl(archiveUrl: String): ApiResult<List<CompletedGameSummary>> {
        if (!archiveUrl.startsWith("https://api.chess.com/pub/")) {
            return ApiResult.Failure(ChessComError.ParseError("URL arsip bukan domain resmi."))
        }
        val res = getJson(archiveUrl)
        if (res is ApiResult.Failure) return res
        val games = (res as ApiResult.Success).data.optJSONArray("games") ?: JSONArray()

        val result = buildList {
            for (i in 0 until games.length()) {
                val g = games.optJSONObject(i) ?: continue
                val pgn = g.optString("pgn", "")
                if (pgn.isBlank()) continue
                val white = g.optJSONObject("white") ?: continue
                val black = g.optJSONObject("black") ?: continue
                val url = g.optString("url", "")
                val endTime = g.optLong("end_time", 0L)
                val id = url.substringAfterLast('/').ifBlank { "${endTime}_$i" }
                add(
                    CompletedGameSummary(
                        gameId = id,
                        url = url,
                        endTimeEpochSec = endTime,
                        timeClass = GameTimeClass.fromApi(g.optString("time_class", "")),
                        timeControl = g.optString("time_control", ""),
                        rated = g.optBoolean("rated", false),
                        whiteUsername = white.optString("username", ""),
                        whiteRating = white.optInt("rating", 0),
                        whiteResult = white.optString("result", ""),
                        blackUsername = black.optString("username", ""),
                        blackRating = black.optInt("rating", 0),
                        blackResult = black.optString("result", ""),
                        pgn = pgn
                    )
                )
            }
        }
        return ApiResult.Success(result)
    }

    private fun parseRatings(stats: JSONObject): GameRatings {
        fun ratingOf(key: String): Int? =
            stats.optJSONObject(key)?.optJSONObject("last")?.optInt("rating")?.takeIf { it > 0 }

        fun recordOf(key: String): GameRecordCounts {
            val rec = stats.optJSONObject(key)?.optJSONObject("record") ?: return GameRecordCounts()
            return GameRecordCounts(
                win = rec.optInt("win", 0),
                loss = rec.optInt("loss", 0),
                draw = rec.optInt("draw", 0)
            )
        }

        return GameRatings(
            rapid = ratingOf("chess_rapid"),
            blitz = ratingOf("chess_blitz"),
            bullet = ratingOf("chess_bullet"),
            rapidRecord = recordOf("chess_rapid"),
            blitzRecord = recordOf("chess_blitz"),
            bulletRecord = recordOf("chess_bullet")
        )
    }

    private suspend fun getJson(urlStr: String): ApiResult<JSONObject> = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", userAgent)
            }
            val code = conn.responseCode
            when (code) {
                in 200..299 -> {
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    ApiResult.Success(JSONObject(body))
                }
                404 -> ApiResult.Failure(ChessComError.UserNotFound)
                429 -> {
                    val retryAfter = conn.getHeaderField("Retry-After")?.toIntOrNull()
                    ApiResult.Failure(ChessComError.RateLimited(retryAfter))
                }
                else -> ApiResult.Failure(ChessComError.HttpError(code))
            }
        } catch (_: SocketTimeoutException) {
            ApiResult.Failure(ChessComError.NetworkTimeout)
        } catch (ex: Exception) {
            ApiResult.Failure(ChessComError.ParseError(ex.javaClass.simpleName))
        } finally {
            conn?.disconnect()
        }
    }

    private fun normalizeUsername(raw: String): String? {
        val cleaned = raw.trim().lowercase()
        return if (cleaned.isEmpty()) null else cleaned
    }

    private fun encodeSegment(segment: String): String =
        URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
}
