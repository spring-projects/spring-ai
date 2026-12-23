/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.google.genai.autoconfigure.tts;

import io.micrometer.observation.ObservationRegistry;

import org.springframework.ai.audio.tts.observation.TextToSpeechModelObservationConvention;
import org.springframework.ai.google.genai.tts.GoogleGenAiTextToSpeechConnectionDetails;
import org.springframework.ai.google.genai.tts.GoogleGenAiTextToSpeechModel;
import org.springframework.ai.model.SpringAIModelProperties;
import org.springframework.ai.model.SpringAIModels;
import org.springframework.ai.retry.RetryUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.core.retry.RetryTemplate;

/**
 * Auto-configuration for the Google GenAI Gemini-TTS text-to-speech model.
 *
 * @author Olivier Le Quellec
 * @since 2.0.2
 */
@AutoConfiguration(after = GoogleGenAiTextToSpeechConnectionAutoConfiguration.class)
@ConditionalOnClass(GoogleGenAiTextToSpeechModel.class)
@ConditionalOnProperty(name = SpringAIModelProperties.AUDIO_SPEECH_MODEL, havingValue = SpringAIModels.GOOGLE_GEN_AI,
		matchIfMissing = true)
@EnableConfigurationProperties(GoogleGenAiTextToSpeechProperties.class)
public class GoogleGenAiTextToSpeechAutoConfiguration {

	@Bean
	@ConditionalOnMissingBean
	public GoogleGenAiTextToSpeechModel googleGenAiTextToSpeechModel(
			GoogleGenAiTextToSpeechConnectionDetails connectionDetails,
			GoogleGenAiTextToSpeechProperties speechProperties, ObjectProvider<RetryTemplate> retryTemplate,
			ObjectProvider<ObservationRegistry> observationRegistry,
			ObjectProvider<TextToSpeechModelObservationConvention> observationConvention) {

		final GoogleGenAiTextToSpeechModel textToSpeechModel = GoogleGenAiTextToSpeechModel.builder()
			.connectionDetails(connectionDetails)
			.options(speechProperties.toOptions())
			.retryTemplate(retryTemplate.getIfUnique(() -> RetryUtils.DEFAULT_RETRY_TEMPLATE))
			.observationRegistry(observationRegistry.getIfUnique(() -> ObservationRegistry.NOOP))
			.build();

		observationConvention.ifAvailable(textToSpeechModel::setObservationConvention);

		return textToSpeechModel;
	}

}
