/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.google.genai.autoconfigure.transcription;

import io.micrometer.observation.ObservationRegistry;

import org.springframework.ai.audio.transcription.observation.TranscriptionModelObservationConvention;
import org.springframework.ai.google.genai.transcription.GoogleGenAiTranscriptionConnectionDetails;
import org.springframework.ai.google.genai.transcription.GoogleGenAiTranscriptionModel;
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
 * Auto-configuration for Google GenAI Transcription.
 *
 * @author Olivier Le Quellec
 * @since 2.1.0
 */
@AutoConfiguration(after = GoogleGenAiTranscriptionConnectionAutoConfiguration.class)
@ConditionalOnClass(GoogleGenAiTranscriptionModel.class)
@ConditionalOnProperty(name = SpringAIModelProperties.AUDIO_TRANSCRIPTION_MODEL,
		havingValue = SpringAIModels.GOOGLE_GEN_AI, matchIfMissing = true)
@EnableConfigurationProperties(GoogleGenAiTranscriptionProperties.class)
public class GoogleGenAiTranscriptionAutoConfiguration {

	@Bean
	@ConditionalOnMissingBean
	public GoogleGenAiTranscriptionModel googleGenAiTranscriptionModel(
			GoogleGenAiTranscriptionConnectionDetails connectionDetails,
			GoogleGenAiTranscriptionProperties transcriptionProperties, ObjectProvider<RetryTemplate> retryTemplate,
			ObjectProvider<ObservationRegistry> observationRegistry,
			ObjectProvider<TranscriptionModelObservationConvention> observationConvention) {

		final GoogleGenAiTranscriptionModel transcriptionModel = GoogleGenAiTranscriptionModel.builder()
			.connectionDetails(connectionDetails)
			.options(transcriptionProperties.toOptions())
			.retryTemplate(retryTemplate.getIfUnique(() -> RetryUtils.DEFAULT_RETRY_TEMPLATE))
			.observationRegistry(observationRegistry.getIfUnique(() -> ObservationRegistry.NOOP))
			.build();

		observationConvention.ifAvailable(transcriptionModel::setObservationConvention);

		return transcriptionModel;
	}

}
