package com.alirezaiyan.graphqlnavigator

import java.nio.file.Path

/** Usage: UsagesCheck <service dir> Type|Type.field ... Prints where each symbol is used. */
object UsagesCheck {

    @JvmStatic
    fun main(args: Array<String>) {
        val root = Path.of(args[0])
        val schemaFiles = readAll(root, ".graphqls")
        val documents = readAll(root, ".graphql")
        val schema = parseSchema(schemaFiles)

        for (name in args.drop(1)) {
            val type = name.substringBefore('.')
            val field = name.substringAfter('.', missingDelimiterValue = "").ifEmpty { null }
            val def = if (field == null) schema.type(type) else schema.field(type, field)?.def
            if (def == null) {
                println("$name: not in schema")
                continue
            }
            // Go through symbolAt, as the IDE does, to check the reverse lookup too.
            val symbol = checkNotNull(schema.symbolAt(def.fileId, def.offset))
            val hits = Usages.find(schema, symbol, documents, schemaFiles)
            println("$name (symbolAt → ${symbol.kind} ${symbol.name}): ${hits.size} usages")
            for (hit in hits.take(40)) {
                val text = schemaFiles[hit.fileId] ?: documents.getValue(hit.fileId)
                println("   ${root.relativize(Path.of(hit.fileId))}:${lineAt(text, hit.offset)}")
            }
        }
    }
}
