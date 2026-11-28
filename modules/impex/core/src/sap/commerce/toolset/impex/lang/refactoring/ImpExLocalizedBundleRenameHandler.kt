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

import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.InputValidatorEx
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.util.NlsContexts
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.refactoring.rename.RenameHandler
import com.intellij.refactoring.rename.RenameProcessor
import com.intellij.util.PathUtil
import sap.commerce.toolset.i18n
import sap.commerce.toolset.impex.ImpExConstants

class ImpExLocalizedBundleRenameHandler : RenameHandler {

    override fun isAvailableOnDataContext(dataContext: DataContext) = dataContext.getData(ImpExConstants.DATA_KEY) != null

    override fun invoke(project: Project, editor: Editor?, file: PsiFile?, dataContext: DataContext) = rename(project, dataContext)

    override fun invoke(project: Project, elements: Array<out PsiElement>, dataContext: DataContext) = rename(project, dataContext)

    private fun rename(project: Project, dataContext: DataContext) {
        val bundle = dataContext.getData(ImpExConstants.DATA_KEY) ?: return
        val files = bundle.files.mapNotNull { it.element }
        if (files.isEmpty()) return

        val oldBaseName = bundle.baseName
        val newBaseName = Messages.showInputDialog(
            project,
            i18n("hybris.impex.refactoring.rename.bundle.prompt", oldBaseName, files.size),
            i18n("hybris.impex.refactoring.rename.bundle.title"),
            null,
            oldBaseName,
            object : InputValidatorEx {
                override fun getErrorText(inputString: String) = validate(files, oldBaseName, inputString.trim())
                override fun checkInput(inputString: String) = getErrorText(inputString) == null
                override fun canClose(inputString: String) = checkInput(inputString)
            }
        )?.trim() ?: return

        val renames = files.mapNotNull { file ->
            newFileName(file, oldBaseName, newBaseName)?.let { file to it }
        }
        val (firstFile, firstName) = renames.firstOrNull() ?: return

        RenameProcessor(project, firstFile, firstName, false, false).apply {
            renames.drop(1).forEach { (file, name) -> addElement(file, name) }
        }.run()
    }

    private fun validate(files: List<PsiFile>, oldBaseName: String, newBaseName: String): @NlsContexts.DialogMessage String? {
        if (newBaseName.isBlank()) return i18n("hybris.impex.refactoring.rename.bundle.invalidName", newBaseName)
        if (newBaseName == oldBaseName) return i18n("hybris.impex.refactoring.rename.bundle.sameName")

        files.forEach { file ->
            val newName = newFileName(file, oldBaseName, newBaseName) ?: return@forEach
            if (!PathUtil.isValidFileName(newName)) {
                return i18n("hybris.impex.refactoring.rename.bundle.invalidName", newName)
            }
            if (file.containingDirectory?.findFile(newName)?.takeIf { it != file } != null) {
                return i18n("hybris.impex.refactoring.rename.bundle.conflict", newName)
            }
        }
        return null
    }

    private fun newFileName(file: PsiFile, oldBaseName: String, newBaseName: String) = file.name
        .takeIf { it.startsWith(oldBaseName) }
        ?.let { newBaseName + it.removePrefix(oldBaseName) }
}
