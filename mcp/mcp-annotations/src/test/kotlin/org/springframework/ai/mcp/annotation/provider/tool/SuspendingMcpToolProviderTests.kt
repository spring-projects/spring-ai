/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.provider.tool

import java.time.Duration

import io.modelcontextprotocol.common.McpTransportContext
import io.modelcontextprotocol.modern.McpSchema as Modern
import io.modelcontextprotocol.modern.server.McpAsyncResponse
import io.modelcontextprotocol.modern.server.McpRequestContext
import io.modelcontextprotocol.server.McpAsyncServerExchange
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest
import io.modelcontextprotocol.spec.McpSchema.TextContent
import kotlinx.coroutines.CompletableDeferred
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.BDDMockito.given
import org.mockito.Mockito.mock
import reactor.core.publisher.Mono
import reactor.test.StepVerifier

import org.springframework.ai.mcp.annotation.McpTool

class SuspendingMcpToolProviderTests {

	private val tools = Tools()

	private val request = CallToolRequest.builder("greet").arguments(mapOf("name" to "Ada")).build()

	@Test
	fun `async tools include suspending functions alongside reactive tools`() {
		val specs = AsyncMcpToolProvider(listOf(tools)).toolSpecifications
		assertThat(specs.map { it.tool().name() }).containsExactly("greet", "reactive")
		val spec = specs.first()
		val properties = spec.tool().inputSchema()["properties"] as Map<*, *>
		assertThat(properties.keys).isEqualTo(setOf("name"))
		val result = spec.callHandler().apply(mock(McpAsyncServerExchange::class.java), request)
		StepVerifier.create(result)
			.then { tools.prefix.complete("Hello") }
			.assertNext { assertThat((it.content().single() as TextContent).text()).isEqualTo("Hello Ada") }
			.expectComplete()
			.verify(Duration.ofSeconds(5))
	}

	@Test
	fun `stateless async tools invoke suspending functions`() {
		val spec = AsyncStatelessMcpToolProvider(listOf(tools)).toolSpecifications.first { it.tool().name() == "greet" }
		val result = spec.callHandler().apply(mock(McpTransportContext::class.java), request)
		StepVerifier.create(result)
			.then { tools.prefix.complete("Hello") }
			.assertNext { assertThat((it.content().single() as TextContent).text()).isEqualTo("Hello Ada") }
			.expectComplete()
			.verify(Duration.ofSeconds(5))
	}

	@Test
	fun `modern async tools invoke suspending functions`() {
		val tool = AsyncModernMcpToolProvider(listOf(tools)).tools.first { it.definition().name() == "greet" }
		val call = Modern.CallToolRequest.builder("greet").arguments(mapOf("name" to "Ada")).build()
		val context = mock(McpRequestContext::class.java)
		// Start the invocation before the verifier completes the deferred value.
		given(context.isBlocking).willReturn(true)
		val response = tool.handler().call(context, call)
		StepVerifier.create(response)
			.then { tools.prefix.complete("Hello") }
			.assertNext {
				val result = (it as McpAsyncResponse.Result<*>).result() as Modern.CallToolResult
				assertThat((result.content().single() as Modern.TextContent).text()).isEqualTo("Hello Ada")
			}
			.expectComplete()
			.verify(Duration.ofSeconds(5))
	}

	@Test
	fun `sync tools exclude suspending functions`() {
		assertThat(SyncMcpToolProvider(listOf(tools)).toolSpecifications).isEmpty()
		assertThat(SyncStatelessMcpToolProvider(listOf(tools)).toolSpecifications).isEmpty()
		assertThat(SyncModernMcpToolProvider(listOf(tools)).tools).isEmpty()
	}

	@Test
	fun `suspending tools distinguish Unit from null`() {
		val specs = AsyncStatelessMcpToolProvider(listOf(Results())).toolSpecifications.associateBy { it.tool().name() }
		for ((name, text) in mapOf("notifyUser" to "\"Done\"", "missing" to "null")) {
			val spec = specs.getValue(name)
			assertThat(spec.tool().outputSchema()).isNull()
			val call = CallToolRequest.builder(name).arguments(emptyMap()).build()
			StepVerifier.create(spec.callHandler().apply(McpTransportContext.EMPTY, call))
				.assertNext { assertThat((it.content().single() as TextContent).text()).isEqualTo(text) }
				.expectComplete()
				.verify(Duration.ofSeconds(5))
		}
	}

	@Test
	fun `suspending tools expose the declared result type`() {
		val spec = AsyncMcpToolProvider(listOf(Results())).toolSpecifications.first { it.tool().name() == "users" }
		assertThat(spec.tool().outputSchema()).containsEntry("type", "array")
		val call = CallToolRequest.builder("users").arguments(emptyMap()).build()
		StepVerifier.create(spec.callHandler().apply(mock(McpAsyncServerExchange::class.java), call))
			.assertNext { assertThat(it.structuredContent()).isEqualTo(listOf(mapOf("name" to "Ada"))) }
			.expectComplete()
			.verify(Duration.ofSeconds(5))
	}

	private data class User(val name: String)

	private class Results {

		@McpTool(generateOutputSchema = true)
		suspend fun notifyUser() {}

		@McpTool(generateOutputSchema = true)
		suspend fun missing(): User? = null

		@McpTool(generateOutputSchema = true)
		suspend fun users(): List<User> = listOf(User("Ada"))
	}

	private class Tools {

		val prefix = CompletableDeferred<String>()

		@McpTool
		suspend fun greet(name: String): String = "${prefix.await()} $name"

		@McpTool
		fun reactive(): Mono<String> = Mono.just("hello")
	}
}
