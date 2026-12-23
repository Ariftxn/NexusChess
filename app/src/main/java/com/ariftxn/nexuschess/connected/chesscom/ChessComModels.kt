package com.ariftxn.nexuschess.connected.chesscom

enum class GameTimeClass(val apiValue: String, val displayName: String) {
    ALL("all", "Semua"),
    RAPID("rapid", "Rapid"),
    BLITZ("blitz", "Blitz"),
    BULLET("bullet", "Bullet"),
    DAILY("daily", "Daily");

    companion object {
        fun fromApi(value: String?): GameTimeClass = when (value?.lowercase()) {
            "rapid" -> RAPID
            "blitz" -> BLITZ
            "bullet" -> BULLET
            "daily" -> DAILY
            else -> ALL
        }
    }
}

data class GameRecordCounts(
    val win: Int = 0,
    val loss: Int = 0,
    val draw: Int = 0
) {
    val total: Int get() = win + loss + draw
}

data class GameRatings(
    val rapid: Int? = null,
    val blitz: Int? = null,
    val bullet: Int? = null,
    val rapidRecord: GameRecordCounts = GameRecordCounts(),
    val blitzRecord: GameRecordCounts = GameRecordCounts(),
    val bulletRecord: GameRecordCounts = GameRecordCounts()
) {
    val aggregateRecord: GameRecordCounts
        get() = GameRecordCounts(
            win = rapidRecord.win + blitzRecord.win + bulletRecord.win,
            loss = rapidRecord.loss + blitzRecord.loss + bulletRecord.loss,
            draw = rapidRecord.draw + blitzRecord.draw + bulletRecord.draw
        )
}

data class ConnectedProfile(
    val username: String,
    val avatarUrl: String?,
    val title: String?,
    val url: String?,
    val ratings: GameRatings,
    val totalCompletedGamesSampled: Int
)

data class CompletedGameSummary(
    val gameId: String,
    val url: String,
    val endTimeEpochSec: Long,
    val timeClass: GameTimeClass,
    val timeControl: String,
    val rated: Boolean,
    val whiteUsername: String,
    val whiteRating: Int,
    val whiteResult: String,
    val blackUsername: String,
    val blackRating: Int,
    val blackResult: String,
    val pgn: String
)
