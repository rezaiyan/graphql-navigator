package com.alirezaiyan.graphqlnavigator

import java.nio.file.Path

/** Usage: ResolverCheck <service dir> [file to print]. Resolves every name in every .graphql under the dir. */
object ResolverCheck {

    @JvmStatic
    fun main(args: Array<String>) {
        val root = Path.of(args[0])
        val printFile = args.getOrNull(1)
        val schemaTexts = readAll(root, ".graphqls")
        val schema = parseSchema(schemaTexts)
        val documents = readAll(root, ".graphql")

        val counts = mutableMapOf<Kind, Int>()
        val unresolved = sortedSetOf<String>()
        for ((path, text) in documents) {
            val print = printFile != null && path.endsWith(printFile)
            var depth = 0
            var paren = 0
            for (token in Lexer.tokenize(text)) {
                when (token.text) {
                    "{" -> depth++
                    "}" -> depth--
                    "(" -> paren++
                    ")" -> paren--
                }
                if (!token.isName) continue
                val target = DocumentContext.resolve(text, token.start + 1, schema)
                if (target == null) {
                    val selectionName = depth > 0 && paren == 0 && token.text != "on" && token.text != "__typename"
                    if (selectionName) unresolved += "${root.relativize(Path.of(path))}: ${token.text}"
                    continue
                }
                counts.merge(target.kind, 1, Int::plus)
                if (print) {
                    val where = target.def?.let { "schema:" + lineAt(schemaTexts.getValue(it.fileId), it.offset) } ?: ""
                    println("  %-28s %-9s %s".format(token.text, target.kind, where))
                }
            }
        }
        println(
            "${root.fileName}: ${documents.size} files, resolved ${counts[Kind.FIELD] ?: 0} fields, " +
                "${counts[Kind.TYPE] ?: 0} types, ${counts[Kind.FRAGMENT] ?: 0} fragment spreads; " +
                "unresolved selection names: ${unresolved.size}",
        )
        unresolved.take(15).forEach { println("   unresolved $it") }
    }
}
