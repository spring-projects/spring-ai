/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.anthropic.autoconfigure;

import java.util.List;

import com.anthropic.client.AnthropicClient;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.ObservationRegistry;

import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.anthropic.http.okhttp.AnthropicHttpClientBuilderCustomizer;
import org.springframework.ai.chat.observation.ChatModelObservationConvention;
import org.springframework.ai.model.SpringAIModelProperties;
import org.springframework.ai.model.SpringAIModels;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * {@link AutoConfiguration Auto-configuration} for Anthropic Chat Model.
 *
 * @author Soby Chacko
 * @author Sebastien Deleuze
 * @author Ilayaperumal Gopinathan
 * @since 2.0.0
 */
@AutoConfiguration
@EnableConfigurationProperties({ AnthropicConnectionProperties.class, AnthropicChatProperties.class })
@ConditionalOnClass(AnthropicClient.class)
@ConditionalOnProperty(name = SpringAIModelProperties.CHAT_MODEL, havingValue = SpringAIModels.ANTHROPIC,
		matchIfMissing = true)
public class AnthropicChatAutoConfiguration {

	@Bean
	@ConditionalOnMissingBean
	public AnthropicChatModel anthropicChatModel(AnthropicConnectionProperties connectionProperties,
			AnthropicChatProperties chatProperties, ToolCallingManager toolCallingManager,
			ObjectProvider<ObservationRegistry> observationRegistry, ObjectProvider<MeterRegistry> meterRegistry,
			ObjectProvider<ChatModelObservationConvention> observationConvention,
			ObjectProvider<AnthropicHttpClientBuilderCustomizer> httpClientBuilderCustomizers) {

		AnthropicChatOptions.Builder builder = chatProperties.toOptions().mutate();
		if (connectionProperties.getApiKey() != null) {
			builder.apiKey(connectionProperties.getApiKey());
		}
		if (connectionProperties.getBaseUrl() != null) {
			builder.baseUrl(connectionProperties.getBaseUrl());
		}
		if (connectionProperties.getTimeout() != null) {
			builder.timeout(connectionProperties.getTimeout());
		}
		if (connectionProperties.getMaxRetries() != null) {
			builder.maxRetries(connectionProperties.getMaxRetries());
		}
		if (connectionProperties.getProxy() != null) {
			builder.proxy(connectionProperties.getProxy());
		}
		if (!connectionProperties.getCustomHeaders().isEmpty()) {
			builder.customHeaders(connectionProperties.getCustomHeaders());
		}
		AnthropicChatOptions options = builder.build();

		List<AnthropicHttpClientBuilderCustomizer> customizers = httpClientBuilderCustomizers.orderedStream().toList();

		var chatModel = AnthropicChatModel.builder()
			.options(options)
			.toolCallingManager(toolCallingManager)
			.observationRegistry(observationRegistry.getIfUnique(() -> ObservationRegistry.NOOP))
			.meterRegistry(chatProperties.isConnectionPoolMetricsEnabled() ? meterRegistry.getIfAvailable() : null)
			.httpClientBuilderCustomizers(customizers)
			.build();

		observationConvention.ifAvailable(chatModel::setObservationConvention);

		return chatModel;
	}

}
