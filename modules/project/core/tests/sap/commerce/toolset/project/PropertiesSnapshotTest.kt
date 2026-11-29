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

package sap.commerce.toolset.project

import com.intellij.lang.properties.IProperty
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

class PropertiesSnapshotTest {

    @Test
    fun `properties with a key containing the query are found`() {
        val impex = property("impex.header.replacement.1")
        val lang = property("lang.packs")
        val snapshot = PropertiesSnapshot(listOf(impex, lang))

        assertEquals(listOf(impex), snapshot.withKeyContaining("impex.header"))
    }

    @Test
    fun `no properties are found when no key contains the query`() {
        val snapshot = PropertiesSnapshot(listOf(property("lang.packs")))

        assertEquals(emptyList(), snapshot.withKeyContaining("impex"))
    }

    @Test
    fun `properties without a key are never found by the query`() {
        val snapshot = PropertiesSnapshot(listOf(property(null), property("impex.header")))

        assertEquals(1, snapshot.withKeyContaining("impex").size)
    }

    @Test
    fun `the order of the properties is preserved`() {
        val first = property("impex.b")
        val second = property("impex.a")
        val snapshot = PropertiesSnapshot(listOf(first, second))

        assertEquals(listOf(first, second), snapshot.withKeyContaining("impex"))
    }

    @Test
    fun `property with the key contained in the query is found`() {
        val lang = property("lang.packs")
        val snapshot = PropertiesSnapshot(listOf(property("other"), lang))

        assertSame(lang, snapshot.withLongestKeyContainedIn("lang.packs"))
    }

    @Test
    fun `the longest key contained in the query wins`() {
        val short = property("lang")
        val long = property("lang.packs")
        val snapshot = PropertiesSnapshot(listOf(short, long))

        assertSame(long, snapshot.withLongestKeyContainedIn("lang.packs.extra"))
    }

    @Test
    fun `the longest key wins regardless of the order of the properties`() {
        val short = property("lang")
        val long = property("lang.packs")
        val snapshot = PropertiesSnapshot(listOf(long, short))

        assertSame(long, snapshot.withLongestKeyContainedIn("lang.packs.extra"))
    }

    @Test
    fun `the last property wins when the keys are of the same length`() {
        val first = property("abcd")
        val second = property("wxyz")
        val snapshot = PropertiesSnapshot(listOf(first, second))

        assertSame(second, snapshot.withLongestKeyContainedIn("abcd.wxyz"))
    }

    @Test
    fun `no property is found when no key is contained in the query`() {
        val snapshot = PropertiesSnapshot(listOf(property("lang.packs")))

        assertNull(snapshot.withLongestKeyContainedIn("impex"))
    }

    @Test
    fun `no property is found in the empty snapshot`() {
        assertNull(PropertiesSnapshot.EMPTY.withLongestKeyContainedIn("impex"))
    }

    @Test
    fun `the key of a property is read once`() {
        var reads = 0
        val snapshot = PropertiesSnapshot(listOf(property("lang.packs") { reads++ }))

        snapshot.withKeyContaining("lang")
        snapshot.withKeyContaining("packs")
        snapshot.withLongestKeyContainedIn("lang.packs")

        assertEquals(1, reads)
    }

    private fun property(key: String?, onKeyRead: () -> Unit = {}): IProperty = Proxy.newProxyInstance(
        IProperty::class.java.classLoader,
        arrayOf(IProperty::class.java)
    ) { proxy, method, args ->
        when (method.name) {
            "getKey" -> {
                onKeyRead()
                key
            }

            "hashCode" -> System.identityHashCode(proxy)
            "equals" -> proxy === args?.firstOrNull()
            "toString" -> "IProperty($key)"
            else -> null
        }
    } as IProperty
}
