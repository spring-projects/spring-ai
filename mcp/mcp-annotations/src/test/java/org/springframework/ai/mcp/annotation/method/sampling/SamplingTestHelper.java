/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.method.sampling;

import java.util.List;

import io.modelcontextprotocol.spec.McpSchema.CreateMessageRequest;
import io.modelcontextprotocol.spec.McpSchema.ModelPreferences;
import io.modelcontextprotocol.spec.McpSchema.Role;
import io.modelcontextprotocol.spec.McpSchema.SamplingMessage;
import io.modelcontextprotocol.spec.McpSchema.TextContent;

/**
 * Test helper for sampling tests.
 *
 * @author Christian Tzolov
 */
public final class SamplingTestHelper {

	private SamplingTestHelper() {
	}

	/**
	 * Helper method to create a sample request.
	 * @return A sample request
	 */
	public static CreateMessageRequest createSampleRequest() {
		SamplingMessage userMessage = SamplingMessage
			.builder(Role.USER, TextContent.builder("Hello, can you help me with a task?").build())
			.build();

		return CreateMessageRequest.builder(List.of(userMessage), 100)
			.modelPreferences(ModelPreferences.builder().addHint("claude-3-haiku").build())
			.systemPrompt("You are a helpful assistant.")
			.temperature(0.7)
			.build();
	}

}
