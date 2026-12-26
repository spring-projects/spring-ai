/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.method.elicitation;

import java.util.Map;

import io.modelcontextprotocol.spec.McpSchema.ElicitRequest;
import io.modelcontextprotocol.spec.McpSchema.ElicitResult;
import reactor.core.publisher.Mono;

import org.springframework.ai.mcp.annotation.McpElicitation;

/**
 * Example class demonstrating asynchronous elicitation method usage.
 *
 * @author Christian Tzolov
 */
public class AsyncMcpElicitationMethodCallbackExample {

	@McpElicitation(clients = "my-client-id")
	public Mono<ElicitResult> handleElicitationRequest(ElicitRequest request) {
		// Example implementation that accepts the request and returns some content
		return Mono.just(new ElicitResult(ElicitResult.Action.ACCEPT, Map.of("userInput", "Example async user input",
				"confirmed", true, "timestamp", System.currentTimeMillis())));
	}

	@McpElicitation(clients = "my-client-id")
	public Mono<ElicitResult> handleDeclineElicitationRequest(ElicitRequest request) {
		// Example implementation that declines the request after a delay
		return Mono.delay(java.time.Duration.ofMillis(100))
			.then(Mono.just(new ElicitResult(ElicitResult.Action.DECLINE, null)));
	}

	@McpElicitation(clients = "my-client-id")
	public ElicitResult handleSyncElicitationRequest(ElicitRequest request) {
		// Example implementation that returns synchronously but will be wrapped in Mono
		return new ElicitResult(ElicitResult.Action.ACCEPT, Map.of("syncResponse",
				"This was returned synchronously but wrapped in Mono", "requestMessage", request.message()));
	}

	@McpElicitation(clients = "my-client-id")
	public Mono<ElicitResult> handleCancelElicitationRequest(ElicitRequest request) {
		// Example implementation that cancels the request
		return Mono.just(new ElicitResult(ElicitResult.Action.CANCEL, null));
	}

	// Test methods for invalid scenarios

	@McpElicitation(clients = "my-client-id")
	public String invalidReturnType(ElicitRequest request) {
		return "Invalid return type";
	}

	@McpElicitation(clients = "my-client-id")
	public Mono<String> invalidMonoReturnType(ElicitRequest request) {
		return Mono.just("Invalid Mono return type");
	}

	@McpElicitation(clients = "my-client-id")
	public Mono<ElicitResult> invalidParameterType(String request) {
		return Mono.just(new ElicitResult(ElicitResult.Action.ACCEPT, Map.of("test", "value")));
	}

	@McpElicitation(clients = "my-client-id")
	public Mono<ElicitResult> noParameters() {
		return Mono.just(new ElicitResult(ElicitResult.Action.ACCEPT, Map.of("test", "value")));
	}

	@McpElicitation(clients = "my-client-id")
	public Mono<ElicitResult> tooManyParameters(ElicitRequest request, String extra) {
		return Mono.just(new ElicitResult(ElicitResult.Action.ACCEPT, Map.of("test", "value")));
	}

}
