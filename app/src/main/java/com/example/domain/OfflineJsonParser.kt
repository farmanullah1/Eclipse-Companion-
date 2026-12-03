package com.example.domain

/**
 * Dependency-free, pure-Kotlin RFC 8259 JSON parser so domain/storage codecs
 * and EQ JSON validation work identically on Android runtime and pure JVM unit tests.
 */
internal class OfflineJsonParser(private val input: String) {
    private var pos = 0

    fun parseValue(): Any? {
        skipWhitespace()
        if (pos >= input.length) throw IllegalArgumentException("Unexpected end of JSON")
        val value = when (val ch = input[pos]) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't', 'f' -> parseBoolean()
            'n' -> parseNull()
            '-', in '0'..'9' -> parseNumber()
            else -> throw IllegalArgumentException("Unexpected JSON char '$ch' at $pos")
        }
        return value
    }

    fun parseRoot(): Any? {
        val value = parseValue()
        skipWhitespace()
        if (pos < input.length) {
            throw IllegalArgumentException("Unexpected trailing JSON content at $pos")
        }
        return value
    }

    private fun parseObject(): Map<String, Any?> {
        expect('{')
        skipWhitespace()
        val result = linkedMapOf<String, Any?>()
        if (peek('}')) {
            pos++
            return result
        }
        while (true) {
            skipWhitespace()
            val key = parseString()
            skipWhitespace()
            expect(':')
            val value = parseValue()
            result[key] = value
            skipWhitespace()
            when {
                peek(',') -> pos++
                peek('}') -> {
                    pos++
                    return result
                }
                else -> throw IllegalArgumentException("Expected ',' or '}' in object at $pos")
            }
        }
    }

    private fun parseArray(): List<Any?> {
        expect('[')
        skipWhitespace()
        val result = mutableListOf<Any?>()
        if (peek(']')) {
            pos++
            return result
        }
        while (true) {
            result.add(parseValue())
            skipWhitespace()
            when {
                peek(',') -> pos++
                peek(']') -> {
                    pos++
                    return result
                }
                else -> throw IllegalArgumentException("Expected ',' or ']' in array at $pos")
            }
        }
    }

    private fun parseString(): String {
        expect('"')
        val sb = StringBuilder()
        while (pos < input.length) {
            val ch = input[pos++]
            when (ch) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (pos >= input.length) throw IllegalArgumentException("Unterminated escape")
                    when (val esc = input[pos++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (pos + 4 > input.length) throw IllegalArgumentException("Bad unicode escape")
                            val hex = input.substring(pos, pos + 4)
                            sb.append(hex.toInt(16).toChar())
                            pos += 4
                        }
                        else -> throw IllegalArgumentException("Unsupported escape '\\$esc'")
                    }
                }
                else -> sb.append(ch)
            }
        }
        throw IllegalArgumentException("Unterminated string")
    }

    private fun parseBoolean(): Boolean {
        return if (input.startsWith("true", pos)) {
            pos += 4
            true
        } else if (input.startsWith("false", pos)) {
            pos += 5
            false
        } else {
            throw IllegalArgumentException("Invalid boolean at $pos")
        }
    }

    private fun parseNull(): Any? {
        if (input.startsWith("null", pos)) {
            pos += 4
            return null
        }
        throw IllegalArgumentException("Invalid null at $pos")
    }

    private fun parseNumber(): Number {
        val start = pos
        if (peek('-')) pos++
        while (pos < input.length && (input[pos].isDigit() || input[pos] in ".eE+-")) {
            pos++
        }
        val numStr = input.substring(start, pos)
        return numStr.toLongOrNull() ?: numStr.toDouble()
    }

    private fun skipWhitespace() {
        while (pos < input.length && input[pos].isWhitespace()) pos++
    }

    private fun peek(expected: Char): Boolean = pos < input.length && input[pos] == expected

    private fun expect(expected: Char) {
        if (pos >= input.length || input[pos] != expected) {
            throw IllegalArgumentException("Expected '$expected' at $pos")
        }
        pos++
    }
}

internal object OfflineJsonWriter {
    fun writeCompact(value: Any?): String {
        val sb = StringBuilder()
        appendValue(sb, value, depth = 0, indentSpaces = 0, pretty = false)
        return sb.toString()
    }

    fun writePretty(value: Any?, indentSpaces: Int = 2): String {
        val sb = StringBuilder()
        appendValue(sb, value, depth = 0, indentSpaces = indentSpaces, pretty = true)
        return sb.toString()
    }

    private fun appendValue(
        sb: StringBuilder,
        value: Any?,
        depth: Int,
        indentSpaces: Int,
        pretty: Boolean
    ) {
        when (value) {
            null -> sb.append("null")
            is Boolean -> sb.append(value)
            is Number -> {
                val asDouble = value.toDouble()
                if (asDouble.isNaN() || asDouble.isInfinite()) {
                    sb.append("0")
                } else {
                    sb.append(value.toString())
                }
            }
            is String -> appendQuotedString(sb, value)
            is Map<*, *> -> {
                if (value.isEmpty()) {
                    sb.append("{}")
                    return
                }
                val entries = value.entries.toList()
                if (pretty) {
                    sb.append("{\n")
                    val childPad = " ".repeat((depth + 1) * indentSpaces)
                    entries.forEachIndexed { idx, (k, v) ->
                        sb.append(childPad)
                        appendQuotedString(sb, k?.toString().orEmpty())
                        sb.append(": ")
                        appendValue(sb, v, depth + 1, indentSpaces, pretty = true)
                        if (idx < entries.lastIndex) sb.append(',')
                        sb.append('\n')
                    }
                    sb.append(" ".repeat(depth * indentSpaces)).append('}')
                } else {
                    sb.append('{')
                    entries.forEachIndexed { idx, (k, v) ->
                        appendQuotedString(sb, k?.toString().orEmpty())
                        sb.append(':')
                        appendValue(sb, v, depth + 1, indentSpaces, pretty = false)
                        if (idx < entries.lastIndex) sb.append(',')
                    }
                    sb.append('}')
                }
            }
            is Iterable<*> -> {
                val list = value.toList()
                if (list.isEmpty()) {
                    sb.append("[]")
                    return
                }
                if (pretty) {
                    sb.append("[\n")
                    val childPad = " ".repeat((depth + 1) * indentSpaces)
                    list.forEachIndexed { idx, item ->
                        sb.append(childPad)
                        appendValue(sb, item, depth + 1, indentSpaces, pretty = true)
                        if (idx < list.lastIndex) sb.append(',')
                        sb.append('\n')
                    }
                    sb.append(" ".repeat(depth * indentSpaces)).append(']')
                } else {
                    sb.append('[')
                    list.forEachIndexed { idx, item ->
                        appendValue(sb, item, depth + 1, indentSpaces, pretty = false)
                        if (idx < list.lastIndex) sb.append(',')
                    }
                    sb.append(']')
                }
            }
            else -> appendQuotedString(sb, value.toString())
        }
    }

    private fun appendQuotedString(sb: StringBuilder, raw: String) {
        sb.append('"')
        for (ch in raw) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) {
                    sb.append(String.format(java.util.Locale.US, "\\u%04x", ch.code))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
    }
}

internal fun Map<*, *>.jsonObj(key: String): Map<*, *>? = this[key] as? Map<*, *>
internal fun Map<*, *>.jsonList(key: String): List<*>? = this[key] as? List<*>
internal fun Map<*, *>.jsonStr(key: String): String? = this[key] as? String
internal fun Map<*, *>.jsonBool(key: String): Boolean? = this[key] as? Boolean
internal fun Map<*, *>.jsonInt(key: String): Int? = (this[key] as? Number)?.toInt()
internal fun Map<*, *>.jsonLong(key: String): Long? = (this[key] as? Number)?.toLong()
internal fun Map<*, *>.jsonDouble(key: String): Double? = (this[key] as? Number)?.toDouble()

