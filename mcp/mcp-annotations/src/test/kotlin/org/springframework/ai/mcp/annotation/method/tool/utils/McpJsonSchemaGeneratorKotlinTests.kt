/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.method.tool.utils

import io.modelcontextprotocol.json.McpJsonDefaults
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper

class McpJsonSchemaGeneratorKotlinTests {

	private val jsonMapper = JsonMapper()

	@Test
	fun `nullable Kotlin output properties accept null and omission`() {
		val schema = jsonMapper.readTree(McpJsonSchemaGenerator.generateOutputSchema(Item::class.java, McpJsonDefaults.getMapper()))
		val properties = schema["properties"]

		assertThat(properties["endedAt"]["type"].toString()).contains("string", "null")
		assertThat(properties["id"]["type"].asString()).isEqualTo("string")
		assertThat(properties["items"]["items"]["type"].isArray).isTrue()
		assertThat(properties["other"]["items"]["type"].asString()).isEqualTo("string")
		assertThat(requiredNames(schema["required"])).contains("id").doesNotContain("endedAt")
	}

	@Test
	fun `nullable Kotlin properties are not required in MCP tool input schemas`() {
		val method = SearchTools::class.java.getMethod("search", Filter::class.java)

		val schema = McpJsonSchemaGenerator.generateForMethodInput(method)
		val schemaNode = jsonMapper.readTree(schema)
		val filterNode = schemaNode["properties"]["filter"]
		val topLevelRequired = schemaNode["required"]
		val filterRequired = filterNode["required"]

		assertThat(requiredNames(topLevelRequired)).doesNotContain("filter")
		assertThat(requiredNames(filterRequired)).doesNotContain("name", "ids")
	}

	@Test
	fun `non-null Kotlin constructor properties without defaults remain required`() {
		val method = SearchTools::class.java.getMethod("mixed", SearchRequest::class.java)

		val schema = McpJsonSchemaGenerator.generateForMethodInput(method)
		val schemaNode = jsonMapper.readTree(schema)
		val requestNode = schemaNode["properties"]["request"]
		val requestRequired = requiredNames(requestNode["required"])

		assertThat(requestRequired).contains("query")
		assertThat(requestRequired).doesNotContain("filter")
	}

	@Test
	fun `suspend functions do not expose the continuation parameter`() {
		val method = SearchTools::class.java.declaredMethods.first { it.name == "fetch" }

		val schema = McpJsonSchemaGenerator.generateForMethodInput(method)
		val schemaNode = jsonMapper.readTree(schema)
		val properties = schemaNode["properties"]

		assertThat(properties["url"]).isNotNull()
		assertThat(properties["\$completion"]).isNull()
		assertThat(requiredNames(schemaNode["required"])).containsExactly("url")
	}

	private fun requiredNames(required: JsonNode?): List<String> {
		if (required == null || required.isNull) {
			return emptyList()
		}
		return required.iterator().asSequence().map { it.asString() }.toList()
	}

	private data class Filter(val name: String? = null, val ids: List<String>? = null)

	private data class SearchRequest(val query: String, val filter: String? = null)

	private data class Item(val id: String, val endedAt: String?, val items: List<String?>, val other: List<String>?)

	private class SearchTools {

		@McpTool(description = "Search")
		fun search(@McpToolParam(required = false) filter: Filter? = null): String {
			return "ok"
		}

		@McpTool(description = "Mixed")
		fun mixed(@McpToolParam(required = false) request: SearchRequest? = null): String {
			return "ok"
		}

		@McpTool(description = "Fetch")
		suspend fun fetch(url: String): String {
			return url
		}

	}

}
