/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.provider.elicitation;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

import io.modelcontextprotocol.spec.McpSchema.ElicitFormRequest;
import io.modelcontextprotocol.spec.McpSchema.ElicitRequest;
import io.modelcontextprotocol.spec.McpSchema.ElicitResult;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import org.springframework.ai.mcp.annotation.McpElicitation;
import org.springframework.ai.mcp.annotation.method.elicitation.AsyncElicitationSpecification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Tests for {@link AsyncMcpElicitationProvider}.
 *
 * @author Christian Tzolov
 */
public class AsyncMcpElicitationProviderTests {

	@Test
	public void testGetElicitationHandler() {
		var provider = new AsyncMcpElicitationProvider(List.of(new TestElicitationHandler()));

		AsyncElicitationSpecification specification = provider.getElicitationSpecifications().get(0);
		Function<ElicitRequest, Mono<ElicitResult>> handler = specification.elicitationHandler();

		assertNotNull(handler);

		ElicitRequest request = ElicitFormRequest
			.builder("Please provide your name",
					Map.of("type", "object", "properties", Map.of("name", Map.of("type", "string"))))
			.build();
		Mono<ElicitResult> result = handler.apply(request);

		StepVerifier.create(result).assertNext(elicitResult -> {
			assertEquals(ElicitResult.Action.ACCEPT, elicitResult.action());
			assertNotNull(elicitResult.content());
			assertEquals("Async Test User", elicitResult.content().get("name"));
		}).verifyComplete();
	}

	@Test
	public void testGetElicitationHandlerWithSyncMethod() {
		var provider = new AsyncMcpElicitationProvider(List.of(new SyncElicitationHandler()));
		assertThat(provider.getElicitationSpecifications()).isEmpty();
	}

	public static class TestElicitationHandler {

		@McpElicitation(clients = "my-client-id")
		public Mono<ElicitResult> handleElicitation(ElicitRequest request) {
			return Mono.just(new ElicitResult(ElicitResult.Action.ACCEPT,
					Map.of("name", "Async Test User", "message", request.message())));
		}

	}

	public static class SyncElicitationHandler {

		@McpElicitation(clients = "my-client-id")
		public ElicitResult handleElicitation(ElicitRequest request) {
			return new ElicitResult(ElicitResult.Action.ACCEPT,
					Map.of("name", "Sync Test User", "message", request.message()));
		}

	}

	public static class MultipleElicitationHandler {

		@McpElicitation(clients = "my-client-id")
		public Mono<ElicitResult> handleElicitation1(ElicitRequest request) {
			return Mono.just(new ElicitResult(ElicitResult.Action.ACCEPT, Map.of("handler", "1")));
		}

		@McpElicitation(clients = "my-client-id")
		public Mono<ElicitResult> handleElicitation2(ElicitRequest request) {
			return Mono.just(new ElicitResult(ElicitResult.Action.ACCEPT, Map.of("handler", "2")));
		}

	}

}
