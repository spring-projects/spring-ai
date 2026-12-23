/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.observation.conventions;

/**
 * Types of operations performed by AI systems. Inspired by the OpenTelemetry Semantic
 * Conventions for Generative AI.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 * @see <a href="https://opentelemetry.io/docs/specs/semconv/gen-ai">OpenTelemetry
 * Semantic Conventions for Generative AI</a>.
 */
public enum AiOperationType {

	// @formatter:off

	/**
	 * AI operation type for chat completion.
	 */
	CHAT("chat"),

	/**
	 * AI operation type for decision-model inference, which answers typed questions
	 * about an input.
	 */
	DECISION("decision"),

	/**
	 * AI operation type for embedding.
	 */
	EMBEDDING("embedding"),

	/**
	 * AI operation type for tool execution.
	 */
	EXECUTE_TOOL("execute_tool"),

	/**
	 * AI operation type for framework.
	 */
	FRAMEWORK("framework"),

	/**
	 * AI operation type for image.
	 */
	IMAGE("image"),

	/**
	 * AI operation type for text completion.
	 */
	TEXT_COMPLETION("text_completion"),

	/**
	 * AI operation type for text-to-speech.
	 */
	TEXT_TO_SPEECH("text_to_speech"),

	/**
	 * AI operation type for audio transcription.
	 */
	TRANSCRIPTION("transcription");

	private final String value;

	AiOperationType(String value) {
		this.value = value;
	}

	/**
	 * Return the value of the operation type.
	 * @return the value of the operation type
	 */
	public String value() {
		return this.value;
	}

	// @formatter:on

}
