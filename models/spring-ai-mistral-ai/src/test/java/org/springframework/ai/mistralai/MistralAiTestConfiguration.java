/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mistralai;

import org.springframework.ai.mistralai.api.MistralAiApi;
import org.springframework.ai.mistralai.api.MistralAiModerationApi;
import org.springframework.ai.mistralai.moderation.MistralAiModerationModel;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.util.StringUtils;

/**
 * @author Jason Smith
 * @author Nicolas Krier
 * @author Sebastien Deleuze
 */
@SpringBootConfiguration
public class MistralAiTestConfiguration {

	private static String retrieveApiKey() {
		var apiKey = System.getenv("MISTRAL_AI_API_KEY");
		if (!StringUtils.hasText(apiKey)) {
			throw new IllegalArgumentException(
					"Missing MISTRAL_AI_API_KEY environment variable. Please set it to your Mistral AI API key.");
		}
		return apiKey;
	}

	@Bean
	public MistralAiApi mistralAiApi() {
		return MistralAiApi.builder().apiKey(retrieveApiKey()).build();
	}

	@Bean
	public MistralAiModerationApi mistralAiModerationApi() {
		return MistralAiModerationApi.builder().apiKey(retrieveApiKey()).build();
	}

	@Bean
	public MistralAiEmbeddingModel mistralAiEmbeddingModel(MistralAiApi api) {
		return MistralAiEmbeddingModel.builder().mistralAiApi(api).build();
	}

	@Bean
	public MistralAiChatModel mistralAiChatModel(MistralAiApi mistralAiApi) {
		return MistralAiChatModel.builder()
			.mistralAiApi(mistralAiApi)
			.options(MistralAiChatOptions.builder().model(MistralAiApi.ChatModel.MISTRAL_SMALL.getValue()).build())
			.build();
	}

	@Bean
	public MistralAiModerationModel mistralAiModerationModel(MistralAiModerationApi mistralAiModerationApi) {
		return MistralAiModerationModel.builder().mistralAiModerationApi(mistralAiModerationApi).build();
	}

}
