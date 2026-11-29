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

package sap.commerce.toolset.impex.codeInspection

import com.intellij.codeInspection.InspectionManager
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.lang.LanguageParserDefinitions
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import sap.commerce.toolset.impex.ImpExLanguage
import sap.commerce.toolset.impex.ImpExParserDefinition
import sap.commerce.toolset.impex.psi.ImpExElementFactory
import sap.commerce.toolset.impex.psi.ImpExFullHeaderParameter
import sap.commerce.toolset.impex.psi.ImpExHeaderLine

/**
 * The inspection itself resolves the `unique` modifier through the Type System, which is not computed in the module tests,
 * so the data table is built the same way the inspection does it, but the key columns are detected by the modifier text.
 */
class ImpExNoUniqueValueInspectionTest : BasePlatformTestCase() {

    override fun setUp() {
        super.setUp()

        // plugin descriptors are not loaded for the module tests, the ImpEx language has to be registered manually
        LanguageParserDefinitions.INSTANCE.addExplicitExtension(ImpExLanguage, ImpExParserDefinition(), testRootDisposable)
    }

    fun `test rows with different keys have no problems`() {
        assertEquals(emptyList<String>(), analyze("INSERT_UPDATE Product;code[unique=true];name\n;a;first\n;b;second"))
    }

    fun `test the value overridden by a row with the same key is reported`() {
        val problems = analyze("INSERT_UPDATE Product;code[unique=true];name\n;a;first\n;a;second")

        assertTrue(problems.toString(), problems.contains("first: This value is overridden by a value below"))
    }

    fun `test the value overriding a row with the same key is reported`() {
        val problems = analyze("INSERT_UPDATE Product;code[unique=true];name\n;a;first\n;a;second")

        assertTrue(problems.toString(), problems.contains("second: This value will override the value above"))
    }

    fun `test an empty value of a row with the same key is not reported`() {
        assertEquals(emptyList<String>(), analyze("INSERT_UPDATE Product;code[unique=true];name\n;a;first\n;a;"))
    }

    fun `test rows with the same key in different columns do not override each other`() {
        val text = "INSERT_UPDATE Product;code[unique=true];name;description\n;a;first;\n;a;;second"

        assertEquals(emptyList<String>(), analyze(text))
    }

    fun `test rows with the same key are compared across the header lines of the same type`() {
        val text = "INSERT_UPDATE Product;code[unique=true];name\n;a;first\n\nINSERT_UPDATE Product;code[unique=true];name\n;a;second"

        val problems = analyze(text)

        assertTrue(problems.toString(), problems.contains("first: This value is overridden by a value below"))
        assertTrue(problems.toString(), problems.contains("second: This value will override the value above"))
    }

    fun `test rows with the same key of different header lines are not compared`() {
        val text = "INSERT_UPDATE Product;code[unique=true];name\n;a;first\n\nINSERT_UPDATE Product;code[unique=true];description\n;a;second"

        assertEquals(emptyList<String>(), analyze(text))
    }

    fun `test the append mode values are not reported`() {
        val problems = analyze("INSERT_UPDATE Product;code[unique=true];name[mode=append]\n;a;first\n;a;second")

        assertEquals(emptyList<String>(), problems)
    }

    fun `test the first and the last of three rows with the same key are reported`() {
        val problems = analyze("INSERT_UPDATE Product;code[unique=true];name\n;a;first\n;a;second\n;a;third")

        assertTrue(problems.toString(), problems.any { it.startsWith("first:") })
        assertTrue(problems.toString(), problems.any { it.startsWith("third:") })
    }

    fun `test the value of another row with a different key is not reported`() {
        val problems = analyze("INSERT_UPDATE Product;code[unique=true];name\n;a;first\n;b;other\n;a;second")

        assertFalse(problems.toString(), problems.any { it.startsWith("other:") })
    }

    private fun analyze(text: String): List<String> {
        val file = ImpExElementFactory.createPhysicalFile(project, text)
        val holder = ProblemsHolder(InspectionManager.getInstance(project), file, true)

        PsiTreeUtil.getChildrenOfType(file, ImpExHeaderLine::class.java)
            ?.filter { it.fullHeaderType != null }
            ?.groupBy { header -> "${header.fullHeaderType?.text}|${header.fullHeaderParameterList.filter { it.isKey() }.joinToString { it.text }}" }
            ?.forEach { (_, headerLines) ->
                val parameters = headerLines.flatMap { it.fullHeaderParameterList }
                val keyParameters = parameters.filter { it.isKey() }
                if (keyParameters.isEmpty()) return@forEach

                val notKeyParameters = parameters.filterNot { it.isKey() }
                val attributes = notKeyParameters.map { it.text }.distinct()
                val dataMap = keyParameters
                    .groupBy { it.anyHeaderParameterName.text }
                    .entries
                    .associate { (name, group) -> name to group.flatMap { it.valueGroups }.map { it.value } }

                if (attributes.isEmpty()) createDataTable(dataMap, keyParameters.map { it.text }.distinct(), keyParameters).analyze(holder)
                else createDataTable(dataMap, attributes, notKeyParameters).analyze(holder)
            }

        return holder.results
            .map { "${it.psiElement.text.replace(";", "").trim()}: ${it.descriptionTemplate}" }
            .sorted()
    }

    private fun ImpExFullHeaderParameter.isKey() = modifiersList
        .flatMap { it.attributeList }
        .any { it.anyAttributeName.text == "unique" && it.anyAttributeValue?.text == "true" }
}
