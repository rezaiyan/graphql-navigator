package com.alirezaiyan.graphqlnavigator

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SchemaIndexTest {

    private val schema = TestSchema.index()

    private fun fieldLine(type: String, field: String): String =
        TestSchema.lineOf(assertNotNull(schema.field(type, field), "$type.$field").def)

    @Test
    fun `indexes types at their definition, not at mentions in descriptions`() {
        assertEquals("type Author implements Node {", TestSchema.lineOf(assertNotNull(schema.type("Author"))))
        assertNull(schema.field("Author", "fake"))
    }

    @Test
    fun `indexes fields with their return type`() {
        assertEquals("books(first: Int = 10, filter: BookFilter): BookConnection!", fieldLine("Query", "books"))
        assertEquals("BookConnection", schema.field("Query", "books")?.type)
        assertEquals("SearchResult", schema.field("Query", "search")?.type) // [SearchResult!]! unwrapped
        assertEquals("title: String!", fieldLine("Book", "title")) // after a "description"
    }

    @Test
    fun `arguments, default values and directives do not become fields`() {
        assertEquals("Review", schema.field("Book", "reviews")?.type)
        assertEquals("legacyCode: String @deprecated(reason: \"Use id instead\")", fieldLine("Book", "legacyCode"))
        assertNull(schema.field("Book", "sort"))
        assertNull(schema.field("Book", "NEWEST"))
        assertNull(schema.field("Book", "deprecated"))
        assertEquals("ReviewSort", schema.field("BookFilter", "sort")?.type) // after "minRating: Int = 3"
        assertNull(schema.field("BookFilter", "TOP"))
    }

    @Test
    fun `interfaces and inputs have fields, unions and enums do not`() {
        assertEquals("id: ID!", fieldLine("Node", "id"))
        assertEquals("rating: Int!", fieldLine("ReviewInput", "rating"))
        assertNotNull(schema.type("SearchResult"))
        assertNotNull(schema.type("ReviewSort"))
        assertNull(schema.field("ReviewSort", "NEWEST"))
        assertNotNull(schema.type("Date"))
    }

    @Test
    fun `a definition without a body does not swallow the next one`() {
        // "union SearchResult = Book | Author" is followed by "enum ReviewSort { ... }"
        assertNull(schema.field("SearchResult", "NEWEST"))
        assertEquals("enum ReviewSort {", TestSchema.lineOf(assertNotNull(schema.type("ReviewSort"))))
    }

    @Test
    fun `extend type adds fields but keeps the original definition`() {
        assertEquals("born: Date", fieldLine("Author", "born"))
        assertEquals("type Author implements Node {", TestSchema.lineOf(assertNotNull(schema.type("Author"))))
    }

    @Test
    fun `root types come from the schema block`() {
        val custom = SchemaIndex().apply { parse("custom", "schema { query: Root } type Root { ping: String }") }
        assertEquals("Root", custom.rootType("query"))
        assertEquals("Mutation", custom.rootType("mutation")) // default when not declared
        assertNotNull(custom.field("Root", "ping"))
    }

    @Test
    fun `symbolAt finds the type or field defined at an offset`() {
        val title = assertNotNull(schema.field("Book", "title")).def
        assertEquals(SchemaIndex.Symbol(Kind.FIELD, "Book.title", title), schema.symbolAt(TestSchema.FILE_ID, title.offset))

        val author = assertNotNull(schema.type("Author"))
        assertEquals(SchemaIndex.Symbol(Kind.TYPE, "Author", author), schema.symbolAt(TestSchema.FILE_ID, author.offset))

        assertNull(schema.symbolAt(TestSchema.FILE_ID, title.offset + 1))
        assertNull(schema.symbolAt("other-file", title.offset))
    }
}
