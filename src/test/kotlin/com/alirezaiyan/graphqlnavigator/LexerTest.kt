package com.alirezaiyan.graphqlnavigator

import kotlin.test.Test
import kotlin.test.assertEquals

class LexerTest {

    private fun texts(source: String) = Lexer.tokenize(source).map { it.text }

    @Test
    fun `splits names, punctuation and spreads`() {
        assertEquals(
            listOf("query", "Q", "(", "$", "id", ":", "ID", "!", ")", "{", "...", "F", "}"),
            texts("query Q(\$id: ID!) { ...F }"),
        )
    }

    @Test
    fun `skips commas, comments and strings`() {
        assertEquals(
            listOf("{", "a", "(", "x", ":", ")", "b", "}"),
            texts("{ a(x: \"} not { a brace\"), # comment { ( \n b }"),
        )
    }

    @Test
    fun `skips block strings, including escaped triple quotes`() {
        val source = "\"\"\" type Fake { \\\"\"\" still inside \"\"\" type Real"
        assertEquals(listOf("type", "Real"), texts(source))
    }

    @Test
    fun `numbers are not names`() {
        val tokens = Lexer.tokenize("first: -10 x: 1.5e3 y")
        assertEquals(listOf("first", "y"), tokens.filter { it.isName && it.text != "x" }.map { it.text })
        assertEquals(listOf("-10", "1.5e3"), tokens.filter { !it.isName && it.text.first().let { c -> c == '-' || c.isDigit() } }.map { it.text })
    }

    @Test
    fun `records start offsets`() {
        val tokens = Lexer.tokenize("  ab  ...cd")
        assertEquals(listOf(2, 6, 9), tokens.map { it.start })
        assertEquals(4, tokens[0].end)
    }

    @Test
    fun `nameIndexAt finds the name under or just after the caret`() {
        val tokens = Lexer.tokenize("{ title }")
        assertEquals(1, Lexer.nameIndexAt(tokens, 2)) // before "t"
        assertEquals(1, Lexer.nameIndexAt(tokens, 5)) // inside
        assertEquals(1, Lexer.nameIndexAt(tokens, 7)) // right after "e"
        assertEquals(-1, Lexer.nameIndexAt(tokens, 0)) // on "{"
    }
}
