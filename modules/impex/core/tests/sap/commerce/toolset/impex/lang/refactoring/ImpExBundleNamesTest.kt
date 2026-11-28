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
package sap.commerce.toolset.impex.lang.refactoring

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ImpExBundleNamesTest {

    @Test
    fun `base file name is replaced and extension is kept`() {
        assertEquals("bar.impex", ImpExBundleNames.renamedFileName("foo.impex", "foo", "bar"))
    }

    @Test
    fun `language suffix is kept when the base name is replaced`() {
        assertEquals("bar_en.impex", ImpExBundleNames.renamedFileName("foo_en.impex", "foo", "bar"))
    }

    @Test
    fun `language and country suffix is kept when the base name is replaced`() {
        assertEquals("bar_de_DE.impex", ImpExBundleNames.renamedFileName("foo_de_DE.impex", "foo", "bar"))
    }

    @Test
    fun `base name containing dots is replaced as a whole`() {
        assertEquals("bar_en.impex", ImpExBundleNames.renamedFileName("foo.test_en.impex", "foo.test", "bar"))
    }

    @Test
    fun `base name containing underscores is replaced as a whole`() {
        assertEquals("bar_fr.impex", ImpExBundleNames.renamedFileName("foo_bar_fr.impex", "foo_bar", "bar"))
    }

    @Test
    fun `no new name is produced when the file does not start with the old base name`() {
        assertNull(ImpExBundleNames.renamedFileName("other_en.impex", "foo", "bar"))
    }
}
