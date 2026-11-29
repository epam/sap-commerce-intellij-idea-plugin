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
package sap.commerce.toolset.typeSystem.util.xml

import com.intellij.codeInsight.lookup.LookupElement
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiManager
import com.intellij.psi.search.ProjectScope
import com.intellij.psi.xml.XmlFile
import com.intellij.util.asSafely
import com.intellij.util.xml.ConvertContext
import com.intellij.util.xml.DomManager
import com.intellij.util.xml.DomService
import sap.commerce.toolset.project.PropertyService
import sap.commerce.toolset.project.module
import sap.commerce.toolset.typeSystem.codeInsight.lookup.TSLookupElementFactory
import sap.commerce.toolset.typeSystem.meta.TSMetaModelAccess
import sap.commerce.toolset.typeSystem.model.deployment.DatabaseSchema
import sap.commerce.toolset.typeSystem.model.deployment.Model
import sap.commerce.toolset.typeSystem.model.deployment.TypeMapping
import java.util.*

class AdvancedTypeMappingConverter : AbstractTSConverterBase<TypeMapping>(TypeMapping::class.java) {

    override fun toString(t: TypeMapping?, context: ConvertContext) = t?.type?.stringValue

    override fun searchForName(name: String, context: ConvertContext, meta: TSMetaModelAccess?) = getTypeMappings(context)
        ?.firstOrNull { it.type.stringValue == name }

    override fun searchAll(context: ConvertContext, meta: TSMetaModelAccess?): MutableList<TypeMapping> = getTypeMappings(context)
        ?: mutableListOf()

    override fun createLookupElement(t: TypeMapping?): LookupElement? {
        val typeMapping = t
            ?.type
            ?.stringValue
            ?: return null
        return when {
            typeMapping.startsWith("java.") -> TSLookupElementFactory.buildObject(t)
            typeMapping.startsWith("HYBRIS.") -> TSLookupElementFactory.buildSpecial(t)
            else -> TSLookupElementFactory.buildPrimitive(t)
        }
    }

    private fun getTypeMappings(context: ConvertContext): MutableList<TypeMapping>? = getDatabaseSchema(context.project)
        ?.typeMappings
        ?.asSequence()
        ?.filterNot { it.type.stringValue?.startsWith("java.lang.") ?: false }
        ?.filterNot { it.type.stringValue?.startsWith("java.math.") ?: false }
        ?.filterNot { it.type.stringValue?.startsWith("HYBRIS.") ?: false }
        ?.filterNot { it.type.stringValue?.equals("String") ?: false }
        ?.toMutableList()

    private fun getDatabaseSchema(project: Project): DatabaseSchema? {
        val database = PropertyService.getInstance(project).findProperty("db.url")
            ?.let { DATABASE_REGEX.find(it) }
            ?.takeIf { it.groups.size == 3 }
            ?.let { it.groupValues[2] }
            ?.lowercase(Locale.ROOT)
            ?: return null

        val domManager = DomManager.getDomManager(project)
        val psiManager = PsiManager.getInstance(project)

        return DomService.getInstance()
            .getDomFileCandidates(Model::class.java, ProjectScope.getAllScope(project))
            .firstNotNullOfOrNull { virtualFile ->
                val psiFile = psiManager.findFile(virtualFile).asSafely<XmlFile>() ?: return@firstNotNullOfOrNull null
                psiFile.module ?: return@firstNotNullOfOrNull null
                domManager.getFileElement(psiFile, Model::class.java)?.rootElement
            }
            ?.databaseSchemas
            ?.find { database == it.database.stringValue }
    }

    companion object {
        val DATABASE_REGEX = "(jdbc[:\\\\]+)([a-z]+)".toRegex()
    }

}
