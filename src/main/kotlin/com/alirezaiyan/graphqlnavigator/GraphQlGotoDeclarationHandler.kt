package com.alirezaiyan.graphqlnavigator

import com.intellij.codeInsight.navigation.actions.GotoDeclarationHandler
import com.intellij.openapi.editor.Document
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.roots.ProjectFileIndex
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.openapi.vfs.VirtualFileVisitor
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiManager
import java.util.concurrent.ConcurrentHashMap

/**
 * Cmd+click in .graphql files:
 * `...Fragment` → its `fragment Fragment on` definition,
 * a field → its definition in the schema (.graphqls), `on Type` → the type in the schema.
 * In schema files: a type or field definition → its usages; a type reference → the type.
 */
class GraphQlGotoDeclarationHandler : GotoDeclarationHandler {

    override fun getGotoDeclarationTargets(source: PsiElement?, offset: Int, editor: Editor): Array<PsiElement>? {
        val file = source?.containingFile ?: return null
        val vFile = file.virtualFile ?: return null
        if (!isSchema(vFile) && !isDocument(vFile)) return null

        val project = file.project
        val root = searchRoot(project, vFile) ?: return null
        val text = editor.document.charsSequence
        val targets = if (isSchema(vFile)) {
            schemaTargets(project, root, vFile, text, offset)
        } else {
            documentTargets(project, root, text, offset)
        }
        return targets.takeIf { it.isNotEmpty() }?.toTypedArray()
    }

    private fun documentTargets(project: Project, root: VirtualFile, text: CharSequence, offset: Int): List<PsiElement> {
        val target = DocumentContext.resolve(text, offset, schemaFor(root)) ?: return emptyList()
        return if (target.kind == Kind.FRAGMENT) {
            findFragmentDefinitions(project, root, target.name)
        } else {
            elementAt(project, target.def)
        }
    }

    /**
     * On a type or field definition, its usages (the IDE shows a chooser when there are several);
     * on a type reference, the type's definition.
     */
    private fun schemaTargets(
        project: Project,
        root: VirtualFile,
        schemaFile: VirtualFile,
        text: CharSequence,
        offset: Int,
    ): List<PsiElement> {
        val tokens = Lexer.tokenize(text)
        val token = tokens.getOrNull(Lexer.nameIndexAt(tokens, offset)) ?: return emptyList()
        val schema = schemaFor(root)
        val symbol = schema.symbolAt(schemaFile.url, token.start) ?: return elementAt(project, schema.type(token.text))

        val documentFiles = collect(root, ::isDocument)
        val schemaFiles = collect(root, ::isSchema)
        val byUrl = (documentFiles + schemaFiles).associateBy { it.url }
        return Usages.find(schema, symbol, texts(documentFiles), texts(schemaFiles))
            .mapNotNull { usageAt(project, byUrl[it.fileId], it.offset) }
    }

    /** The usage labelled "File.graphql:line" with that line's code, so the popup shows files, not modules. */
    private fun usageAt(project: Project, file: VirtualFile?, offset: Int): PsiElement? {
        if (file == null) return null
        val anchor = elementAt(project, file, offset).firstOrNull() ?: return null
        val document = documentOf(file) ?: return null
        val line = document.getLineNumber(offset)
        val code = document.charsSequence
            .subSequence(document.getLineStartOffset(line), document.getLineEndOffset(line))
            .toString()
            .trim()
        val preview = if (code.length > MAX_LINE_PREVIEW) code.take(MAX_LINE_PREVIEW) + "…" else code
        return UsageElement(anchor, file, offset, "${file.name}:${line + 1}", preview)
    }

    private fun texts(files: List<VirtualFile>): Map<String, CharSequence> = buildMap {
        for (file in files) documentOf(file)?.let { put(file.url, it.charsSequence) }
    }

    /** Nearest ancestor folder holding a schema or GraphQL config, else the content root. */
    private fun searchRoot(project: Project, file: VirtualFile): VirtualFile? {
        val contentRoot = ProjectFileIndex.getInstance(project).getContentRootForFile(file)
        for (dir in generateSequence(file.parent) { it.parent }) {
            if (ROOT_MARKERS.any { dir.findChild(it) != null }) return dir
            if (dir == contentRoot) break
        }
        return contentRoot
    }

    /** Schema parsed from every .graphqls (and schema.graphql) under root, re-parsed only when one changes. */
    private fun schemaFor(root: VirtualFile): SchemaIndex {
        val files = collect(root, ::isSchema)
        val stamp = files.fold(files.size.toLong()) { acc, file ->
            acc * 31 + (documentOf(file)?.modificationStamp ?: 0L) + file.url.hashCode()
        }
        schemas[root.url]?.takeIf { it.stamp == stamp }?.let { return it.index }

        val index = SchemaIndex()
        for (file in files) documentOf(file)?.let { index.parse(file.url, it.charsSequence) }
        schemas[root.url] = CachedSchema(stamp, index)
        return index
    }

    private fun findFragmentDefinitions(project: Project, root: VirtualFile, name: String): List<PsiElement> {
        val definition = Regex("""\bfragment\s+(${Regex.escape(name)})\s+on\b""")
        return collect(root, ::isDocument).flatMap { file ->
            val match = documentOf(file)?.let { definition.find(it.charsSequence) } ?: return@flatMap emptyList()
            elementAt(project, file, match.groups[1]!!.range.first)
        }
    }

    private fun elementAt(project: Project, def: SchemaIndex.Def?): List<PsiElement> {
        if (def == null) return emptyList()
        return elementAt(project, VirtualFileManager.getInstance().findFileByUrl(def.fileId), def.offset)
    }

    private fun elementAt(project: Project, file: VirtualFile?, offset: Int): List<PsiElement> {
        val psiFile = file?.let { PsiManager.getInstance(project).findFile(it) }
        return listOfNotNull(psiFile?.findElementAt(offset))
    }

    private fun collect(root: VirtualFile, accept: (VirtualFile) -> Boolean): List<VirtualFile> {
        val result = mutableListOf<VirtualFile>()
        VfsUtilCore.visitChildrenRecursively(root, object : VirtualFileVisitor<Any>() {
            override fun visitFile(file: VirtualFile): Boolean {
                if (file.isDirectory) {
                    return file == root || !(file.name.startsWith(".") || file.name in SKIPPED_DIRS)
                }
                if (accept(file)) result += file
                return true
            }
        })
        return result
    }

    private fun documentOf(file: VirtualFile): Document? = FileDocumentManager.getInstance().getDocument(file)

    private fun isSchema(file: VirtualFile): Boolean = file.hasExtension(SCHEMA_EXTENSIONS) || file.name == "schema.graphql"

    private fun isDocument(file: VirtualFile): Boolean = file.hasExtension(DOCUMENT_EXTENSIONS) && !isSchema(file)

    private fun VirtualFile.hasExtension(extensions: Set<String>): Boolean =
        extension?.lowercase()?.let { it in extensions } == true

    private data class CachedSchema(val stamp: Long, val index: SchemaIndex)

    private companion object {
        val DOCUMENT_EXTENSIONS = setOf("graphql", "gql")
        val SCHEMA_EXTENSIONS = setOf("graphqls")
        val ROOT_MARKERS = setOf(
            "schema.graphqls", "schema.graphql", "schema.json",
            "graphql.config.yml", "graphql.config.yaml", "graphql.config.json",
            ".graphqlrc", ".graphqlrc.yml", ".graphqlrc.yaml", ".graphqlconfig",
        )
        val SKIPPED_DIRS = setOf("build", "node_modules")
        const val MAX_LINE_PREVIEW = 80

        val schemas = ConcurrentHashMap<String, CachedSchema>()
    }
}
