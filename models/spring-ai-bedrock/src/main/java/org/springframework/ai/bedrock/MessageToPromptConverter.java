/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.bedrock;

import java.util.List;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;

/**
 * Converts a list of messages to a prompt for bedrock models.
 *
 * @author Christian Tzolov
 * @since 1.0.0
 */
public final class MessageToPromptConverter {

	private static final String HUMAN_PROMPT = "Human:";

	private static final String ASSISTANT_PROMPT = "Assistant:";

	private final String lineSeparator;

	private String humanPrompt = HUMAN_PROMPT;

	private String assistantPrompt = ASSISTANT_PROMPT;

	private MessageToPromptConverter(String lineSeparator) {
		this.lineSeparator = lineSeparator;
	}

	public static MessageToPromptConverter create() {
		return create(System.lineSeparator());
	}

	public static MessageToPromptConverter create(String lineSeparator) {
		return new MessageToPromptConverter(lineSeparator);
	}

	public MessageToPromptConverter withHumanPrompt(String humanPrompt) {
		this.humanPrompt = humanPrompt;
		return this;
	}

	public MessageToPromptConverter withAssistantPrompt(String assistantPrompt) {
		this.assistantPrompt = assistantPrompt;
		return this;
	}

	public String toPrompt(List<Message> messages) {

		final String systemMessages = messages.stream()
			.filter(message -> message.getMessageType() == MessageType.SYSTEM)
			.map(Message::getText)
			.collect(Collectors.joining(System.lineSeparator()));

		final String userMessages = messages.stream()
			.filter(message -> message.getMessageType() == MessageType.USER
					|| message.getMessageType() == MessageType.ASSISTANT)
			.map(this::messageToString)
			.collect(Collectors.joining(System.lineSeparator()));

		// Related to: https://github.com/spring-projects/spring-ai/issues/404
		return systemMessages + this.lineSeparator + this.lineSeparator + userMessages + this.lineSeparator
				+ ASSISTANT_PROMPT;
	}

	protected @Nullable String messageToString(Message message) {
		return switch (message.getMessageType()) {
			case SYSTEM -> message.getText();
			case USER -> this.humanPrompt + " " + message.getText();
			case ASSISTANT -> this.assistantPrompt + " " + message.getText();
			case TOOL ->
				throw new IllegalArgumentException("Tool execution results are not supported for Bedrock models");
		};

	}

}
