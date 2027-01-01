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

package sap.commerce.toolset.flexibleSearch.transform

import com.intellij.lang.LanguageParserDefinitions
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import kotlinx.coroutines.runBlocking
import sap.commerce.toolset.flexibleSearch.FlexibleSearchLanguage
import sap.commerce.toolset.flexibleSearch.FlexibleSearchParserDefinition
import sap.commerce.toolset.flexibleSearch.psi.FlexibleSearchElementFactory

class FxSQueryAnalyzerConditionsTest : BasePlatformTestCase() {

    override fun setUp() {
        super.setUp()
        LanguageParserDefinitions.INSTANCE.addExplicitExtension(FlexibleSearchLanguage, FlexibleSearchParserDefinition(), testRootDisposable)
    }

    fun `test attribute compared with = is unique`() =
        assertEquals(setOf("code"), analyze("SELECT {p.code} FROM {Product AS p} WHERE {p.code} = 'a'").uniqueAttributeNames)

    fun `test attribute compared with == is unique`() =
        assertEquals(setOf("code"), analyze("SELECT {p.code} FROM {Product AS p} WHERE {p.code} == 'a'").uniqueAttributeNames)

    fun `test attribute compared with not equal is not unique`() =
        assertEquals(emptySet<String>(), analyze("SELECT {p.code} FROM {Product AS p} WHERE {p.code} <> 'a'").uniqueAttributeNames)

    fun `test attribute compared with != is not unique`() =
        assertEquals(emptySet<String>(), analyze("SELECT {p.code} FROM {Product AS p} WHERE {p.code} != 'a'").uniqueAttributeNames)

    fun `test joined attribute compared with = provides the exported value`() =
        assertEquals(listOf("Online"), analyze("$JOIN_QUERY WHERE {cv.version} = 'Online'").joinUniqueColumns.map { it.constantValue })

    fun `test joined attribute compared with not equal does not provide the exported value`() =
        assertEquals(emptyList<String>(), analyze("$JOIN_QUERY WHERE {cv.version} <> 'Staged'").joinUniqueColumns.map { it.constantValue })

    fun `test joined attribute compared with = provides the natural key`() =
        assertEquals(mapOf("catalogversion" to "version"), analyze("$JOIN_QUERY WHERE {cv.version} = 'Online'").joinNaturalKeyByAttr)

    fun `test joined attribute compared with not equal does not provide the natural key`() =
        assertEquals(emptyMap<String, String>(), analyze("$JOIN_QUERY WHERE {cv.version} <> 'Staged'").joinNaturalKeyByAttr)

    private fun analyze(query: String) = runBlocking {
        FxSQueryAnalyzer.analyze(FlexibleSearchElementFactory.createFile(project, query), listOf("code"))
    }

    companion object {
        private const val JOIN_QUERY = "SELECT {p.code} FROM {Product AS p JOIN CatalogVersion AS cv ON {cv.pk} = {p.catalogVersion}}"
    }
}
