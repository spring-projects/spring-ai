/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.provider.tool

import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest
import io.modelcontextprotocol.spec.McpSchema.TextContent
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.spring.SyncMcpAnnotationProviders
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.KotlinFeature
import tools.jackson.module.kotlin.KotlinModule

class McpKotlinToolJsonMapperTests {

	@Test
	fun `configured Kotlin module binds generic tool arguments`() {
		val kotlinModule = KotlinModule.Builder().enable(KotlinFeature.NullIsSameAsDefault).build()
		val mapper = JacksonMcpJsonMapper(JsonMapper.builder().addModule(kotlinModule).build())
		val tool = SyncMcpAnnotationProviders.toolSpecifications(listOf(PersonTools()), mapper).single()
		val request = CallToolRequest("passPersons", mapOf("persons" to listOf(mapOf("name" to null, "age" to 21))))

		val result = tool.callHandler().apply(null, request)

		assertThat(result.isError).isNotEqualTo(true)
		assertThat((result.content().single() as TextContent).text()).isEqualTo("Unknown:21")
	}

	data class Person(val name: String = "Unknown", val age: Int)

	class PersonTools {

		@McpTool(name = "passPersons", description = "Returns the first person")
		fun passPersons(persons: List<Person>): String = "${persons.single().name}:${persons.single().age}"

	}

}
