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

package sap.commerce.toolset.impex.lang.folding

import com.intellij.lang.LanguageParserDefinitions
import com.intellij.openapi.editor.Document
import com.intellij.psi.PsiDocumentManager
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import sap.commerce.toolset.impex.ImpExLanguage
import sap.commerce.toolset.impex.ImpExParserDefinition
import sap.commerce.toolset.impex.psi.ImpExElementFactory
import sap.commerce.toolset.impex.psi.ImpExFile
import sap.commerce.toolset.impex.settings.ImpExFoldingSettings

class ImpExFoldingBuilderTest : BasePlatformTestCase() {

    private val settings: ImpExFoldingSettings
        get() = ImpExFoldingSettings.getInstance()

    private var smartFolding = true

    override fun setUp() {
        super.setUp()

        // plugin descriptors are not loaded for the module tests, the ImpEx language has to be registered manually
        LanguageParserDefinitions.INSTANCE.addExplicitExtension(ImpExLanguage, ImpExParserDefinition(), testRootDisposable)
        smartFolding = settings.useSmartFolding
    }

    override fun tearDown() {
        try {
            settings.useSmartFolding = smartFolding
        } finally {
            super.tearDown()
        }
    }

    fun `test simple folding folds the parameters of a header`() {
        settings.useSmartFolding = false

        assertEquals(listOf("(code)"), folded("INSERT_UPDATE Product;catalogVersion(code)"))
    }

    fun `test simple folding folds the modifiers of a header`() {
        settings.useSmartFolding = false

        assertEquals(listOf("[unique=true]"), folded("INSERT_UPDATE Product;code[unique=true]"))
    }

    fun `test simple folding does not create a region for a line break`() {
        settings.useSmartFolding = false

        assertEquals(emptyList<String>(), folded("INSERT_UPDATE Product;code\n;abc"))
    }

    fun `test regions of the same line share a group and regions of different lines do not`() {
        settings.useSmartFolding = false
        val text = "INSERT_UPDATE Product;a(code)[unique=true]\nINSERT_UPDATE Category;b(name)"
        val file: ImpExFile = ImpExElementFactory.createPhysicalFile(project, text)
        val document = checkNotNull(PsiDocumentManager.getInstance(project).getDocument(file))

        val groups = ImpExFoldingBuilder().buildFoldRegions(file, document, false).map { it.group }

        assertEquals(3, groups.size)
        assertSame(groups[0], groups[1])
        assertNotSame(groups[1], groups[2])
    }

    fun `test simple folding folds nested parameters as a single region`() {
        settings.useSmartFolding = false

        assertEquals(listOf("(catalog(id),version)"), folded("INSERT_UPDATE Product;catalogVersion(catalog(id),version)"))
    }

    fun `test simple folding folds every header independently`() {
        settings.useSmartFolding = false

        assertEquals(listOf("(code)", "(name)"), folded("INSERT_UPDATE Product;a(code)\nINSERT_UPDATE Category;b(name)"))
    }

    fun `test smart folding folds the parameters of a header`() {
        settings.useSmartFolding = true

        assertEquals(listOf("(catalog(id),version)"), folded("INSERT_UPDATE Product;catalogVersion(catalog(id),version)"))
    }

    fun `test smart folding folds a boolean attribute of a header`() {
        settings.useSmartFolding = true

        assertEquals(listOf("unique=true"), folded("INSERT_UPDATE Product;code[unique=true]"))
    }

    fun `test smart folding does not fold an attribute with a macro usage`() {
        settings.useSmartFolding = true

        assertEquals(emptyList<String>(), folded("\$value = true\nINSERT_UPDATE Product;code[unique=\$value]").filter { it == "unique=\$value" })
    }

    fun `test a file without foldable elements has no regions`() {
        settings.useSmartFolding = false

        assertEquals(emptyList<String>(), folded("INSERT_UPDATE Product;code"))
    }

    private fun folded(text: String): List<String> {
        val file: ImpExFile = ImpExElementFactory.createPhysicalFile(project, text)
        val document: Document = checkNotNull(PsiDocumentManager.getInstance(project).getDocument(file))

        return ImpExFoldingBuilder()
            .buildFoldRegions(file, document, false)
            .map { it.range.substring(text) }
    }
}
