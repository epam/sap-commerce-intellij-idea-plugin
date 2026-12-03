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

package sap.commerce.toolset.project.view

import com.intellij.ide.projectView.ViewSettings
import com.intellij.ide.projectView.impl.nodes.BasePsiNode
import com.intellij.ide.projectView.impl.nodes.PsiFileNode
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiManager
import sap.commerce.toolset.HybrisConstants
import sap.commerce.toolset.HybrisIcons
import sap.commerce.toolset.project.view.nodes.AiAgentPsiDirectoryNode
import sap.commerce.toolset.project.view.nodes.AiProjectViewNode
import javax.swing.Icon

object AiProjectViewHelper {

    private val directoryIconMapping = mapOf(
        HybrisConstants.Ai.AI to HybrisIcons.AI.AGENTS,
        HybrisConstants.Ai.CLAUDE to HybrisIcons.AI.AGENT_CLAUDE,
        HybrisConstants.Ai.GEMINI to HybrisIcons.AI.AGENT_GEMINI,
        HybrisConstants.Ai.JUNIE to HybrisIcons.AI.AGENT_JUNIE,
        HybrisConstants.Ai.CURSOR to HybrisIcons.AI.AGENT_CURSOR,
        HybrisConstants.Ai.AGENTS to HybrisIcons.AI.AGENTS,
        HybrisConstants.Ai.CODEMIE to HybrisIcons.AI.CODEMIE,
        HybrisConstants.Ai.ASSISTANT to HybrisIcons.AI.ASSISTANT,
        HybrisConstants.Ai.WINDSURF to HybrisIcons.AI.AGENT_WINDSURF,
        HybrisConstants.Ai.COPILOT to HybrisIcons.AI.AGENT_COPILOT,
        HybrisConstants.Ai.CLINE to HybrisIcons.AI.AGENT_CLINE,
        HybrisConstants.Ai.CONTINUE to HybrisIcons.AI.AGENT_CONTINUE,
        HybrisConstants.Ai.CODEX to HybrisIcons.AI.AGENT_CODEX,
        HybrisConstants.Ai.AMAZON_Q to HybrisIcons.AI.AGENT_AMAZON_Q,
        HybrisConstants.Ai.ROO to HybrisIcons.AI.AGENT_ROO,
        HybrisConstants.Ai.AIDER to HybrisIcons.AI.AGENT_AIDER,
        HybrisConstants.Ai.TABNINE to HybrisIcons.AI.AGENT_TABNINE,
    )

    fun collectAiNodes(
        directory: VirtualFile,
        project: Project,
        psiManager: PsiManager,
        settings: ViewSettings?,
    ): List<BasePsiNode<out PsiElement>> {
        val aiNodes = mutableListOf<BasePsiNode<out PsiElement>>()

        for (child in directory.children) {
            if (child.isDirectory) {
                directoryIconMapping[child.name]
                    ?.let { icon -> aiDirectoryNode(psiManager, child, icon, project, settings) }
                    ?.let { aiNodes.add(it) }
            } else {
                if (HybrisConstants.Ai.FILES.contains(child.name)) {
                    aiFileNode(psiManager, child, project)
                        ?.let { aiNodes.add(it) }
                }
            }
        }

        return aiNodes
    }

    fun wrapInAiGroupNode(
        aiNodes: List<BasePsiNode<out PsiElement>>,
        project: Project,
        settings: ViewSettings?,
        parentDirectory: VirtualFile,
    ): AiProjectViewNode? {
        if (aiNodes.isEmpty()) return null
        return AiProjectViewNode(project, aiNodes, settings, parentDirectory)
    }

    private fun aiDirectoryNode(
        psiManager: PsiManager,
        vf: VirtualFile,
        icon: Icon,
        project: Project,
        settings: ViewSettings?,
    ) = psiManager.findDirectory(vf)
        ?.let { AiAgentPsiDirectoryNode(project, it, settings ?: return@let null, icon) }

    private fun aiFileNode(
        psiManager: PsiManager,
        vf: VirtualFile,
        project: Project,
    ) = psiManager.findFile(vf)
        ?.let { PsiFileNode(project, it, null) }
}
