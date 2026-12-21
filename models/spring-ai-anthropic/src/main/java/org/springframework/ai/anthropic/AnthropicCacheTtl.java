/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.anthropic;

import com.anthropic.models.messages.CacheControlEphemeral;

/**
 * Anthropic cache TTL (time-to-live) options for specifying how long cached prompts
 * remain valid. Wraps the SDK's {@link CacheControlEphemeral.Ttl} enum values.
 *
 * @author Austin Dase
 * @author Soby Chacko
 * @since 1.1.0
 * @see <a href=
 * "https://docs.anthropic.com/en/docs/build-with-claude/prompt-caching#1-hour-cache-duration">Anthropic
 * Prompt Caching</a>
 */
public enum AnthropicCacheTtl {

	FIVE_MINUTES(CacheControlEphemeral.Ttl.TTL_5M),

	ONE_HOUR(CacheControlEphemeral.Ttl.TTL_1H);

	private final CacheControlEphemeral.Ttl sdkTtl;

	AnthropicCacheTtl(CacheControlEphemeral.Ttl sdkTtl) {
		this.sdkTtl = sdkTtl;
	}

	public CacheControlEphemeral.Ttl getSdkTtl() {
		return this.sdkTtl;
	}

}
