/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.google.genai.autoconfigure.decision;

import com.google.genai.Client;

import org.springframework.ai.google.genai.decision.GoogleGenAiDecisionConnectionDetails;
import org.springframework.ai.model.SpringAIModelProperties;
import org.springframework.ai.model.SpringAIModels;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.util.StringUtils;

/**
 * Auto-configuration for the Google GenAI decision connection. Like the decision model,
 * it backs off when another provider is selected for the decision model, so that an
 * application that doesn't use it needs no API key.
 *
 * @author Christian Tzolov
 * @since 2.1.1
 */
@AutoConfiguration
@ConditionalOnClass({ Client.class, GoogleGenAiDecisionConnectionDetails.class })
@ConditionalOnProperty(name = SpringAIModelProperties.DECISION_MODEL, havingValue = SpringAIModels.GOOGLE_GEN_AI,
		matchIfMissing = true)
@EnableConfigurationProperties(GoogleGenAiDecisionConnectionProperties.class)
public class GoogleGenAiDecisionConnectionAutoConfiguration {

	@Bean
	@ConditionalOnMissingBean
	public GoogleGenAiDecisionConnectionDetails googleGenAiDecisionConnectionDetails(
			GoogleGenAiDecisionConnectionProperties connectionProperties) {
		if (!StringUtils.hasText(connectionProperties.getApiKey())) {
			throw new IllegalStateException("Incomplete Google GenAI decision configuration: provide '"
					+ GoogleGenAiDecisionConnectionProperties.CONFIG_PREFIX
					+ ".api-key'. The Gemini Decisions API is served by the Gemini Developer API only.");
		}
		return GoogleGenAiDecisionConnectionDetails.builder()
			.apiKey(connectionProperties.getApiKey())
			.timeout(connectionProperties.getTimeout())
			.build();
	}

}
