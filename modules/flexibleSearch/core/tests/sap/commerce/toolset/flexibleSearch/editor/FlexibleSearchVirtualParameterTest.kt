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

package sap.commerce.toolset.flexibleSearch.editor

import com.intellij.psi.tree.IElementType
import sap.commerce.toolset.flexibleSearch.psi.FlexibleSearchTypes
import kotlin.test.Test
import kotlin.test.assertEquals

class FlexibleSearchVirtualParameterTest {

    @Test
    fun `an untyped number is emitted as it is`() {
        assertEquals("42", untyped("42").sqlValue)
    }

    @Test
    fun `an untyped boolean is emitted as it is`() {
        assertEquals("true", untyped("true").sqlValue)
    }

    @Test
    fun `an untyped text is quoted`() {
        assertEquals("'abc'", untyped("abc").sqlValue)
    }

    @Test
    fun `an untyped text doubles the quotes it contains`() {
        assertEquals("'it''s'", untyped("it's").sqlValue)
    }

    @Test
    fun `an untyped text which is already quoted is emitted as it is`() {
        assertEquals("'abc'", untyped("'abc'").sqlValue)
    }

    @Test
    fun `an untyped NULL is emitted as it is`() {
        assertEquals("NULL", untyped("NULL").sqlValue)
    }

    @Test
    fun `an untyped IN list renders every line as its own literal`() {
        assertEquals("1,'b','c'", untyped("1\n b \n\n'c'", FlexibleSearchTypes.IN_EXPRESSION).sqlValue)
    }

    @Test
    fun `a string IN list quotes every line`() {
        val parameter = FlexibleSearchVirtualParameter(name = "codes", operand = FlexibleSearchTypes.IN_EXPRESSION, rawType = "java.lang.String")
            .apply { rawValue = "a\nb" }

        assertEquals("'a','b'", parameter.sqlValue)
    }

    private fun untyped(value: String, operand: IElementType? = null) = FlexibleSearchVirtualParameter(name = "param", operand = operand)
        .apply { rawValue = value }
}
