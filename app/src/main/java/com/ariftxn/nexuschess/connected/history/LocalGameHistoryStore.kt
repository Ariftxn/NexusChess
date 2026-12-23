package com.ariftxn.nexuschess.connected.history

import com.ariftxn.nexuschess.connected.chesscom.CompletedGameSummary
import com.ariftxn.nexuschess.connected.chesscom.GameTimeClass
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class ImportedGameRecord(
    val id: String,
    val title: String,
    val source: String, // "chess.com" | "manual_pgn"
    val timeClass: String,
    val pgn: String,
    val initialFen: String?,
    val importedAtEpochMs: Long
)

/**
 * Penyimpanan lokal riwayat game yang diimpor agar bisa dibuka/dianalisis ulang secara offline.
 */
class LocalGameHistoryStore(context: Context) {

    private val file = File(context.applicationContext.filesDir, "imported_games_v1.json")
    private val maxItems = 150

    @Synchronized
    fun listAll(filterTimeClass: GameTimeClass = GameTimeClass.ALL): List<ImportedGameRecord> {
        val items = readRaw()
        return if (filterTimeClass == GameTimeClass.ALL) {
            items
        } else {
            items.filter { it.timeClass.equals(filterTimeClass.apiValue, ignoreCase = true) }
        }
    }

    @Synchronized
    fun upsertFromChessCom(game: CompletedGameSummary) {
        val record = ImportedGameRecord(
            id = "chesscom_${game.gameId}",
            title = "${game.whiteUsername} (${game.whiteRating}) vs ${game.blackUsername} (${game.blackRating})",
            source = "chess.com",
            timeClass = game.timeClass.apiValue,
            pgn = game.pgn,
            initialFen = null,
            importedAtEpochMs = System.currentTimeMillis()
        )
        upsert(record)
    }

    @Synchronized
    fun upsert(record: ImportedGameRecord) {
        val current = readRaw().toMutableList()
        current.removeAll { it.id == record.id }
        current.add(0, record)
        val trimmed = current.take(maxItems)
        writeAtomic(trimmed)
    }

    @Synchronized
    fun remove(id: String) {
        val current = readRaw().filterNot { it.id == id }
        writeAtomic(current)
    }

    @Synchronized
    fun clear() {
        writeAtomic(emptyList())
    }

    private fun readRaw(): List<ImportedGameRecord> {
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val pgn = o.optString("pgn", "")
                    if (pgn.isBlank()) continue
                    add(
                        ImportedGameRecord(
                            id = o.optString("id", "item_$i"),
                            title = o.optString("title", "Imported Game"),
                            source = o.optString("source", "manual_pgn"),
                            timeClass = o.optString("timeClass", "all"),
                            pgn = pgn,
                            initialFen = o.optString("initialFen", "").ifBlank { null },
                            importedAtEpochMs = o.optLong("importedAtEpochMs", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeAtomic(items: List<ImportedGameRecord>) {
        val arr = JSONArray()
        for (item in items) {
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("source", item.source)
                    put("timeClass", item.timeClass)
                    put("pgn", item.pgn)
                    put("initialFen", item.initialFen ?: "")
                    put("importedAtEpochMs", item.importedAtEpochMs)
                }
            )
        }
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(arr.toString(), Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.writeText(arr.toString(), Charsets.UTF_8)
            tmp.delete()
        }
    }
}
