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
package sap.commerce.toolset.impex.lang.folding.util

import com.intellij.psi.PsiElement

abstract class AbstractImpExFoldingFilter {

    internal abstract fun isFoldable(element: PsiElement): Boolean

    /**
     * The outermost foldable elements of the tree in the order of the declaration, an element nested into a foldable one is folded together with it.
     */
    internal fun collectFoldable(root: PsiElement): List<PsiElement> = buildList { collectFoldable(root, this) }

    private fun collectFoldable(element: PsiElement, result: MutableList<PsiElement>) {
        if (isFoldable(element)) {
            result.add(element)
            return
        }

        var child = element.firstChild
        while (child != null) {
            collectFoldable(child, result)
            child = child.nextSibling
        }
    }
}
