/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.server.webflux.autoconfigure.capabilities;

import io.modelcontextprotocol.spec.McpSchema;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.mcp.annotation.McpSampling;
import org.springframework.stereotype.Service;

@Service
public class McpHandlerService {

	private final ChatClient client;

	public McpHandlerService(ChatClient.Builder chatClientBuilder) {
		this.client = chatClientBuilder.build();
	}

	@McpSampling(clients = "server1")
	public McpSchema.CreateMessageResult samplingHandler(McpSchema.CreateMessageRequest llmRequest) {

		String userPrompt = ((McpSchema.TextContent) llmRequest.messages().get(0).content()).text();
		String modelHint = llmRequest.modelPreferences().hints().get(0).name();
		// In a real use-case, we would use the chat client to call the LLM again

		return McpSchema.CreateMessageResult
			.builder(McpSchema.Role.ASSISTANT, "Response " + userPrompt + " with model hint " + modelHint, modelHint)
			.build();
	}

}
