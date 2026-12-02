/*
 * This file is part of "SAP Commerce Developers Toolset" plugin for IntelliJ IDEA.
 * Copyright (C) 2014-2016 Alexander Bartash <AlexanderBartash@gmail.com>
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

import com.intellij.ide.projectView.TreeStructureProvider
import com.intellij.ide.projectView.ViewSettings
import com.intellij.ide.projectView.impl.nodes.*
import com.intellij.ide.util.treeView.AbstractTreeNode
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.roots.ModuleRootManager
import com.intellij.openapi.roots.ProjectRootManager
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiManager
import com.intellij.ui.SimpleTextAttributes
import com.intellij.util.asSafely
import sap.commerce.toolset.directory
import sap.commerce.toolset.HybrisConstants
import sap.commerce.toolset.HybrisIcons
import sap.commerce.toolset.ccv2.CCv2Constants
import sap.commerce.toolset.extensioninfo.EiConstants
import sap.commerce.toolset.isNotHybrisProject
import sap.commerce.toolset.java.JavaConstants
import sap.commerce.toolset.project.ProjectConstants
import sap.commerce.toolset.project.context.ModuleGroup
import sap.commerce.toolset.project.descriptor.ModuleDescriptorType
import sap.commerce.toolset.project.settings.ySettings
import sap.commerce.toolset.project.view.nodes.ExternalProjectViewNode
import sap.commerce.toolset.project.view.nodes.HybrisProjectViewProjectNode
import sap.commerce.toolset.project.view.nodes.JunkProjectViewNode
import sap.commerce.toolset.project.view.nodes.YProjectViewModuleGroupNode
import sap.commerce.toolset.project.yExtensionDescriptor
import sap.commerce.toolset.project.yExtensionName
import sap.commerce.toolset.settings.ApplicationSettings
import java.io.File

open class HybrisProjectView(val project: Project) : TreeStructureProvider, DumbAware {

    private val applicationSettings = ApplicationSettings.getInstance()
    private val commerceGroupName = ApplicationSettings.toIdeaGroup(applicationSettings.groupHybris)
        ?.firstOrNull()
    private val platformGroupName = ApplicationSettings.toIdeaGroup(applicationSettings.groupPlatform)
        ?.firstOrNull()
    private val ccv2GroupName = ApplicationSettings.toIdeaGroup(applicationSettings.groupCCv2)
        ?.firstOrNull()
    private val customGroupName = ApplicationSettings.toIdeaGroup(applicationSettings.groupCustom)
        ?.firstOrNull()
    private val groupToIcon = mapOf(
        customGroupName to { HybrisIcons.Module.CUSTOM_GROUP },
        platformGroupName to { HybrisIcons.Module.PLATFORM_GROUP },
        commerceGroupName to { HybrisIcons.Module.COMMERCE_GROUP },
        ccv2GroupName to { HybrisIcons.Module.CCV2_GROUP },
    )
    private val hideModuleLibraries = setOf(
        JavaConstants.ModuleLibrary.COMPILE,
        JavaConstants.ModuleLibrary.TEST,
        JavaConstants.ModuleLibrary.ADDON,
        JavaConstants.ModuleLibrary.ADDON_TEST,
    )

    override fun modify(
        parent: AbstractTreeNode<*>,
        children: MutableCollection<AbstractTreeNode<*>>,
        settings: ViewSettings?
    ): Collection<AbstractTreeNode<*>> {
        if (project.isNotHybrisProject) return children

        if (parent is ProjectViewProjectNode && settings != null) {
            children.clear()
            // dirty, ugly, nasty, fancy, working hack, to not migrate to Workspace Model
            children.addAll(HybrisProjectViewProjectNode(project, settings).children)
        }

        replaceModuleGroupNodes(children)

        if (parent is YProjectViewModuleGroupNode) {
            addAiNodesToGroup(children, settings)
        }

        val newChildren = children
            .filter { isNodeVisible(parent, it) }
            .toMutableList()

        if (parent is JunkProjectViewNode || parent is ExternalProjectViewNode) {
            return if (isCompactEmptyMiddleFoldersEnabled(settings)) compactEmptyMiddlePackages(parent, newChildren)
            else newChildren
        }

        if (parent is ExternalLibrariesNode) return modifyExternalLibrariesNodes(newChildren)
        val externalModules = processExternalModules(parent, newChildren, settings)
        val childrenWithProcessedJunkFiles = processJunkFiles(externalModules, settings)

        return if (isCompactEmptyMiddleFoldersEnabled(settings)) compactEmptyMiddlePackages(parent, childrenWithProcessedJunkFiles)
        else childrenWithProcessedJunkFiles
    }

    private fun processExternalModules(
        parent: AbstractTreeNode<*>,
        children: Collection<AbstractTreeNode<*>>,
        settings: ViewSettings?
    ): Collection<AbstractTreeNode<*>> {
        if (!applicationSettings.groupExternalModules || isExternalModuleParent(parent)) return children

        val otherNodes = mutableListOf<AbstractTreeNode<*>>()
        val treeNodes = mutableListOf<AbstractTreeNode<*>>()
        val projectRootManager = ProjectRootManager.getInstance(project)

        for (child in children) {
            if (child is PsiDirectoryNode) {
                val nodeCategory = getNodeCategory(child, projectRootManager)

                if (nodeCategory == ModuleGroup.OTHER) {
                    otherNodes.add(child)
                } else {
                    treeNodes.add(child)
                }
            } else {
                treeNodes.add(child)
            }
        }
        if (otherNodes.isNotEmpty()) {
            treeNodes.add(ExternalProjectViewNode(project, otherNodes, settings))
        }
        return treeNodes
    }

    private fun getNodeCategory(node: PsiDirectoryNode, projectRootManager: ProjectRootManager): ModuleGroup {
        val vf = node.virtualFile ?: return ModuleGroup.HYBRIS
        val module = projectRootManager.fileIndex.getModuleForFile(vf) ?: return ModuleGroup.HYBRIS
        if (module.yExtensionDescriptor != null) return ModuleGroup.HYBRIS
        ModuleRootManager.getInstance(module).contentRoots.find { it == vf }
            ?: return ModuleGroup.HYBRIS

        return ModuleGroup.OTHER
    }

    private fun isExternalModuleParent(child: AbstractTreeNode<*>): Boolean {
        return if (child is ExternalProjectViewNode) true
        else if (child.parent != null) isExternalModuleParent(child.parent)
        else false
    }

    private fun replaceModuleGroupNodes(children: MutableCollection<AbstractTreeNode<*>>) {
        val nodes = children as? MutableList<AbstractTreeNode<*>>
            ?: return

        for (i in nodes.indices) {
            nodes[i]
                .asSafely<ProjectViewModuleGroupNode>()
                ?.let { node ->
                    val yNode = YProjectViewModuleGroupNode(node.project, node.value, node.settings)
                    yNode.value
                        ?.groupPath
                        ?.firstOrNull()
                        ?.let { groupName ->
                            groupToIcon
                                .firstNotNullOfOrNull { if (groupName.equals(it.key, true)) it.value else null }
                        }
                        ?.let { yNode.icon = it() }

                    yNode
                }
                ?.let { nodes.set(i, it) }

        }
    }

    private fun addAiNodesToGroup(
        children: MutableCollection<AbstractTreeNode<*>>,
        settings: ViewSettings?,
    ) {
        val groupDir = children
            .filterIsInstance<PsiDirectoryNode>()
            .firstNotNullOfOrNull { it.virtualFile?.parent }
            ?: children
                .filterIsInstance<AbstractModuleNode>()
                .firstNotNullOfOrNull { ModuleRootManager.getInstance(it.value).contentRoots.firstOrNull()?.parent }
            ?: return

        val projectBaseDir = project.directory
            ?.let { LocalFileSystem.getInstance().findFileByPath(it) }
        if (groupDir == projectBaseDir) return

        val psiManager = PsiManager.getInstance(project)
        AiProjectViewHelper.collectAiNodes(groupDir, project, psiManager, settings)
            .let { AiProjectViewHelper.wrapInAiGroupNode(it, project, settings, groupDir) }
            ?.let { children.add(it) }
    }

    private fun isNodeVisible(parent: AbstractTreeNode<*>, node: AbstractTreeNode<*>): Boolean {
        if (node !is PsiDirectoryNode) return true

        val vf = node.virtualFile
            ?: return true
        if (ProjectConstants.Directory.GITHUB == vf.name) return true

        val distroName = project.ySettings.platformRelativePath?.split('/')?.lastOrNull()

        // hide `core-customize/hybris` node
        if (ProjectConstants.Directory.INSTALLER == vf.name && CCv2Constants.CORE_CUSTOMIZE_NAME == parent.name) return false
        if (distroName != null && distroName == vf.name && CCv2Constants.CORE_CUSTOMIZE_NAME == parent.name) return false

        val module = ProjectRootManager.getInstance(project).fileIndex.getModuleForFile(vf)
            ?: return true

        // hide `platform/ext` node
        if (ProjectConstants.Directory.EXT == vf.name
            && EiConstants.Extension.PLATFORM == module.yExtensionName
        ) return false

        return module.yExtensionDescriptor
            ?.let {
                // show CCv2 Angular modules only under js-storefront
                if (it.type == ModuleDescriptorType.ANGULAR && module.name.contains(CCv2Constants.JS_STOREFRONT_NAME)) parent !is YProjectViewModuleGroupNode
                else if (it.subModuleType == null) true
                else parent !is ProjectViewModuleGroupNode
            }
            ?: true
    }

    private fun isCompactEmptyMiddleFoldersEnabled(settings: ViewSettings?) = applicationSettings.hideEmptyMiddleFolders
            && settings?.isHideEmptyMiddlePackages == true

    private fun modifyExternalLibrariesNodes(
        children: Collection<AbstractTreeNode<*>>
    ): Collection<AbstractTreeNode<*>> {
        val treeNodes = mutableListOf<AbstractTreeNode<*>>()

        for (child in children) {
            when (child) {
                is PsiDirectoryNode -> {
                    val virtualFile = child.virtualFile ?: continue
                    if (!ProjectConstants.Directory.CLASSES.equals(virtualFile.name, ignoreCase = true) &&
                        !ProjectConstants.Directory.RESOURCES.equals(virtualFile.name, ignoreCase = true)
                    ) {
                        treeNodes.add(child)
                    }
                }

                is NamedLibraryElementNode -> {
                    val libraryName = child.value.name
                    if (hideModuleLibraries.none { libraryName.endsWith(it) }) {
                        treeNodes.add(child)
                    }
                }

                else -> treeNodes.add(child)
            }
        }
        return treeNodes
    }

    private fun processJunkFiles(
        children: Collection<AbstractTreeNode<*>>,
        settings: ViewSettings?
    ): Collection<AbstractTreeNode<*>> {
        val junkFileNames = ApplicationSettings.getInstance().junkDirectoryList
            .takeIf { it.isNotEmpty() }
            ?: return children

        val junkTreeNodes = mutableListOf<AbstractTreeNode<*>>()
        val treeNodes = mutableListOf<AbstractTreeNode<*>>()

        for (child in children) {
            if (child is BasePsiNode<*>) {
                val virtualFile = child.virtualFile
                    ?: continue

                if (isJunk(virtualFile, junkFileNames)) {
                    junkTreeNodes.add(child)
                } else {
                    treeNodes.add(child)
                }
            } else {
                treeNodes.add(child)
            }
        }
        if (junkTreeNodes.isNotEmpty()) {
            treeNodes.add(JunkProjectViewNode(project, junkTreeNodes, settings))
        }

        return treeNodes
    }

    private fun compactEmptyMiddlePackages(
        parent: AbstractTreeNode<*>,
        children: Collection<AbstractTreeNode<*>>
    ): Collection<AbstractTreeNode<*>> {
        if (children.isEmpty()) return children

        if (parent is PsiDirectoryNode) {
            val parentVirtualFile = parent.virtualFile

            if (null != parentVirtualFile && isFileInRoots(parentVirtualFile)) {
                return children
            }
        }

        // children of the other nodes (e.g. module groups) are not needed and may refer to already invalid files
        return children
            .map { if (it is PsiDirectoryNode) recursivelyCompactEmptyMiddlePackages(it, it.children) else it }
            .toMutableList()
    }

    private fun recursivelyCompactEmptyMiddlePackages(
        parent: AbstractTreeNode<*>,
        children: Collection<AbstractTreeNode<*>>
    ): AbstractTreeNode<*> {
        if (children.isEmpty()) return parent
        if (parent is JunkProjectViewNode) return parent
        if (parent is ExternalProjectViewNode) return parent
        if (parent !is PsiDirectoryNode) return parent

        val onlyChild = children
            .takeIf { it.size == 1 }
            ?.firstOrNull()
            ?.asSafely<PsiDirectoryNode>()
            ?: return parent

        val parentVirtualFile = parent.virtualFile
            ?: return parent

        if (isFileInRoots(parentVirtualFile) || isSrcOrClassesDirectory(parentVirtualFile)) return parent

        val onlyChildVirtualFile = onlyChild.virtualFile
            ?: return parent

        appendParentNameToOnlyChildName(parent, parentVirtualFile, onlyChild, onlyChildVirtualFile)
        return recursivelyCompactEmptyMiddlePackages(onlyChild, onlyChild.children)
    }

    private fun appendParentNameToOnlyChildName(
        parentPsiDirectoryNode: PsiDirectoryNode,
        parentVirtualFile: VirtualFile,
        onlyChildPsiDirectoryNode: PsiDirectoryNode,
        onlyChildVirtualFile: VirtualFile
    ) {
        if (parentPsiDirectoryNode.presentation.coloredText.isEmpty()) {
            onlyChildPsiDirectoryNode.presentation.addText(parentVirtualFile.name, SimpleTextAttributes.REGULAR_ATTRIBUTES)
        } else {
            parentPsiDirectoryNode.presentation.coloredText
                .forEach { onlyChildPsiDirectoryNode.presentation.addText(it) }
        }
        onlyChildPsiDirectoryNode.presentation.addText(File.separator, SimpleTextAttributes.REGULAR_ATTRIBUTES)
        onlyChildPsiDirectoryNode.presentation.addText(onlyChildVirtualFile.name, SimpleTextAttributes.REGULAR_ATTRIBUTES)
    }

    private fun isFileInRoots(file: VirtualFile): Boolean {
        val index = ProjectRootManager.getInstance(project).fileIndex
        return index.isInSource(file) || index.isInLibraryClasses(file)
    }

    private fun isSrcOrClassesDirectory(file: VirtualFile) = ProjectConstants.Directory.ADDON_SRC == file.name
            || ProjectConstants.Directory.CLASSES == file.name
            || ProjectConstants.Directory.TEST_CLASSES == file.name

    private fun isJunk(virtualFile: VirtualFile, junkFileNames: List<String>) = junkFileNames.contains(virtualFile.name)
            || isIdeaModuleFile(virtualFile)

    private fun isIdeaModuleFile(virtualFile: VirtualFile) = virtualFile
        .name
        .endsWith(HybrisConstants.NEW_IDEA_MODULE_FILE_EXTENSION)

}
