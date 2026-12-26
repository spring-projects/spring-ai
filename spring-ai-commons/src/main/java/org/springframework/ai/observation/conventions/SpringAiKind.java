/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.observation.conventions;

/**
 * Types of Spring AI constructs which can be observed.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 */
public enum SpringAiKind {

	// @formatter:off

	/**
	 * Spring AI kind for advisor.
	 */
	ADVISOR("advisor"),

	/**
	 * Spring AI kind for chat client.
	 */
	CHAT_CLIENT("chat_client"),

	/**
	 * Spring AI kind for tool calling.
	 */
	TOOL_CALL("tool_call"),

	/**
	 * Spring AI kind for vector store.
	 */
	VECTOR_STORE("vector_store");

	private final String value;

	SpringAiKind(String value) {
		this.value = value;
	}

	/**
	 * Return the value of the Spring AI kind.
	 * @return the value of the Spring AI kind
	 */
	public String value() {
		return this.value;
	}

	// @formatter:on

}
