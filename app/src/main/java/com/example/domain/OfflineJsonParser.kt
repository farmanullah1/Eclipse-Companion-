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
