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

package sap.commerce.toolset.project.configurator

import com.intellij.openapi.vcs.VcsDirectoryMapping
import kotlin.test.Test
import kotlin.test.assertEquals

class VcsDirectoryMappingsMergerTest {

    private val projectDirectory = "/work/project"

    private fun merge(current: List<VcsDirectoryMapping>, detected: List<VcsDirectoryMapping>) =
        VcsDirectoryMappingsMerger.merge(current, detected, projectDirectory)

    @Test
    fun `detected roots are added when there are no current mappings`() {
        val detected = listOf(VcsDirectoryMapping("/work/project/core", "Git"))

        assertEquals(detected, merge(emptyList(), detected))
    }

    @Test
    fun `current mappings are kept when nothing is detected`() {
        val current = listOf(VcsDirectoryMapping("/work/project/core", "Git"))

        assertEquals(current, merge(current, emptyList()))
    }

    @Test
    fun `custom vcs of a current mapping is kept when the same directory is detected with another vcs`() {
        val current = listOf(VcsDirectoryMapping("/work/project/core", "svn"))
        val detected = listOf(VcsDirectoryMapping("/work/project/core", "Git"))

        assertEquals(current, merge(current, detected))
    }

    @Test
    fun `only the roots missing from current mappings are appended after them`() {
        val existing = VcsDirectoryMapping("/work/project/core", "Git")
        val missing = VcsDirectoryMapping("/work/project/custom", "Git")

        val result = merge(listOf(existing), listOf(existing, missing))

        assertEquals(listOf(existing, missing), result)
    }

    @Test
    fun `current mappings outside of the detected roots are not removed`() {
        val custom = VcsDirectoryMapping("/somewhere/else", "Git")
        val detected = VcsDirectoryMapping("/work/project/core", "Git")

        assertEquals(listOf(custom, detected), merge(listOf(custom), listOf(detected)))
    }

    @Test
    fun `directories are compared regardless of the path separator`() {
        val current = listOf(VcsDirectoryMapping("C:\\work\\project\\core", "svn"))
        val detected = listOf(VcsDirectoryMapping("C:/work/project/core", "Git"))

        assertEquals(current, merge(current, detected))
    }

    @Test
    fun `detected project root is skipped when the project is covered by the default mapping`() {
        val current = listOf(VcsDirectoryMapping.createDefault("Git"))
        val detected = listOf(VcsDirectoryMapping(projectDirectory, "Git"))

        assertEquals(current, merge(current, detected))
    }

    @Test
    fun `detected sub root is added next to the default mapping`() {
        val default = VcsDirectoryMapping.createDefault("Git")
        val subRoot = VcsDirectoryMapping("/work/project/core", "Git")

        assertEquals(listOf(default, subRoot), merge(listOf(default), listOf(subRoot)))
    }

    @Test
    fun `detected project root is added next to the default mapping when the project directory is unknown`() {
        val default = VcsDirectoryMapping.createDefault("Git")
        val root = VcsDirectoryMapping(projectDirectory, "Git")

        assertEquals(listOf(default, root), VcsDirectoryMappingsMerger.merge(listOf(default), listOf(root), null))
    }
}
