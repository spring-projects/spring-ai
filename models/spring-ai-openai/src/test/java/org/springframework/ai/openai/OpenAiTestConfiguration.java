/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.openai;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Context configuration for OpenAI Java SDK tests.
 *
 * @author Julien Dubois
 * @author Soby Chacko
 * @author Thomas Vitale
 */
@SpringBootConfiguration
public class OpenAiTestConfiguration {

	@Bean
	public OpenAiEmbeddingModel openAiEmbeddingModel() {
		return OpenAiEmbeddingModel.builder().build();
	}

	@Bean
	public OpenAiImageModel openAiImageModel() {
		return OpenAiImageModel.builder().build();
	}

	@Bean
	public OpenAiChatModel openAiChatModel() {
		return OpenAiChatModel.builder().build();
	}

	@Bean
	public OpenAiAudioTranscriptionModel openAiSdkAudioTranscriptionModel() {
		return OpenAiAudioTranscriptionModel.builder().build();
	}

	@Bean
	public OpenAiAudioSpeechModel openAiAudioSpeechModel() {
		return OpenAiAudioSpeechModel.builder().build();
	}

	@Bean
	public OpenAiModerationModel openAiModerationModel() {
		return OpenAiModerationModel.builder().build();
	}

	@Bean
	public OpenAiDecisionModel openAiDecisionModel() {
		return OpenAiDecisionModel.builder().build();
	}

}
