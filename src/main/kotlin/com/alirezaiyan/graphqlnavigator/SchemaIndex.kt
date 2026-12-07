package com.alirezaiyan.graphqlnavigator

/** Type and field definitions (with positions) parsed from SDL files. */
internal class SchemaIndex {

    /** A position in a schema file; fileId is whatever the caller passed to [parse]. */
    data class Def(val fileId: String, val offset: Int)

    data class Field(val def: Def, val type: String)

    /** A schema definition: a type ("Asset") or a field ("Asset.name"). */
    data class Symbol(val kind: Kind, val name: String, val def: Def)

    private val types = HashMap<String, Def>()
    private val fields = HashMap<String, MutableMap<String, Field>>()
    private val roots = hashMapOf("query" to "Query", "mutation" to "Mutation", "subscription" to "Subscription")

    fun type(name: String?): Def? = name?.let { types[it] }

    fun field(type: String?, field: String): Field? = type?.let { fields[it]?.get(field) }

    fun rootType(operation: String): String? = roots[operation]

    /** The type or field whose definition name starts at offset in fileId, or null. */
    fun symbolAt(fileId: String, offset: Int): Symbol? {
        for ((name, def) in types) {
            if (def.isAt(fileId, offset)) return Symbol(Kind.TYPE, name, def)
        }
        for ((type, typeFields) in fields) {
            for ((name, field) in typeFields) {
                if (field.def.isAt(fileId, offset)) return Symbol(Kind.FIELD, "$type.$name", field.def)
            }
        }
        return null
    }

    fun parse(fileId: String, text: CharSequence) {
        val t = Lexer.tokenize(text)
        var i = 0
        while (i < t.size) {
            val token = t[i]
            val next = t.getOrNull(i + 1)
            val previous = t.getOrNull(i - 1)
            i = when {
                token.text == "schema" && next?.text == "{" -> parseSchemaBlock(t, i + 2)
                token.isName && token.text in TYPE_KEYWORDS && next?.isName == true && previous?.text != "@" -> {
                    if (previous?.text != "extend") types.putIfAbsent(next.text, Def(fileId, next.start))
                    val body = findBody(t, i + 2)
                    when {
                        body < 0 -> i + 2
                        token.text in FIELD_CONTAINERS -> parseFields(t, body + 1, next.text, fileId)
                        else -> skipBalanced(t, body)
                    }
                }
                else -> i + 1
            }
        }
    }

    private fun parseFields(t: List<Token>, from: Int, typeName: String, fileId: String): Int {
        val typeFields = fields.getOrPut(typeName) { HashMap() }
        var fieldName: Token? = null
        var afterColon = false
        var directive = false
        var j = from
        while (j < t.size) {
            val x = t[j]
            when {
                x.text == "}" -> return j + 1
                x.text == "(" -> {
                    j = skipBalanced(t, j)
                    continue
                }
                x.text == "=" -> {
                    j = skipValue(t, j + 1)
                    continue
                }
                x.text == "@" -> directive = true
                x.text == ":" -> afterColon = fieldName != null
                x.isName -> when {
                    directive -> directive = false
                    afterColon -> {
                        val name = checkNotNull(fieldName)
                        typeFields.putIfAbsent(name.text, Field(Def(fileId, name.start), x.text))
                        afterColon = false
                        fieldName = null
                    }
                    else -> fieldName = x
                }
            }
            j++
        }
        return j
    }

    private fun parseSchemaBlock(t: List<Token>, from: Int): Int {
        var j = from
        while (j < t.size && t[j].text != "}") {
            if (j + 2 < t.size && t[j].isName && t[j + 1].text == ":" && t[j + 2].isName) {
                roots[t[j].text] = t[j + 2].text
                j += 3
            } else {
                j++
            }
        }
        return j + 1
    }

    private fun Def.isAt(fileId: String, offset: Int) = this.offset == offset && this.fileId == fileId

    private companion object {
        val TYPE_KEYWORDS = setOf("type", "interface", "input", "enum", "union", "scalar")
        val FIELD_CONTAINERS = setOf("type", "interface", "input")
        val TOP_LEVEL = setOf("type", "interface", "input", "enum", "union", "scalar", "schema", "extend", "directive")
        val CONTINUATION = setOf("@", "=", "|", "&", ":", "on", "implements")

        /** Index of the "{" opening this definition's body, or -1 when the definition has none. */
        fun findBody(t: List<Token>, from: Int): Int {
            var paren = 0
            for (j in from until t.size) {
                val x = t[j]
                when {
                    x.text == "(" -> paren++
                    x.text == ")" -> paren--
                    paren > 0 -> Unit
                    x.text == "{" -> return j
                    x.isName && x.text in TOP_LEVEL && t[j - 1].text !in CONTINUATION -> return -1
                }
            }
            return -1
        }

        fun skipValue(t: List<Token>, j: Int): Int = when {
            j >= t.size -> j
            t[j].text == "[" || t[j].text == "{" -> skipBalanced(t, j)
            else -> j + 1
        }

        /** From an opening bracket at [open], returns the index after its matching close. */
        fun skipBalanced(t: List<Token>, open: Int): Int {
            var depth = 0
            for (j in open until t.size) {
                when (t[j].text) {
                    "(", "[", "{" -> depth++
                    ")", "]", "}" -> depth--
                }
                if (depth == 0) return j + 1
            }
            return t.size
        }
    }
}
