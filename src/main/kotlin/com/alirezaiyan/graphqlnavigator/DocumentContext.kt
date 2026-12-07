package com.alirezaiyan.graphqlnavigator

internal enum class Kind { FRAGMENT, FIELD, TYPE }

/** What a name refers to. For [Kind.FRAGMENT] the definition is looked up by the caller, so [def] is null. */
internal data class Target(val kind: Kind, val name: String, val def: SchemaIndex.Def?)

/** Works out what names in an executable document (.graphql) refer to in the schema. */
internal object DocumentContext {

    /** Tokens after which the next name continues the current selection instead of starting a new one. */
    private val CONNECTORS = setOf(":", "@", "on", "...")

    fun resolve(text: CharSequence, offset: Int, schema: SchemaIndex): Target? {
        val tokens = Lexer.tokenize(text)
        val index = Lexer.nameIndexAt(tokens, offset)
        if (index < 0) return null
        var found: Target? = null
        scan(tokens, schema) { k, _, target ->
            if (k == index) found = target
            k < index
        }
        return found
    }

    /**
     * Single pass over the document, tracking the type of each selection set.
     * [visit] is called for every name token, in order; return false to stop.
     */
    fun scan(t: List<Token>, schema: SchemaIndex, visit: (index: Int, token: Token, target: Target?) -> Boolean) {
        val typeStack = mutableListOf<String?>()
        val item = mutableListOf<String>()
        var paren = 0
        for ((k, x) in t.withIndex()) {
            if (x.isName && !visit(k, x, classify(t, k, typeStack, item, paren, schema))) return
            if (paren > 0) {
                if (x.text == "(") paren++ else if (x.text == ")") paren--
                continue
            }
            when (x.text) {
                "(" -> paren++
                "{" -> {
                    typeStack += if (typeStack.isEmpty()) topLevelType(item, schema) else childType(item, typeStack.last(), schema)
                    item.clear()
                }
                "}" -> {
                    typeStack.removeLastOrNull()
                    item.clear()
                }
                ":", "@" -> item += x.text
                "..." -> {
                    item.clear()
                    item += x.text
                }
                else -> if (x.isName) {
                    if (typeStack.isNotEmpty() && item.isNotEmpty() && item.last() !in CONNECTORS) item.clear()
                    item += x.text
                }
            }
        }
    }

    /** What the name token at k refers to, given the state before it. */
    private fun classify(
        t: List<Token>,
        k: Int,
        typeStack: List<String?>,
        item: List<String>,
        paren: Int,
        schema: SchemaIndex,
    ): Target? {
        val name = t[k].text
        if (paren > 0) {
            // Variable definitions: query Op($input: SomeInput!, $ids: [ID!])
            val variableType = typeStack.isEmpty() && (t[k - 1].text == ":" || t[k - 1].text == "[")
            return if (variableType) typeTarget(name, schema) else null
        }

        val previous = item.lastOrNull()
        if (typeStack.isEmpty()) return if (previous == "on") typeTarget(name, schema) else null
        return when (previous) {
            "..." -> if (name == "on") null else Target(Kind.FRAGMENT, name, null)
            "on" -> typeTarget(name, schema)
            "@" -> null
            else -> {
                val isAlias = previous != ":" && t.getOrNull(k + 1)?.text == ":" && t.getOrNull(k + 2)?.isName == true
                val fieldName = if (isAlias) t[k + 2].text else name
                schema.field(typeStack.last(), fieldName)?.let { Target(Kind.FIELD, fieldName, it.def) }
            }
        }
    }

    private fun topLevelType(item: List<String>, schema: SchemaIndex): String? {
        val first = item.firstOrNull() ?: return schema.rootType("query") // anonymous "{ ... }" query
        if (first != "fragment") return schema.rootType(first)
        val on = item.indexOf("on")
        return if (on >= 0) item.getOrNull(on + 1) else null
    }

    private fun childType(item: List<String>, parent: String?, schema: SchemaIndex): String? {
        val first = item.firstOrNull() ?: return null
        if (first == "...") return if (item.size >= 3 && item[1] == "on") item[2] else parent
        val fieldName = if (item.size >= 3 && item[1] == ":") item[2] else first
        return schema.field(parent, fieldName)?.type
    }

    private fun typeTarget(name: String, schema: SchemaIndex): Target? =
        schema.type(name)?.let { Target(Kind.TYPE, name, it) }
}
