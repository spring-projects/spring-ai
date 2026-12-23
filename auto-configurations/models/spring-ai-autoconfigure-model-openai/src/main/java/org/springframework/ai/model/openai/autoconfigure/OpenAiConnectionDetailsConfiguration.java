/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.openai.autoconfigure;

import org.jspecify.annotations.Nullable;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Registers the properties-backed {@link OpenAiConnectionDetails} unless the application
 * (or a service connection) already provides one.
 *
 * @author Thomas Vitale
 * @since 2.1.0
 */
@Configuration(proxyBeanMethods = false)
class OpenAiConnectionDetailsConfiguration {

	@Bean
	@ConditionalOnMissingBean(OpenAiConnectionDetails.class)
	PropertiesOpenAiConnectionDetails openAiConnectionDetails(OpenAiCommonProperties properties) {
		return new PropertiesOpenAiConnectionDetails(properties);
	}

	/**
	 * {@link OpenAiConnectionDetails} backed by the {@code spring.ai.openai.base-url} and
	 * {@code spring.ai.openai.api-key} properties.
	 */
	static final class PropertiesOpenAiConnectionDetails implements OpenAiConnectionDetails {

		private final AbstractOpenAiProperties properties;

		PropertiesOpenAiConnectionDetails(AbstractOpenAiProperties properties) {
			this.properties = properties;
		}

		@Override
		public @Nullable String getBaseUrl() {
			return this.properties.getBaseUrl();
		}

		@Override
		public @Nullable String getApiKey() {
			return this.properties.getApiKey();
		}

	}

}
