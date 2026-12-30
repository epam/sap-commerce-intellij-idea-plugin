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

import com.intellij.openapi.util.io.FileUtil
import com.intellij.openapi.vcs.VcsDirectoryMapping

internal object VcsDirectoryMappingsMerger {

    fun merge(
        current: List<VcsDirectoryMapping>,
        detected: List<VcsDirectoryMapping>,
        projectDirectory: String?,
    ): List<VcsDirectoryMapping> {
        val mappedDirectories = current
            .mapNotNull { if (it.isDefaultMapping) projectDirectory else it.directory }
            .map(FileUtil::toSystemIndependentName)
            .toSet()

        return current + detected.filterNot { FileUtil.toSystemIndependentName(it.directory) in mappedDirectories }
    }
}
