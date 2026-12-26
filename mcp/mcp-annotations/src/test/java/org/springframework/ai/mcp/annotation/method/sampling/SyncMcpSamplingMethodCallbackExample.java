/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.method.sampling;

import io.modelcontextprotocol.spec.McpSchema.CreateMessageRequest;
import io.modelcontextprotocol.spec.McpSchema.CreateMessageResult;
import io.modelcontextprotocol.spec.McpSchema.Role;
import io.modelcontextprotocol.spec.McpSchema.TextContent;

import org.springframework.ai.mcp.annotation.McpSampling;

/**
 * Example class with methods annotated with {@link McpSampling} for testing the
 * synchronous sampling method callback.
 *
 * @author Christian Tzolov
 */
public class SyncMcpSamplingMethodCallbackExample {

	/**
	 * Example method that handles a sampling request and returns a result.
	 * @param request The sampling request
	 * @return The sampling result
	 */
	@McpSampling(clients = "test-client")
	public CreateMessageResult handleSamplingRequest(CreateMessageRequest request) {
		// Process the request and return a result
		return CreateMessageResult
			.builder(Role.ASSISTANT, TextContent.builder("This is a response to the sampling request").build(),
					"test-model")
			.build();
	}

	/**
	 * Example method with an invalid return type.
	 * @param request The sampling request
	 * @return A string (invalid return type)
	 */
	@McpSampling(clients = "test-client")
	public String invalidReturnType(CreateMessageRequest request) {
		return "This method has an invalid return type";
	}

	/**
	 * Example method with an invalid parameter type.
	 * @param invalidParam An invalid parameter type
	 * @return The sampling result
	 */
	@McpSampling(clients = "test-client")
	public CreateMessageResult invalidParameterType(String invalidParam) {
		return CreateMessageResult
			.builder(Role.ASSISTANT, TextContent.builder("This method has an invalid parameter type").build(),
					"test-model")
			.build();
	}

	/**
	 * Example method with no parameters.
	 * @return The sampling result
	 */
	@McpSampling(clients = "test-client")
	public CreateMessageResult noParameters() {
		return CreateMessageResult
			.builder(Role.ASSISTANT, TextContent.builder("This method has no parameters").build(), "test-model")
			.build();
	}

	/**
	 * Example method with too many parameters.
	 * @param request The sampling request
	 * @param extraParam An extra parameter
	 * @return The sampling result
	 */
	@McpSampling(clients = "test-client")
	public CreateMessageResult tooManyParameters(CreateMessageRequest request, String extraParam) {
		return CreateMessageResult
			.builder(Role.ASSISTANT, TextContent.builder("This method has too many parameters").build(), "test-model")
			.build();
	}

}
