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

import org.springframework.ai.mcp.annotation.McpElicitation;
import org.springframework.ai.mcp.annotation.method.elicitation.SyncElicitationSpecification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Tests for {@link SyncMcpElicitationProvider}.
 *
 * @author Christian Tzolov
 */
public class SyncMcpElicitationProviderTests {

	@Test
	public void testGetElicitationHandler() {
		var provider = new SyncMcpElicitationProvider(List.of(new TestElicitationHandler()));
		SyncElicitationSpecification specification = provider.getElicitationSpecifications().get(0);
		Function<ElicitRequest, ElicitResult> handler = specification.elicitationHandler();

		assertNotNull(handler);

		ElicitRequest request = ElicitFormRequest
			.builder("Please provide your name",
					Map.of("type", "object", "properties", Map.of("name", Map.of("type", "string"))))
			.build();
		ElicitResult result = handler.apply(request);

		assertNotNull(result);
		assertEquals(ElicitResult.Action.ACCEPT, result.action());
		assertNotNull(result.content());
		assertEquals("Test User", result.content().get("name"));
	}

	public static class TestElicitationHandler {

		@McpElicitation(clients = "my-client-id")
		public ElicitResult handleElicitation(ElicitRequest request) {
			return new ElicitResult(ElicitResult.Action.ACCEPT,
					Map.of("name", "Test User", "message", request.message()));
		}

	}

	public static class MultipleElicitationHandler {

		@McpElicitation(clients = "my-client-id")
		public ElicitResult handleElicitation1(ElicitRequest request) {
			return new ElicitResult(ElicitResult.Action.ACCEPT, Map.of("handler", "1"));
		}

		@McpElicitation(clients = "my-client-id")
		public ElicitResult handleElicitation2(ElicitRequest request) {
			return new ElicitResult(ElicitResult.Action.ACCEPT, Map.of("handler", "2"));
		}

	}

}
