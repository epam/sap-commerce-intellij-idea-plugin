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

package sap.commerce.toolset.flexibleSearch.transform.impex

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.apache.http.client.utils.URLEncodedUtils
import sap.commerce.toolset.flexibleSearch.exec.context.FlexibleSearchExecContext
import sap.commerce.toolset.flexibleSearch.transform.context.FkResolutionInfo
import sap.commerce.toolset.flexibleSearch.transform.context.FxSAttributeMetaType
import sap.commerce.toolset.flexibleSearch.transform.context.FxSColumn
import sap.commerce.toolset.flexibleSearch.transform.context.FxSQueryInfo
import sap.commerce.toolset.flexibleSearch.transform.impex.context.ImpExHeaderParameter
import sap.commerce.toolset.flexibleSearch.transform.impex.context.ImpExTransformationContext
import sap.commerce.toolset.flexibleSearch.transform.impex.context.ImpExTransformationDescriptor
import sap.commerce.toolset.hac.exec.http.AuthContext
import sap.commerce.toolset.hac.exec.http.AuthContextCache
import sap.commerce.toolset.hac.exec.settings.state.HacConnectionSettingsState
import java.net.InetSocketAddress
import kotlin.coroutines.Continuation
import kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn

class ImpExTransformationServiceTest : BasePlatformTestCase() {

    override fun runInDispatchThread() = false

    fun `test unique references beyond the max count are resolved`() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/", ::answerAsShopWith201Products)
        server.start()

        try {
            val connection = HacConnectionSettingsState(ssl = false, host = "127.0.0.1", port = "${server.address.port}")
            val impEx = exportPriceRows(connection, productPks = listOf("200", "201"))

            assertEquals(listOf("; prod-200", "; prod-201"), impEx.trim().lines().takeLast(2))
        } finally {
            server.stop(0)
        }
    }

    /** Returns not more than `maxCount` products and, like a database, only those of the `IN` clause, if there is one. */
    private fun answerAsShopWith201Products(http: HttpExchange) {
        val form = URLEncodedUtils.parse(http.requestBody.reader().readText(), Charsets.UTF_8).associate { it.name to it.value }
        val query = form["flexibleSearchQuery"]
        val response = if (query == null) "<meta name='_csrf' content='token'>" else {
            val pks = query.substringAfter(" IN (", "").substringBefore(")").split(", ").filter { it.isNotEmpty() }
            (1..201).map { "$it" }
                .filter { pks.isEmpty() || it in pks }
                .take(form.getValue("maxCount").toInt())
                .joinToString(",", """{"headers":["pk","code"],"resultList":[""", "]}") { """["$it","prod-$it"]""" }
        }
        http.sendResponseHeaders(200, response.length.toLong())
        http.responseBody.use { it.write(response.toByteArray()) }
    }

    private fun exportPriceRows(connection: HacConnectionSettingsState, productPks: List<String>): String {
        with(AuthContextCache.getInstance(project)) { authContexts[getKey(connection)] = AuthContext(cookies = mutableMapOf("JSESSIONID" to "x")) }

        val lookup = FkResolutionInfo("Product", ImpExHeaderBuilder.buildFkLookupQuery("Product", "code", emptyMap())!!)
        val descriptor = ImpExTransformationDescriptor(
            project = project,
            queryInfo = FxSQueryInfo("PriceRow", listOf(FxSColumn("product", "product", false)), setOf("product")),
            params = listOf(ImpExHeaderParameter("product", "code", listOf("unique=true"), "Product", FxSAttributeMetaType.ITEM, lookup)),
            joinUniqueParams = emptyList(),
            rows = productPks.map { listOf(it) },
            connection = connection,
            execSettings = FlexibleSearchExecContext.defaultSettings(),
        )
        val context = ImpExTransformationContext(descriptor, connection, emptyMap(), mapOf(0 to lookup))
        val service = ImpExTransformationService.getInstance(project)
        // private, the public entry point needs the type system of a complete SAP Commerce project
        val resolveAndBuild = service.javaClass
            .getDeclaredMethod("resolveAndBuild", ImpExTransformationContext::class.java, Continuation::class.java)
            .apply { isAccessible = true }

        return runBlocking { suspendCoroutineUninterceptedOrReturn<Any?> { resolveAndBuild.invoke(service, context, it) } } as String
    }
}
