/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.anthropic;

import com.anthropic.models.messages.MessageCreateParams;

/**
 * Service tier for controlling capacity routing on Anthropic API requests.
 *
 * @author Soby Chacko
 * @since 1.0.0
 * @see <a href="https://docs.claude.com/en/api/service-tiers">Anthropic Service Tiers</a>
 */
public enum AnthropicServiceTier {

	/**
	 * Use priority capacity if available, otherwise fall back to standard capacity.
	 */
	AUTO,

	/**
	 * Always use standard capacity.
	 */
	STANDARD_ONLY;

	/**
	 * Converts this enum to the corresponding SDK {@link MessageCreateParams.ServiceTier}
	 * value.
	 * @return the SDK service tier
	 */
	public MessageCreateParams.ServiceTier toSdkServiceTier() {
		return switch (this) {
			case AUTO -> MessageCreateParams.ServiceTier.AUTO;
			case STANDARD_ONLY -> MessageCreateParams.ServiceTier.STANDARD_ONLY;
		};
	}

}
