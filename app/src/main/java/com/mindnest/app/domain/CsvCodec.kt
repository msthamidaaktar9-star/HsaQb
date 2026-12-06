package com.mindnest.app.domain

/** Small RFC-4180-friendly CSV codec for the offline Sheet editor. */
object CsvCodec {
    fun parse(input: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            when {
                ch == '"' && quoted && i + 1 < input.length && input[i + 1] == '"' -> { cell.append('"'); i++ }
                ch == '"' -> quoted = !quoted
                ch == ',' && !quoted -> { row += cell.toString(); cell.setLength(0) }
                (ch == '\n' || ch == '\r') && !quoted -> {
                    if (ch == '\r' && i + 1 < input.length && input[i + 1] == '\n') i++
                    row += cell.toString(); cell.setLength(0)
                    rows += row.toList(); row.clear()
                }
                else -> cell.append(ch)
            }
            i++
        }
        require(!quoted) { "CSV contains an unclosed quoted cell" }
        if (cell.isNotEmpty() || row.isNotEmpty() || input.isNotEmpty() && !input.endsWith('\n') && !input.endsWith('\r')) {
            row += cell.toString()
            rows += row.toList()
        }
        return rows
    }

    fun encode(rows: List<List<String>>): String = rows.joinToString("\n") { row ->
        row.joinToString(",") { value ->
            if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' })
                "\"${value.replace("\"", "\"\"")}\"" else value
        }
    }
}
