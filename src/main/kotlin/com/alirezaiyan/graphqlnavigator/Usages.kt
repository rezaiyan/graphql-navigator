package com.alirezaiyan.graphqlnavigator

/** Finds where a schema type or field is used. Files are passed as fileId → text. */
internal object Usages {

    data class Hit(val fileId: String, val offset: Int)

    /**
     * Fields: every selection of that field in the documents.
     * Types: "on Type" and variable types in the documents, plus every reference in the schema files.
     */
    fun find(
        schema: SchemaIndex,
        symbol: SchemaIndex.Symbol,
        documents: Map<String, CharSequence>,
        schemaFiles: Map<String, CharSequence>,
    ): List<Hit> {
        val hits = mutableListOf<Hit>()
        for ((fileId, text) in documents) {
            val tokens = Lexer.tokenize(text)
            DocumentContext.scan(tokens, schema) { k, token, target ->
                val alias = tokens.getOrNull(k + 1)?.text == ":" // the field name after it is the hit
                if (!alias && target != null && target.def == symbol.def) hits += Hit(fileId, token.start)
                true
            }
        }
        if (symbol.kind == Kind.TYPE) {
            for ((fileId, text) in schemaFiles) {
                for (token in Lexer.tokenize(text)) {
                    val definition = fileId == symbol.def.fileId && token.start == symbol.def.offset
                    if (token.isName && token.text == symbol.name && !definition) hits += Hit(fileId, token.start)
                }
            }
        }
        return hits
    }
}
