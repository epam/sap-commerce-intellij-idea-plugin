/*
 * This file is part of "SAP Commerce Developers Toolset" plugin for IntelliJ IDEA.
 * Copyright (C) 2019-2026 EPAM Systems <hybrisideaplugin@epam.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */

package sap.commerce.toolset.impex.psi.references

import com.intellij.lang.LanguageParserDefinitions
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import sap.commerce.toolset.impex.ImpExLanguage
import sap.commerce.toolset.impex.ImpExParserDefinition
import sap.commerce.toolset.impex.psi.ImpExElementFactory
import sap.commerce.toolset.impex.psi.ImpExFile
import sap.commerce.toolset.impex.psi.ImpExMacroUsageDec
import sap.commerce.toolset.impex.psi.ImpExPossibleMacroUsageDec

class ImpExMacroReferenceTest : BasePlatformTestCase() {

    override fun setUp() {
        super.setUp()

        // plugin descriptors are not loaded for the module tests, the ImpEx language has to be registered manually
        LanguageParserDefinitions.INSTANCE.addExplicitExtension(ImpExLanguage, ImpExParserDefinition(), testRootDisposable)
    }

    fun `test macro usage is resolved to the declaration above it`() {
        val file = file("\$macro = abc\nINSERT_UPDATE Product;code\n;\$macro")

        val target = checkNotNull(resolveLastUsage(file))

        assertEquals(file.text.indexOf("\$macro"), target.textRange.startOffset)
    }

    fun `test macro usage is not resolved to the declaration below it`() {
        val file = file("INSERT_UPDATE Product;code\n;\$macro\n\$macro = abc")

        assertNull(resolveFirstUsage(file))
    }

    fun `test macro usage is resolved to the closest declaration above it`() {
        val text = "\$macro = first\n\$macro = second\nINSERT_UPDATE Product;code\n;\$macro"
        val file = file(text)

        val target = checkNotNull(resolveLastUsage(file))

        assertEquals(text.lastIndexOf("\$macro = second"), target.textRange.startOffset)
    }

    fun `test macro usage is resolved to the declaration with the matching name`() {
        val text = "\$macro = short\n\$macroLong = long\nINSERT_UPDATE Product;code\n;\$macroLong"
        val file = file(text)

        val target = checkNotNull(resolveLastUsage(file))

        assertEquals(text.indexOf("\$macroLong"), target.textRange.startOffset)
    }

    fun `test macro declarations of the file are listed in the order of the declaration`() {
        val file = file("\$first = 1\nINSERT_UPDATE Product;code\n;abc\n\$second = 2")

        assertEquals(listOf("\$first", "\$second"), file.getMacroDeclarations().map { it.macroNameDec.text })
    }

    fun `test macro declarations are reused until the file is changed`() {
        val file = file("\$first = 1\nINSERT_UPDATE Product;code\n;abc")

        assertSame(file.getMacroDeclarations(), file.getMacroDeclarations())
    }

    fun `test macro declarations are recalculated when the file is changed`() {
        val file = file("\$first = 1\nINSERT_UPDATE Product;code\n;abc")
        val before = file.getMacroDeclarations()

        val document = checkNotNull(PsiDocumentManager.getInstance(project).getDocument(file))
        WriteCommandAction.runWriteCommandAction(project) {
            document.insertString(0, "\$added = 0\n")
            PsiDocumentManager.getInstance(project).commitDocument(document)
        }

        assertEquals(listOf("\$added", "\$first"), file.getMacroDeclarations().map { it.macroNameDec.text })
        assertEquals(1, before.size)
    }

    private fun file(text: String): ImpExFile = ImpExElementFactory.createPhysicalFile(project, text)

    // the lexer treats a macro as a possible usage until a declaration of it precedes the usage
    private fun usages(file: ImpExFile) = PsiTreeUtil.collectElements(file) { it is ImpExMacroUsageDec || it is ImpExPossibleMacroUsageDec }
        .toList()

    private fun resolveFirstUsage(file: ImpExFile) = resolve(usages(file).first())

    private fun resolveLastUsage(file: ImpExFile) = resolve(usages(file).last())

    private fun resolve(usage: PsiElement) = usage.references
        .filterIsInstance<ImpExMacroReference>()
        .firstNotNullOfOrNull { it.resolve() }
}
