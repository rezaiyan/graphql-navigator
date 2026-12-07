package com.alirezaiyan.graphqlnavigator

internal data class Token(val text: String, val start: Int, val isName: Boolean) {
    val end: Int get() = start + text.length
}

/** Minimal GraphQL tokenizer: names, punctuation and "..."; skips whitespace, commas, comments and strings. */
internal object Lexer {

    fun tokenize(s: CharSequence): List<Token> {
        val out = mutableListOf<Token>()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            when {
                c.isWhitespace() || c == ',' || c == '﻿' -> i++
                c == '#' -> i = scan(s, i) { it != '\n' }
                c == '"' -> i = skipString(s, i)
                isNameStart(c) -> {
                    val end = scan(s, i + 1, ::isNamePart)
                    out += Token(s.substring(i, end), i, isName = true)
                    i = end
                }
                c == '-' || c.isDigit() -> {
                    val end = scan(s, i + 1) { isNamePart(it) || it == '.' || it == '+' || it == '-' }
                    out += Token(s.substring(i, end), i, isName = false)
                    i = end
                }
                s.startsWith("...", i) -> {
                    out += Token("...", i, isName = false)
                    i += 3
                }
                else -> {
                    out += Token(c.toString(), i, isName = false)
                    i++
                }
            }
        }
        return out
    }

    /** Index of the name token containing offset (the caret may sit just after it), or -1. */
    fun nameIndexAt(tokens: List<Token>, offset: Int): Int {
        for ((k, token) in tokens.withIndex()) {
            if (token.start > offset) return -1
            if (token.isName && offset <= token.end) return k
        }
        return -1
    }

    private fun skipString(s: CharSequence, i: Int): Int {
        if (s.startsWith(BLOCK_QUOTE, i)) {
            var j = i + 3
            while (j < s.length) {
                when {
                    s[j] == '\\' && s.startsWith(BLOCK_QUOTE, j + 1) -> j += 4
                    s.startsWith(BLOCK_QUOTE, j) -> return j + 3
                    else -> j++
                }
            }
            return s.length
        }
        var j = i + 1
        while (j < s.length) {
            when (s[j]) {
                '\\' -> j += 2
                '"' -> return j + 1
                '\n' -> return j
                else -> j++
            }
        }
        return s.length
    }

    private inline fun scan(s: CharSequence, from: Int, matches: (Char) -> Boolean): Int {
        var j = from
        while (j < s.length && matches(s[j])) j++
        return j
    }

    private fun isNameStart(c: Char) = c == '_' || c in 'a'..'z' || c in 'A'..'Z'

    private fun isNamePart(c: Char) = isNameStart(c) || c in '0'..'9'

    private const val BLOCK_QUOTE = "\"\"\""
}
