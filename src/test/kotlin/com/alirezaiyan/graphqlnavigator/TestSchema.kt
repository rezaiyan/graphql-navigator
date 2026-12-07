package com.alirezaiyan.graphqlnavigator

/** The sample schema in src/test/resources/library, plus helpers to write tests against it. */
internal object TestSchema {

    const val FILE_ID = "library/schema.graphqls"
    const val CARET = "<caret>"

    val text: String = checkNotNull(TestSchema::class.java.classLoader.getResource(FILE_ID)) { "missing $FILE_ID" }
        .readText()

    fun index(): SchemaIndex = SchemaIndex().apply { parse(FILE_ID, text) }

    /** The trimmed schema line that holds [def], e.g. "title: String!". */
    fun lineOf(def: SchemaIndex.Def): String {
        assert(def.fileId == FILE_ID) { "expected a def in $FILE_ID, got ${def.fileId}" }
        val start = text.lastIndexOf('\n', def.offset) + 1
        val end = text.indexOf('\n', def.offset).let { if (it < 0) text.length else it }
        return text.substring(start, end).trim()
    }

    /** Splits a document containing one [CARET] marker into the text without it and the caret offset. */
    fun withCaret(document: String): Pair<String, Int> {
        val offset = document.indexOf(CARET)
        require(offset >= 0 && document.indexOf(CARET, offset + 1) < 0) { "put exactly one $CARET in the document" }
        return document.replace(CARET, "") to offset
    }
}
