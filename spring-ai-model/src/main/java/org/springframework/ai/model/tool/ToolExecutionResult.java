/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.tool;

import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.model.Generation;

/**
 * The result of a tool execution.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 */
public interface ToolExecutionResult {

	String FINISH_REASON = "returnDirect";

	String METADATA_TOOL_ID = "toolId";

	String METADATA_TOOL_NAME = "toolName";

	/**
	 * The history of messages exchanged during the conversation, including the tool
	 * execution result.
	 */
	List<Message> conversationHistory();

	/**
	 * Whether the tool execution result should be returned directly or passed back to the
	 * model.
	 */
	default boolean returnDirect() {
		return false;
	}

	/**
	 * Create a default {@link ToolExecutionResult} builder.
	 */
	static DefaultToolExecutionResult.Builder builder() {
		return DefaultToolExecutionResult.builder();
	}

	/**
	 * Build a list of {@link Generation} from the tool execution result, useful for
	 * sending the tool execution result to the client directly.
	 */
	static List<Generation> buildGenerations(ToolExecutionResult toolExecutionResult) {
		List<Message> conversationHistory = toolExecutionResult.conversationHistory();
		List<Generation> generations = new ArrayList<>();
		if (conversationHistory
			.get(conversationHistory.size() - 1) instanceof ToolResponseMessage toolResponseMessage) {
			toolResponseMessage.getResponses().forEach(response -> {
				AssistantMessage assistantMessage = new AssistantMessage(response.responseData());
				Generation generation = new Generation(assistantMessage,
						ChatGenerationMetadata.builder()
							.metadata(METADATA_TOOL_ID, response.id())
							.metadata(METADATA_TOOL_NAME, response.name())
							.finishReason(FINISH_REASON)
							.build());
				generations.add(generation);
			});
		}
		return generations;
	}

}
