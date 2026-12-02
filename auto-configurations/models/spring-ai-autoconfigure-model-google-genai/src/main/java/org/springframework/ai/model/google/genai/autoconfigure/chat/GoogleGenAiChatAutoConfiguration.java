/*
 * Copyright 2023-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.springframework.ai.model.google.genai.autoconfigure.chat;

import java.io.IOException;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import io.micrometer.observation.ObservationRegistry;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jspecify.annotations.Nullable;

import org.springframework.ai.chat.observation.ChatModelObservationConvention;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.ai.google.genai.cache.GoogleGenAiCachedContentService;
import org.springframework.ai.model.SpringAIModelProperties;
import org.springframework.ai.model.SpringAIModels;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.retry.RetryUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

/**
 * Auto-configuration for Google GenAI Chat.
 *
 * @author Christian Tzolov
 * @author Soby Chacko
 * @author Mark Pollack
 * @author Ilayaperumal Gopinathan
 * @author Yanming Zhou
 * @author Sebastien Deleuze
 * @since 1.1.0
 */
@AutoConfiguration
@ConditionalOnClass({ Client.class, GoogleGenAiChatModel.class })
@ConditionalOnProperty(name = SpringAIModelProperties.CHAT_MODEL, havingValue = SpringAIModels.GOOGLE_GEN_AI,
		matchIfMissing = true)
@EnableConfigurationProperties({ GoogleGenAiChatProperties.class, GoogleGenAiConnectionProperties.class })
public class GoogleGenAiChatAutoConfiguration {

	private static final Log logger = LogFactory.getLog(GoogleGenAiChatAutoConfiguration.class);

	/**
	 * The version of the Gemini Developer API that the client is built for. The SDK
	 * itself defaults to {@code v1}, which doesn't serve every model and feature that
	 * {@code v1beta} does. A client for Vertex AI keeps the default of the SDK.
	 */
	private static final String GEMINI_API_VERSION = "v1beta";

	/**
	 * The environment variable of the SDK that names the API version to use.
	 */
	private static final String API_VERSION_VARIABLE = "GOOGLE_GENAI_API_VERSION";

	/**
	 * Builds a client that authenticates with an API key. A Gemini Developer API client
	 * is built for {@code v1beta}, unless the {@code GOOGLE_GENAI_API_VERSION} variable
	 * of the SDK names a version, which the client then uses. When the environment of the
	 * SDK asks for Vertex AI, with {@code GOOGLE_GENAI_USE_VERTEXAI}, the API key makes a
	 * Vertex AI client instead, which keeps the version of the SDK since Vertex AI
	 * doesn't serve {@code v1beta}.
	 */
	static Client apiKeyClient(Client.Builder clientBuilder) {
		return apiKeyClient(clientBuilder, System.getenv(API_VERSION_VARIABLE));
	}

	static Client apiKeyClient(Client.Builder clientBuilder, @Nullable String environmentApiVersion) {
		Client client = clientBuilder.build();
		if (client.vertexAI() || StringUtils.hasText(environmentApiVersion)) {
			return client;
		}
		client.close();
		return clientBuilder.httpOptions(HttpOptions.builder().apiVersion(GEMINI_API_VERSION).build()).build();
	}

	@Bean
	@ConditionalOnMissingBean
	public Client googleGenAiClient(GoogleGenAiConnectionProperties properties) throws IOException {
		Client.Builder builder = Client.builder();

		boolean hasApiKey = StringUtils.hasText(properties.getApiKey());
		boolean hasProject = StringUtils.hasText(properties.getProjectId());
		boolean hasLocation = StringUtils.hasText(properties.getLocation());
		boolean hasVertexConfig = hasProject && hasLocation;

		// Ambiguity Guard: Professional logging
		if (hasApiKey && hasVertexConfig) {
			if (properties.isVertexAi()) {
				logger.info(
						"Both API Key and Vertex AI config detected. Vertex AI mode is explicitly enabled; the API key will be ignored.");
			}
			else {
				logger.warn("Both API Key and Vertex AI config detected. Defaulting to Gemini Developer API (API Key). "
						+ "To use Vertex AI instead, set 'spring.ai.google.genai.vertex-ai=true'.");
			}
		}

		// Mode Selection with Fail-Fast Validation
		if (properties.isVertexAi()) {
			if (!hasVertexConfig) {
				throw new IllegalStateException(
						"Vertex AI mode requires both 'project-id' and 'location' to be configured.");
			}
			configureVertexAi(builder, properties);
		}
		else if (hasApiKey) {
			return apiKeyClient(builder.apiKey(properties.getApiKey()));
		}
		else if (hasVertexConfig) {
			logger.debug("Project ID and Location detected. Defaulting to Vertex AI mode.");
			configureVertexAi(builder, properties);
		}
		else {
			throw new IllegalStateException("Incomplete Google GenAI configuration: Provide 'api-key' for Gemini API "
					+ "or 'project-id' and 'location' for Vertex AI.");
		}

		return builder.build();
	}

	private void configureVertexAi(Client.Builder builder, GoogleGenAiConnectionProperties props) throws IOException {
		Assert.hasText(props.getProjectId(), "Google GenAI project-id must be set for Vertex AI mode!");
		Assert.hasText(props.getLocation(), "Google GenAI location must be set for Vertex AI mode!");

		builder.project(props.getProjectId()).location(props.getLocation()).vertexAI(true);

		if (props.getCredentialsUri() != null) {
			try (var is = props.getCredentialsUri().getInputStream()) {
				builder.credentials(GoogleCredentials.fromStream(is));
			}
		}
	}

	@Bean
	@ConditionalOnMissingBean
	public GoogleGenAiChatModel googleGenAiChatModel(Client googleGenAiClient, GoogleGenAiChatProperties chatProperties,
			ToolCallingManager toolCallingManager, ObjectProvider<RetryTemplate> retryTemplate,
			ObjectProvider<ObservationRegistry> observationRegistry,
			ObjectProvider<ChatModelObservationConvention> observationConvention) {

		GoogleGenAiChatModel chatModel = GoogleGenAiChatModel.builder()
			.genAiClient(googleGenAiClient)
			.options(chatProperties.toOptions())
			.toolCallingManager(toolCallingManager)
			.retryTemplate(retryTemplate.getIfUnique(() -> RetryUtils.DEFAULT_RETRY_TEMPLATE))
			.observationRegistry(observationRegistry.getIfUnique(() -> ObservationRegistry.NOOP))
			.build();

		observationConvention.ifAvailable(chatModel::setObservationConvention);

		return chatModel;
	}

	@Bean
	@ConditionalOnBean(GoogleGenAiChatModel.class)
	@ConditionalOnMissingBean
	@Conditional(CachedContentServiceCondition.class)
	@ConditionalOnProperty(prefix = "spring.ai.google.genai.chat", name = "enable-cached-content", havingValue = "true",
			matchIfMissing = true)
	public @Nullable GoogleGenAiCachedContentService googleGenAiCachedContentService(GoogleGenAiChatModel chatModel) {
		// Extract the cached content service from the chat model
		// The CachedContentServiceCondition ensures this is not null
		return chatModel.getCachedContentService();
	}

}
