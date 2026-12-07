package com.alirezaiyan.graphqlnavigator

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class UsagesTest {

    private val schema = TestSchema.index()

    private val documents = mapOf(
        "BookQuery.graphql" to """
            query BookQuery(${'$'}id: ID!, ${'$'}filter: BookFilter) {
              book(id: ${'$'}id) { t: title author { name } }
              books(filter: ${'$'}filter) { edges { node { title } } }
            }
        """.trimIndent(),
        "Fragments.graphql" to """
            fragment AuthorFields on Author { name books { title } }
            fragment SearchFields on SearchResult { ... on Author { id } }
        """.trimIndent(),
    )

    /** Each hit as "file: line text", where line text is the trimmed line holding the hit. */
    private fun usages(symbolName: String): List<String> {
        val def = if ('.' in symbolName) {
            assertNotNull(schema.field(symbolName.substringBefore('.'), symbolName.substringAfter('.'))).def
        } else {
            assertNotNull(schema.type(symbolName))
        }
        val symbol = assertNotNull(schema.symbolAt(def.fileId, def.offset))
        val files = documents + (TestSchema.FILE_ID to TestSchema.text)
        return Usages.find(schema, symbol, documents, mapOf(TestSchema.FILE_ID to TestSchema.text)).map { hit ->
            val text = files.getValue(hit.fileId)
            val start = text.lastIndexOf('\n', hit.offset) + 1
            val end = text.indexOf('\n', hit.offset).let { if (it < 0) text.length else it }
            "${hit.fileId}: ${text.substring(start, end).trim()} @${text.substring(hit.offset).takeWhile { it.isLetterOrDigit() }}"
        }
    }

    @Test
    fun `field usages cover every selection, counting an alias once at the field name`() {
        assertEquals(
            listOf(
                "BookQuery.graphql: book(id: \$id) { t: title author { name } } @title",
                "BookQuery.graphql: books(filter: \$filter) { edges { node { title } } } @title",
                "Fragments.graphql: fragment AuthorFields on Author { name books { title } } @title",
            ),
            usages("Book.title"),
        )
    }

    @Test
    fun `field usages only match the field on that type`() {
        assertEquals(2, usages("Author.name").size)
        // "id" selected on Author counts for Author.id, not Node.id or Book.id.
        assertEquals(listOf("Fragments.graphql: fragment SearchFields on SearchResult { ... on Author { id } } @id"), usages("Author.id"))
    }

    @Test
    fun `type usages include type conditions, variable types and schema references`() {
        assertEquals(
            listOf(
                "BookQuery.graphql: query BookQuery(\$id: ID!, \$filter: BookFilter) { @BookFilter",
                "library/schema.graphqls: books(first: Int = 10, filter: BookFilter): BookConnection! @BookFilter",
            ),
            usages("BookFilter"),
        )
        // The schema's description also says "type Author", but strings are not references.
        assertEquals(
            listOf(
                "Fragments.graphql: fragment AuthorFields on Author { name books { title } } @Author",
                "Fragments.graphql: fragment SearchFields on SearchResult { ... on Author { id } } @Author",
                "library/schema.graphqls: author: Author @Author",
                "library/schema.graphqls: union SearchResult = Book | Author @Author",
                "library/schema.graphqls: extend type Author { @Author",
            ),
            usages("Author"),
        )
    }
}
