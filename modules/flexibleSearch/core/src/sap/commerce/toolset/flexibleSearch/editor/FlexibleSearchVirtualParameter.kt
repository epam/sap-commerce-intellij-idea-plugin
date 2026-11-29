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

import com.intellij.openapi.util.ClearableLazyValue
import com.intellij.psi.SmartPointerManager
import com.intellij.psi.SmartPsiElementPointer
import com.intellij.psi.tree.IElementType
import com.intellij.psi.util.elementType
import com.intellij.util.asSafely
import org.apache.commons.lang3.BooleanUtils
import sap.commerce.toolset.flexibleSearch.psi.FlexibleSearchBindParameter
import sap.commerce.toolset.flexibleSearch.psi.FlexibleSearchTypes
import sap.commerce.toolset.sourceLineNumber
import java.text.SimpleDateFormat
import java.util.*
import kotlin.reflect.KClass

data class FlexibleSearchVirtualParameter(
    val name: String,
    val operand: IElementType? = null,
    private val rawType: String? = null,
) {

    private val lazySqlValue = ClearableLazyValue.create<String> { this.evaluateSqlValue() }
    private val lazyPresentationValue = ClearableLazyValue.create<String> { this.evaluatePresentationValue() }

    val type: KClass<*> = when (rawType) {
        "boolean", "java.lang.Boolean" -> Boolean::class
        "String", "java.lang.String", "localized:java.lang.String" -> String::class
        "byte", "java.lang.Byte" -> Byte::class
        "short", "java.lang.Short" -> Short::class
        "int", "java.lang.Integer" -> Int::class
        "float", "java.lang.Float" -> Float::class
        "double", "java.lang.Double" -> Double::class
        "long", "java.lang.Long" -> Long::class
        "java.util.Date" -> Date::class

        else -> Any::class
    }

    /**
     * Points to the bind parameter in the source, `null` if the parameter is not backed by the PSI, e.g. it is seeded.
     */
    var bindParameterPointer: SmartPsiElementPointer<FlexibleSearchBindParameter>? = null

    /**
     * The line of the bind parameter in the source at the moment the parameter was created, `null` if it is not backed by the PSI.
     */
    var lineNumber: Int? = null

    var rawValue: Any? = null
        set(value) {
            field = value
            lazySqlValue.drop()
            lazyPresentationValue.drop()
        }

    val sqlValue: String get() = lazySqlValue.get()
    val presentationValue: String get() = lazyPresentationValue.get()

    private fun evaluateSqlValue(): String = when (type) {
        Boolean::class -> when (val v = rawValue) {
            is Boolean -> if (v) "1" else "0"
            is String -> if (v == "1" || v.equals("true", ignoreCase = true)) "1" else "0"
            else -> "0"
        }

        Date::class -> rawValue?.asSafely<Date>()?.time?.toString()
            ?: ""

        String::class -> rawValue?.asSafely<String>()
            ?.replace("'", "''")
            ?.let { stringValue ->
                if (operand == FlexibleSearchTypes.IN_EXPRESSION) stringValue
                    .split("\n")
                    .filter { it.isNotBlank() }
                    .takeIf { it.isNotEmpty() }
                    ?.joinToString(",") { "'$it'" }
                else "'$stringValue'"
            }
            ?: "''"

        else -> rawValue?.asSafely<String>()
            ?.let { plainValue ->
                if (operand == FlexibleSearchTypes.IN_EXPRESSION) plainValue
                    .split("\n")
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .joinToString(",") { toSqlLiteral(it) }
                else toSqlLiteral(plainValue)
            }
            ?: ""
    }

    // untyped values: emit numbers, booleans, NULL and already quoted literals as-is, quote everything else to keep the SQL valid
    private fun toSqlLiteral(value: String): String = when {
        value.toBigDecimalOrNull() != null -> value
        value.equals("true", ignoreCase = true) || value.equals("false", ignoreCase = true) -> value
        value.equals("null", ignoreCase = true) -> value
        value.length >= 2 && value.startsWith("'") && value.endsWith("'") -> value
        else -> "'${value.replace("'", "''")}'"
    }

    private fun coerceRawValue(value: Any?): Any? {
        val stringValue = value?.asSafely<String>() ?: return value

        return when (type) {
            Boolean::class -> stringValue == "1" || stringValue.equals("true", ignoreCase = true)
            Date::class -> parseDate(stringValue) ?: value
            else -> value
        }
    }

    private fun evaluatePresentationValue(): String = when (type) {
        Boolean::class -> BooleanUtils.toStringTrueFalse(sqlValue == "1")

        Date::class -> rawValue
            ?.asSafely<Date>()
            ?.let { SimpleDateFormat(DATE_FORMAT).format(it) }
            ?: ""

        else -> sqlValue
    }

    companion object {

        const val DATE_FORMAT = "yyyy-MM-dd HH:mm:ss.SSS"

        private val PARSE_DATE_FORMATS = listOf(DATE_FORMAT, "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd")

        fun of(bindParameter: FlexibleSearchBindParameter, currentParameters: Map<String, FlexibleSearchVirtualParameter>) = of(
            bindParameter = bindParameter,
            rawValue = currentParameters[bindParameter.value]?.rawValue
        )

        fun of(bindParameter: FlexibleSearchBindParameter, rawValue: Any?) = FlexibleSearchVirtualParameter(
            name = bindParameter.value,
            operand = bindParameter.expression?.elementType,
            rawType = bindParameter.itemType,
        ).apply {
            this.rawValue = coerceRawValue(rawValue)
            bindParameterPointer = SmartPointerManager.createPointer(bindParameter)
            lineNumber = bindParameter.sourceLineNumber()
        }

        private fun parseDate(value: String): Date? = PARSE_DATE_FORMATS.firstNotNullOfOrNull { format ->
            runCatching { SimpleDateFormat(format).apply { isLenient = false }.parse(value) }.getOrNull()
        }
    }
}