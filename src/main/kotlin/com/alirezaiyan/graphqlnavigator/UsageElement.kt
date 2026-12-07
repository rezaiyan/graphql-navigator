package com.alirezaiyan.graphqlnavigator

import com.intellij.ide.util.PsiNavigationSupport
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.impl.FakePsiElement
import javax.swing.Icon

/**
 * A usage shown in the "Choose Declaration" popup as "File.graphql:14  assets(input: $input) {"
 * instead of the bare token, navigating to the exact offset.
 */
internal class UsageElement(
    private val anchor: PsiElement,
    private val file: VirtualFile,
    private val offset: Int,
    private val label: String,
    private val line: String,
) : FakePsiElement() {

    override fun getParent(): PsiElement? = anchor.parent

    override fun getContainingFile(): PsiFile? = anchor.containingFile

    override fun getProject(): Project = anchor.project

    override fun getNavigationElement(): PsiElement = anchor

    override fun getTextRange(): TextRange? = anchor.textRange

    override fun getTextOffset(): Int = offset

    override fun isValid(): Boolean = anchor.isValid

    override fun getName(): String = label

    override fun getPresentableText(): String = label

    override fun getLocationString(): String = line

    override fun getIcon(open: Boolean): Icon? = anchor.containingFile?.getIcon(0)

    override fun canNavigate(): Boolean = file.isValid

    override fun navigate(requestFocus: Boolean) {
        PsiNavigationSupport.getInstance().createNavigatable(project, file, offset).navigate(requestFocus)
    }
}
