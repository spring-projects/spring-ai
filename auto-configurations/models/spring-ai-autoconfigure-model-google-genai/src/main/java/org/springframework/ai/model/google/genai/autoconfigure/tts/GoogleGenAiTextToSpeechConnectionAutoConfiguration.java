/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.google.genai.autoconfigure.tts;

import java.io.IOException;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.genai.Client;

import org.springframework.ai.google.genai.tts.GoogleGenAiTextToSpeechConnectionDetails;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.util.StringUtils;

/**
 * Auto-configuration for the Google GenAI Gemini-TTS connection.
 *
 * @author Olivier Le Quellec
 * @since 2.0.2
 */
@AutoConfiguration
@ConditionalOnClass({ Client.class, GoogleGenAiTextToSpeechConnectionDetails.class })
@EnableConfigurationProperties(GoogleGenAiTextToSpeechConnectionProperties.class)
public class GoogleGenAiTextToSpeechConnectionAutoConfiguration {

	@Bean
	@ConditionalOnMissingBean
	public GoogleGenAiTextToSpeechConnectionDetails googleGenAiTextToSpeechConnectionDetails(
			GoogleGenAiTextToSpeechConnectionProperties connectionProperties) throws IOException {

		var connectionBuilder = GoogleGenAiTextToSpeechConnectionDetails.builder()
			.apiKey(connectionProperties.getApiKey())
			.projectId(connectionProperties.getProjectId())
			.location(connectionProperties.getLocation());

		if (!StringUtils.hasText(connectionProperties.getApiKey())
				&& connectionProperties.getCredentialsUri() != null) {
			try (var is = connectionProperties.getCredentialsUri().getInputStream()) {
				connectionBuilder.credentials(GoogleCredentials.fromStream(is));
			}
		}

		return connectionBuilder.build();
	}

}
