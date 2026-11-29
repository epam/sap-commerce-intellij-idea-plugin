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

/**
 * The properties of the project together with their keys, which are read once, as reading of a key of a property is backed by the PSI.
 */
internal class PropertiesSnapshot(val properties: List<IProperty>) {

    private val keyed: List<Pair<String, IProperty>> = properties.mapNotNull { property -> property.key?.let { it to property } }

    fun withKeyContaining(query: String): List<IProperty> = keyed
        .filter { (key, _) -> key.contains(query) }
        .map { it.second }

    /**
     * The property with the longest key out of the keys, which are a part of the [query], the last one wins if the keys are of the same length.
     */
    fun withLongestKeyContainedIn(query: String): IProperty? = keyed
        .filter { (key, _) -> query.contains(key) || query.isBlank() }
        .reduceOrNull { one, two -> if (one.first.length > two.first.length) one else two }
        ?.second

    companion object {
        val EMPTY = PropertiesSnapshot(emptyList())
    }
}
