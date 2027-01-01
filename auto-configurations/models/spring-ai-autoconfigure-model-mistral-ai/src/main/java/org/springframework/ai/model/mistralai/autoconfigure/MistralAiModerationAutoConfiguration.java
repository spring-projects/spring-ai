/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.mistralai.autoconfigure;

import org.springframework.ai.mistralai.api.MistralAiApi;
import org.springframework.ai.mistralai.api.MistralAiModerationApi;
import org.springframework.ai.mistralai.moderation.MistralAiModerationModel;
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
import org.springframework.web.client.ResponseErrorHandler;
import org.springframework.web.client.RestClient;

/**
 * Moderation {@link AutoConfiguration Auto-configuration} for Mistral AI.
 *
 * @author Ricken Bazolo
 * @author Yanming Zhou
 * @author Sebastien Deleuze
 * @author Nicolas Krier
 */
@AutoConfiguration
@EnableConfigurationProperties({ MistralAiCommonProperties.class, MistralAiModerationProperties.class })
@ConditionalOnProperty(name = SpringAIModelProperties.MODERATION_MODEL, havingValue = SpringAIModels.MISTRAL,
		matchIfMissing = true)
@ConditionalOnClass(MistralAiApi.class)
public class MistralAiModerationAutoConfiguration {

	@Bean
	@ConditionalOnMissingBean
	MistralAiModerationModel mistralAiModerationModel(MistralAiCommonProperties commonProperties,
			MistralAiModerationProperties moderationProperties, ObjectProvider<RetryTemplate> retryTemplate,
			ObjectProvider<RestClient.Builder> restClientBuilderProvider,
			ObjectProvider<ResponseErrorHandler> responseErrorHandler) {
		var mistralAiModerationApi = mistralAiModerationApi(commonProperties, moderationProperties,
				restClientBuilderProvider, responseErrorHandler);

		return MistralAiModerationModel.builder()
			.mistralAiModerationApi(mistralAiModerationApi)
			.retryTemplate(retryTemplate.getIfUnique(() -> RetryUtils.DEFAULT_RETRY_TEMPLATE))
			.options(moderationProperties.toOptions())
			.build();
	}

	private static MistralAiModerationApi mistralAiModerationApi(MistralAiCommonProperties commonProperties,
			MistralAiModerationProperties moderationProperties,
			ObjectProvider<RestClient.Builder> restClientBuilderProvider,
			ObjectProvider<ResponseErrorHandler> responseErrorHandler) {
		return MistralAiModerationApi.builder()
			.baseUrl(moderationProperties.getBaseUrlOrDefaultFrom(commonProperties))
			.apiKey(moderationProperties.getApiKeyOrDefaultFrom(commonProperties))
			.restClientBuilder(restClientBuilderProvider.getIfAvailable(RestClient::builder))
			.responseErrorHandler(responseErrorHandler.getIfAvailable(() -> RetryUtils.DEFAULT_RESPONSE_ERROR_HANDLER))
			.build();
	}

}
