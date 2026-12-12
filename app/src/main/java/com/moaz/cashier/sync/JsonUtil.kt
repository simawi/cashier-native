package com.moaz.cashier.sync

/**
 * Minimal JSON writer/parser for the sync layer. Hand-rolled so the sync
 * payloads do not depend on org.json (absent from JVM unit tests) and no new
 * dependency is added. Supports objects, arrays, strings, numbers, booleans
 * and null — everything the Supabase REST payloads need.
 */
object JsonUtil {

    /** Builds a JSON object from ordered key/value pairs. */
    fun obj(fields: List<Pair<String, Any?>>): String {
        val sb = StringBuilder("{")
        fields.forEachIndexed { index, (key, value) ->
            if (index > 0) sb.append(',')
            sb.append(quote(key)).append(':').append(writeValue(value))
        }
        return sb.append('}').toString()
    }

    fun writeValue(value: Any?): String = when (value) {
        null -> "null"
        is String -> quote(value)
        is Boolean -> value.toString()
        is Long, is Int -> value.toString()
        is List<*> -> value.joinToString(",", "[", "]") { writeValue(it) }
        is Map<*, *> -> obj(value.entries.map { it.key.toString() to it.value })
        else -> quote(value.toString())
    }

    fun quote(text: String): String {
        val sb = StringBuilder("\"")
        for (ch in text) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b")
                '' -> sb.append("\\f")
                else -> if (ch < ' ') {
                    sb.append("\\u%04x".format(ch.code))
                } else {
                    sb.append(ch)
                }
            }
        }
        return sb.append('"').toString()
    }

    /**
     * Parses JSON into Map<String, Any?> / List<Any?> / String / Long /
     * Double / Boolean / null. Returns null on malformed input instead of
     * throwing, so a bad server response can never crash the app.
     */
    fun parse(text: String): Any? {
        val parser = Parser(text)
        val value = parser.parseValue() ?: return null
        parser.skipWhitespace()
        return if (parser.atEnd()) value else null
    }

    private class Parser(private val text: String) {
        private var pos = 0

        fun atEnd(): Boolean = pos >= text.length

        fun skipWhitespace() {
            while (pos < text.length && text[pos].isWhitespace()) pos++
        }

        fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= text.length) return null
            return when (text[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> parseLiteral("true", true)
                'f' -> parseLiteral("false", false)
                'n' -> parseLiteral("null", null)
                else -> parseNumber()
            }
        }

        private fun parseObject(): Map<String, Any?>? {
            pos++ // consume '{'
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (pos < text.length && text[pos] == '}') {
                pos++
                return map
            }
            while (true) {
                skipWhitespace()
                val key = parseString() ?: return null
                skipWhitespace()
                if (pos >= text.length || text[pos] != ':') return null
                pos++
                val value = parseValue()
                // parseValue returns null both for JSON null and for errors;
                // a literal null is fine here, malformed input is caught by
                // the delimiter checks below.
                map[key] = value
                skipWhitespace()
                if (pos >= text.length) return null
                when (text[pos]) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> return null
                }
            }
        }

        private fun parseArray(): List<Any?>? {
            pos++ // consume '['
            val list = mutableListOf<Any?>()
            skipWhitespace()
            if (pos < text.length && text[pos] == ']') {
                pos++
                return list
            }
            while (true) {
                list.add(parseValue())
                skipWhitespace()
                if (pos >= text.length) return null
                when (text[pos]) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> return null
                }
            }
        }

        private fun parseString(): String? {
            if (pos >= text.length || text[pos] != '"') return null
            pos++
            val sb = StringBuilder()
            while (pos < text.length) {
                val ch = text[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= text.length) return null
                        when (val esc = text[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('')
                            'u' -> {
                                if (pos + 4 > text.length) return null
                                val hex = text.substring(pos, pos + 4)
                                val code = hex.toIntOrNull(16) ?: return null
                                sb.append(code.toChar())
                                pos += 4
                            }
                            else -> return null
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            return null
        }

        private fun parseLiteral(literal: String, value: Any?): Any? {
            return if (text.startsWith(literal, pos)) {
                pos += literal.length
                value
            } else {
                null
            }
        }

        private fun parseNumber(): Any? {
            val start = pos
            if (pos < text.length && text[pos] == '-') pos++
            while (pos < text.length &&
                (text[pos].isDigit() || text[pos] in ".eE+-")
            ) {
                pos++
            }
            if (start == pos) return null
            val raw = text.substring(start, pos)
            return raw.toLongOrNull() ?: raw.toDoubleOrNull()
        }
    }
}
