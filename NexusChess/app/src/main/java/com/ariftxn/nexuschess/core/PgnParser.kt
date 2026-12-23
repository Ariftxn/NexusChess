package com.ariftxn.nexuschess.core

data class ParsedGame(
    val headers: Map<String, String>,
    val boards: List<Board>,
    val moves: List<Move>,
    val sans: List<String>
)

object PgnParser {
    fun parse(pgn: String): ParsedGame {
        val headers = LinkedHashMap<String, String>()
        val headerRegex = Regex("\\[([A-Za-z0-9_]+)\\s+\"([^\"]*)\"\\]")
        for (match in headerRegex.findAll(pgn)) {
            headers[match.groupValues[1]] = match.groupValues[2]
        }

        // Hapus tag header [..], komentar {..} dan ;.., serta variasi (..)
        val bodyRaw = pgn.lineSequence()
            .filter { !it.trimStart().startsWith("[") }
            .joinToString(" ")

        val stripped = StringBuilder(bodyRaw.length)
        var inBrace = false
        var parenDepth = 0
        var i = 0
        while (i < bodyRaw.length) {
            val c = bodyRaw[i]
            when {
                inBrace -> if (c == '}') inBrace = false
                c == '{' -> inBrace = true
                c == '(' -> parenDepth++
                c == ')' -> if (parenDepth > 0) parenDepth--
                parenDepth == 0 -> stripped.append(c)
            }
            i++
        }

        val tokens = stripped.toString()
            .split(Regex("\\s+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .filter { tok ->
                !tok.matches(Regex("\\d+\\.+")) &&
                !tok.startsWith("$") &&
                tok !in setOf("1-0", "0-1", "1/2-1/2", "*")
            }

        val startFen = headers["FEN"]
        var current = if (!startFen.isNullOrBlank()) Board.fromFen(startFen) else Board.start()
        val boards = ArrayList<Board>()
        val moves = ArrayList<Move>()
        val sans = ArrayList<String>()
        boards.add(current)

        for (rawTok in tokens) {
            // Kadang nomor langkah menempel seperti "1.e4"
            val tok = rawTok.replace(Regex("^\\d+\\.+"), "").trim()
            if (tok.isEmpty() || tok in setOf("1-0", "0-1", "1/2-1/2", "*")) continue
            val move = current.parseSanMove(tok)
            sans.add(current.toSan(move))
            moves.add(move)
            current = current.makeMove(move)
            boards.add(current)
        }
        return ParsedGame(headers, boards, moves, sans)
    }
}
