package {{packageName}}

/** Reine Logik ohne App-Abhängigkeit: zählt Schlüssel (`"name":`) in JSON-Text, Strings und Escapes beachtet. */
object JsonKeys {
    /** Anzahl der Schlüssel in [json]. */
    fun count(json: String): Int {
        var keys = 0
        var i = 0
        while (i < json.length) {
            if (json[i] == '"') {
                val end = closingQuote(json, i)
                if (end < 0) break
                var j = end + 1
                while (j < json.length && json[j].isWhitespace()) j++
                if (j < json.length && json[j] == ':') keys++
                i = end
            }
            i++
        }
        return keys
    }

    private fun closingQuote(text: String, start: Int): Int {
        var i = start + 1
        while (i < text.length) {
            when (text[i]) {
                '\\' -> i++
                '"' -> return i
            }
            i++
        }
        return -1
    }
}
