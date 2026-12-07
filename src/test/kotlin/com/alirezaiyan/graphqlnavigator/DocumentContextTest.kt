package com.alirezaiyan.graphqlnavigator

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class DocumentContextTest {

    private val schema = TestSchema.index()

    private fun resolve(document: String, index: SchemaIndex = schema): Target? {
        val (text, offset) = TestSchema.withCaret(document)
        return DocumentContext.resolve(text, offset, index)
    }

    /** Asserts the caret resolves to a field and returns the schema line it points at. */
    private fun fieldLine(document: String): String {
        val target = assertNotNull(resolve(document), "nothing resolved in: $document")
        assertEquals(Kind.FIELD, target.kind)
        return TestSchema.lineOf(assertNotNull(target.def))
    }

    private fun typeLine(document: String): String {
        val target = assertNotNull(resolve(document), "nothing resolved in: $document")
        assertEquals(Kind.TYPE, target.kind)
        return TestSchema.lineOf(assertNotNull(target.def))
    }

    @Test
    fun `root field of a named query`() {
        assertEquals("books(first: Int = 10, filter: BookFilter): BookConnection!", fieldLine("query Q { bo<caret>oks { totalCount } }"))
    }

    @Test
    fun `root field of an anonymous query`() {
        assertEquals("book(id: ID!): Book", fieldLine("{ book<caret>(id: 1) { id } }"))
    }

    @Test
    fun `nested fields follow each field's type`() {
        assertEquals("edges: [BookEdge]", fieldLine("{ books { ed<caret>ges { node { title } } } }"))
        assertEquals("node: Book", fieldLine("{ books { edges { no<caret>de { title } } } }"))
        assertEquals("title: String!", fieldLine("{ books { edges { node { ti<caret>tle } } } }"))
        assertEquals("name: String!", fieldLine("{ books { edges { node { author { na<caret>me } } } } }"))
    }

    @Test
    fun `fields after a closed selection set use the outer type`() {
        assertEquals("totalCount: Int", fieldLine("{ books { edges { node { id } } total<caret>Count } }"))
    }

    @Test
    fun `aliases resolve to the aliased field`() {
        assertEquals("book(id: ID!): Book", fieldLine("{ first: bo<caret>ok(id: 1) { title } }"))
        assertEquals("book(id: ID!): Book", fieldLine("{ fir<caret>st: book(id: 1) { title } }"))
        assertEquals("author: Author", fieldLine("{ first: book(id: 1) { writer: auth<caret>or { name } } }"))
        assertEquals("name: String!", fieldLine("{ first: book(id: 1) { writer: author { na<caret>me } } }"))
    }

    @Test
    fun `inline fragments switch to their type`() {
        assertEquals("name: String!", fieldLine("{ search(term: \"x\") { ... on Author { na<caret>me } } }"))
        assertEquals("type Author implements Node {", typeLine("{ search(term: \"x\") { ... on Aut<caret>hor { name } } }"))
        assertEquals("id: ID!", fieldLine("{ node(id: 1) { i<caret>d } }"))
        assertEquals("title: String!", fieldLine("{ node(id: 1) { ... on Book { tit<caret>le } } }"))
    }

    @Test
    fun `inline fragments without a type condition keep the outer type`() {
        assertEquals("title: String!", fieldLine("query Q(\$x: Boolean!) { book(id: 1) { ... @include(if: \$x) { ti<caret>tle } } }"))
    }

    @Test
    fun `fragment definitions use their type condition`() {
        assertEquals("author: Author", fieldLine("fragment BookFields on Book { au<caret>thor { name } }"))
        assertEquals("type Book implements Node {", typeLine("fragment BookFields on Bo<caret>ok { title }"))
    }

    @Test
    fun `fragment spreads resolve by name`() {
        assertEquals(Target(Kind.FRAGMENT, "BookFields", null), resolve("{ book(id: 1) { ...Book<caret>Fields } }"))
        assertEquals(Target(Kind.FRAGMENT, "BookFields", null), resolve("{ book(id: 1) { ... BookFields<caret> } }"))
    }

    @Test
    fun `variable types resolve to the type`() {
        assertEquals("input BookFilter {", typeLine("query Q(\$f: Book<caret>Filter) { books(filter: \$f) { totalCount } }"))
        assertEquals("input ReviewInput {", typeLine("mutation M(\$in: [Review<caret>Input!]!) { addReview(input: \$in) { id } }"))
    }

    @Test
    fun `mutations use the mutation root, and object arguments do not open selection sets`() {
        assertEquals("addReview(input: ReviewInput!): Review", fieldLine("mutation { addRev<caret>iew(input: {bookId: 1, rating: 5}) { rating } }"))
        assertEquals("rating: Int!", fieldLine("mutation { addReview(input: {bookId: 1, rating: 5}) { rat<caret>ing } }"))
    }

    @Test
    fun `braces in strings and comments are ignored`() {
        assertEquals("title: String!", fieldLine("{ # } {\n book(id: \"}{\") { tit<caret>le } }"))
    }

    @Test
    fun `argument names, argument values and directives are not resolved`() {
        assertNull(resolve("{ book(i<caret>d: 1) { id } }"))
        assertNull(resolve("{ books(filter: { auth<caret>orId: 1 }) { totalCount } }"))
        assertNull(resolve("{ book(id: 1) @inc<caret>lude(if: true) { id } }"))
        assertNull(resolve("{ book(id: 1) { ... o<caret>n Book { id } } }"))
    }

    @Test
    fun `unknown fields and meta fields are not resolved`() {
        assertNull(resolve("{ book(id: 1) { unknown<caret>Field } }"))
        assertNull(resolve("{ book(id: 1) { __type<caret>name } }"))
        assertNull(resolve("{ missing { ti<caret>tle } }"))
    }

    @Test
    fun `custom root types from the schema block are used`() {
        val custom = SchemaIndex().apply { parse("custom", "schema { query: Root } type Root { ping: String }") }
        assertEquals(Kind.FIELD, resolve("{ pi<caret>ng }", custom)?.kind)
    }
}
