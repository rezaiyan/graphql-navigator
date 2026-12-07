package com.alirezaiyan.graphqlnavigator

import java.nio.file.Files
import java.nio.file.Path

/** Every file under [root] whose path ends with [suffix], as path → text, sorted by path. */
internal fun readAll(root: Path, suffix: String): Map<String, String> =
    Files.walk(root).use { paths -> paths.filter { it.toString().endsWith(suffix) }.sorted().toList() }
        .associate { it.toString() to Files.readString(it) }

internal fun parseSchema(files: Map<String, String>): SchemaIndex =
    SchemaIndex().apply { files.forEach { (fileId, text) -> parse(fileId, text) } }

/** "line  code" for the line of [text] that contains [offset]. */
internal fun lineAt(text: String, offset: Int): String {
    val start = text.lastIndexOf('\n', offset) + 1
    val end = text.indexOf('\n', offset).let { if (it < 0) text.length else it }
    val line = text.substring(0, offset).count { it == '\n' } + 1
    return "$line  ${text.substring(start, end).trim()}"
}
