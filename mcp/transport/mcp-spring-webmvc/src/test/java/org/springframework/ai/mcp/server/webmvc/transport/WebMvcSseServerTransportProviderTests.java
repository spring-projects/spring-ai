/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.server.webmvc.transport;

import java.util.Map;

import io.modelcontextprotocol.spec.McpServerSession;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.test.web.servlet.client.MockMvcWebTestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link WebMvcSseServerTransportProvider}.
 *
 * @author Dimitar Proynov
 */
class WebMvcSseServerTransportProviderTests {

	private static final String TOOL_CALL_REQUEST = """
			{"jsonrpc":"2.0","id":"1","method":"tools/call","params":{"name":"read","arguments":{}}}""";

	@Test
	@SuppressWarnings("unchecked")
	void internalErrorResponseDoesNotLeakExceptionMessageToClient() {
		String sensitiveDetail = "/opt/app/config/prod-secrets.yaml (No such file or directory)";

		// A registered handler throws an exception whose message embeds sensitive
		// internal detail that must not reach the remote client.
		McpServerSession session = mock(McpServerSession.class);
		when(session.handle(any())).thenReturn(Mono.error(new RuntimeException(sensitiveDetail)));

		WebMvcSseServerTransportProvider provider = WebMvcSseServerTransportProvider.builder().build();
		Map<String, McpServerSession> sessions = (Map<String, McpServerSession>) ReflectionTestUtils.getField(provider,
				"sessions");
		sessions.put("test-session", session);

		WebTestClient client = MockMvcWebTestClient.bindToRouterFunction(provider.getRouterFunction()).build();

		client.post()
			.uri(uriBuilder -> uriBuilder.path("/mcp/message").queryParam("sessionId", "test-session").build())
			.contentType(MediaType.APPLICATION_JSON)
			.bodyValue(TOOL_CALL_REQUEST)
			.exchange()
			.expectStatus()
			.isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
			.expectBody(String.class)
			.value(body -> assertThat(body).contains("Internal server error. Check server logs for details.")
				.doesNotContain(sensitiveDetail)
				.doesNotContain("stackTrace")
				.doesNotContain("localizedMessage")
				.doesNotContain("suppressed")
				.contains("\"jsonrpc\":\"2.0\"")
				.contains("\"code\":-32603"));
	}

	@Test
	@SuppressWarnings("unchecked")
	void oversizedRequestIsRejected() {
		McpServerSession session = mock(McpServerSession.class);

		WebMvcSseServerTransportProvider provider = WebMvcSseServerTransportProvider.builder()
			.maxRequestSize(TOOL_CALL_REQUEST.length() - 1)
			.build();
		Map<String, McpServerSession> sessions = (Map<String, McpServerSession>) ReflectionTestUtils.getField(provider,
				"sessions");
		sessions.put("test-session", session);

		WebTestClient client = MockMvcWebTestClient.bindToRouterFunction(provider.getRouterFunction()).build();

		client.post()
			.uri(uriBuilder -> uriBuilder.path("/mcp/message").queryParam("sessionId", "test-session").build())
			.contentType(MediaType.APPLICATION_JSON)
			.bodyValue(TOOL_CALL_REQUEST)
			.exchange()
			.expectStatus()
			.isEqualTo(HttpStatus.CONTENT_TOO_LARGE);
		verifyNoInteractions(session);
	}

}
