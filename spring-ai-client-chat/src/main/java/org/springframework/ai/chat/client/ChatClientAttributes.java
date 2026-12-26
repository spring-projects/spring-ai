/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client;

/**
 * Common attributes used in {@link ChatClient} context.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 */
public enum ChatClientAttributes {

	//@formatter:off

	OUTPUT_FORMAT("spring.ai.chat.client.output.format"),

	STRUCTURED_OUTPUT_SCHEMA("spring.ai.chat.client.structured.output.schema"),

	STRUCTURED_OUTPUT_NATIVE("spring.ai.chat.client.structured.output.native"),

	/**
	 * Deprecated in favor of {@link #TOOL_CALLING_ADVISOR_AUTO_REGISTER}.
	 */
	@Deprecated(since = "2.0.0", forRemoval = true)
	TOOL_CALL_ADVISOR_AUTO_REGISTER("spring.ai.chat.client.tool.calling.advisor.auto-register"),

	TOOL_CALLING_ADVISOR_AUTO_REGISTER("spring.ai.chat.client.tool.calling.advisor.auto-register");

	//@formatter:on

	private final String key;

	ChatClientAttributes(String key) {
		this.key = key;
	}

	public String getKey() {
		return this.key;
	}

}
