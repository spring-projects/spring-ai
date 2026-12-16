/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.bedrock.converse.api;

/**
 * AWS Bedrock cache TTL options for specifying how long cached prompts remain valid.
 *
 * @author Yash Rawal
 * @since 2.0.1
 * @see <a href=
 * "https://docs.aws.amazon.com/bedrock/latest/userguide/prompt-caching.html">AWS Bedrock
 * Prompt Caching</a>
 */
public enum BedrockCacheTtl {

	FIVE_MINUTES("5m"),

	ONE_HOUR("1h");

	private final String value;

	BedrockCacheTtl(String value) {
		this.value = value;
	}

	public String getValue() {
		return this.value;
	}

}
