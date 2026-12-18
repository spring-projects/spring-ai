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

package org.springframework.ai.model.tool.autoconfigure;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import io.micrometer.observation.ObservationRegistry;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jspecify.annotations.Nullable;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.model.tool.ToolCallConfirmationPolicy;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.execution.DefaultToolExecutionExceptionProcessor;
import org.springframework.ai.tool.execution.ToolExecutionExceptionProcessor;
import org.springframework.ai.tool.observation.ToolCallingContentObservationFilter;
import org.springframework.ai.tool.observation.ToolCallingObservationConvention;
import org.springframework.ai.tool.resolution.DelegatingToolCallbackResolver;
import org.springframework.ai.tool.resolution.StaticToolCallbackResolver;
import org.springframework.ai.tool.resolution.ToolCallbackResolver;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.ResolvableType;
import org.springframework.util.ClassUtils;

/**
 * Auto-configuration for common tool calling features of {@link ChatModel}.
 *
 * @author Thomas Vitale
 * @author Christian Tzolov
 * @author Daniel Garnier-Moiroux
 * @since 1.0.0
 */
@AutoConfiguration
@ConditionalOnClass(ChatModel.class)
@EnableConfigurationProperties(ToolCallingProperties.class)
public class ToolCallingAutoConfiguration {

	private static final Log logger = LogFactory.getLog(ToolCallingAutoConfiguration.class);

	/**
	 * Value a {@code spring.ai.tools.limits.*} property can be set to in order to disable
	 * that limit entirely, translated into the corresponding
	 * {@code unlimited*}/{@code excludeToolFromLimit} builder call below.
	 */
	private static final int UNLIMITED = -1;

	/**
	 * The MCP tool callback providers, whose tools are not resolved at startup.
	 */
	private static final Set<String> MCP_TOOL_CALLBACK_PROVIDERS = Set.of(
			"org.springframework.ai.mcp.SyncMcpToolCallbackProvider",
			"org.springframework.ai.mcp.AsyncMcpToolCallbackProvider",
			"org.springframework.ai.mcp.modern.client.SyncModernMcpToolCallbackProvider",
			"org.springframework.ai.mcp.modern.client.AsyncModernMcpToolCallbackProvider");

	/**
	 * The default {@link ToolCallbackResolver} resolves tools by name for methods,
	 * functions, and {@link ToolCallbackProvider} beans.
	 * <p>
	 * MCP providers are excluded, to avoid initializing them early with #listTools().
	 */
	@Bean
	@ConditionalOnMissingBean
	ToolCallbackResolver toolCallbackResolver(
			GenericApplicationContext applicationContext, // @formatter:off
			List<ToolCallback> toolCallbacks,
			// Deprecated in favor of the tcbProviders. Kept for backward compatibility.
			ObjectProvider<List<ToolCallbackProvider>> tcbProviderList,
			ObjectProvider<ToolCallbackProvider> tcbProviders) { // @formatter:on

		List<ToolCallback> allFunctionAndToolCallbacks = new ArrayList<>(toolCallbacks);

		// Merge ToolCallbackProviders from both ObjectProviders.
		List<ToolCallbackProvider> totalToolCallbackProviders = new ArrayList<>(
				tcbProviderList.stream().flatMap(List::stream).toList());
		totalToolCallbackProviders.addAll(tcbProviders.stream().toList());

		// De-duplicate ToolCallbackProviders
		totalToolCallbackProviders = totalToolCallbackProviders.stream().distinct().toList();

		totalToolCallbackProviders.stream()
			.filter(pr -> !isMcpToolCallbackProvider(ResolvableType.forInstance(pr)))
			.map(pr -> List.of(pr.getToolCallbacks()))
			.forEach(allFunctionAndToolCallbacks::addAll);

		var staticToolCallbackResolver = new StaticToolCallbackResolver(allFunctionAndToolCallbacks);

		return new DelegatingToolCallbackResolver(List.of(staticToolCallbackResolver));
	}

	private static boolean isMcpToolCallbackProvider(ResolvableType type) {
		if (MCP_TOOL_CALLBACK_PROVIDERS.contains(type.getType().getTypeName())) {
			return true;
		}
		var superType = type.getSuperType();
		return superType != ResolvableType.NONE && isMcpToolCallbackProvider(superType);
	}

	@Bean
	@ConditionalOnMissingBean
	ToolExecutionExceptionProcessor toolExecutionExceptionProcessor(ToolCallingProperties properties) {
		ArrayList<Class<? extends RuntimeException>> rethrownExceptions = new ArrayList<>();

		// ClientAuthorizationException is used by Spring Security in oauth2 flows,
		// for example with ServletOAuth2AuthorizedClientExchangeFilterFunction and
		// OAuth2ClientHttpRequestInterceptor.
		Class<? extends RuntimeException> oauth2Exception = getClassOrNull(
				"org.springframework.security.oauth2.client.ClientAuthorizationException");
		if (oauth2Exception != null) {
			rethrownExceptions.add(oauth2Exception);
		}

		return DefaultToolExecutionExceptionProcessor.builder()
			.alwaysThrow(properties.isThrowExceptionOnError())
			.rethrowExceptions(rethrownExceptions)
			.build();
	}

	@Bean
	@ConditionalOnMissingBean
	ToolCallingManager toolCallingManager(ToolCallbackResolver toolCallbackResolver,
			ToolExecutionExceptionProcessor toolExecutionExceptionProcessor, ToolCallingProperties properties,
			ObjectProvider<ObservationRegistry> observationRegistry,
			ObjectProvider<ToolCallingObservationConvention> observationConvention,
			ObjectProvider<ToolCallConfirmationPolicy> confirmationPolicies) {
		var builder = ToolCallingManager.builder()
			.observationRegistry(observationRegistry.getIfUnique(() -> ObservationRegistry.NOOP))
			.toolCallbackResolver(toolCallbackResolver)
			.toolExecutionExceptionProcessor(toolExecutionExceptionProcessor)
			.resolutionFallbackEnabled(properties.getResolution().getFallback().isEnabled())
			.toolCallConfirmationPolicy(
					confirmationPolicy(properties.getConfirmation(), confirmationPolicies.orderedStream().toList()));

		ToolCallingProperties.Limits limits = properties.getLimits();

		Integer maxCallsPerToolDefault = limits.getMaxCallsPerToolDefault();
		if (maxCallsPerToolDefault != null) {
			if (maxCallsPerToolDefault == UNLIMITED) {
				builder.unlimitedCallsPerTool();
			}
			else {
				builder.maxCallsPerTool(maxCallsPerToolDefault);
			}
		}

		limits.getMaxCallsPerTool().forEach((toolName, maxCalls) -> {
			if (maxCalls == UNLIMITED) {
				builder.excludeToolFromLimit(toolName);
			}
			else {
				builder.maxCallsPerTool(toolName, maxCalls);
			}
		});

		limits.getExcludedTools().forEach(builder::excludeToolFromLimit);

		Integer maxTotalToolCalls = limits.getMaxTotalToolCalls();
		if (maxTotalToolCalls != null) {
			if (maxTotalToolCalls == UNLIMITED) {
				builder.unlimitedTotalToolCalls();
			}
			else {
				builder.maxTotalToolCalls(maxTotalToolCalls);
			}
		}

		builder.onLimitExceeded(limits.getOnLimitExceeded());

		var toolCallingManager = builder.build();

		observationConvention.ifAvailable(toolCallingManager::setObservationConvention);

		return toolCallingManager;
	}

	@Bean
	@ConditionalOnMissingBean
	@ConditionalOnProperty(prefix = ToolCallingProperties.CONFIG_PREFIX + ".observations", name = "include-content",
			havingValue = "true")
	ToolCallingContentObservationFilter toolCallingContentObservationFilter() {
		logger.warn(
				"You have enabled the inclusion of the tool call arguments and result in the observations, with the risk of exposing sensitive or private information. Please, be careful!");
		return new ToolCallingContentObservationFilter();
	}

	/**
	 * The policy the properties and the {@link ToolCallConfirmationPolicy} beans make
	 * together. They are combined with {@link ToolCallConfirmationPolicy#or}, so that a
	 * property or a bean can only add calls that need confirmation, never remove them.
	 * The one way to stop honoring the tools' {@code requiresConfirmation} flag is the
	 * explicit {@code spring.ai.tools.confirmation.enabled=false}.
	 */
	static ToolCallConfirmationPolicy confirmationPolicy(ToolCallingProperties.Confirmation confirmation,
			List<ToolCallConfirmationPolicy> beans) {
		ToolCallConfirmationPolicy policy;
		if (confirmation.isEnabled()) {
			policy = ToolCallConfirmationPolicy.fromToolMetadata();
		}
		else {
			logger.warn("Tool call confirmation is disabled (" + ToolCallingProperties.CONFIG_PREFIX
					+ ".confirmation.enabled=false): tools marked requiresConfirmation run as soon as the model "
					+ "calls them, without a person's confirmation.");
			policy = ToolCallConfirmationPolicy.none();
		}
		if (!confirmation.getTools().isEmpty()) {
			policy = policy.or(ToolCallConfirmationPolicy.forTools(confirmation.getTools().toArray(String[]::new)));
		}
		List<String> allExcept = confirmation.getAllExcept();
		if (allExcept != null) {
			policy = policy.or(ToolCallConfirmationPolicy.allExcept(allExcept.toArray(String[]::new)));
		}
		for (ToolCallConfirmationPolicy bean : beans) {
			policy = policy.or(bean);
		}
		return policy;
	}

	private static @Nullable Class<? extends RuntimeException> getClassOrNull(String className) {
		try {
			Class<?> clazz = ClassUtils.forName(className, null);
			if (RuntimeException.class.isAssignableFrom(clazz)) {
				return (Class<? extends RuntimeException>) clazz;
			}
			else {
				if (logger.isDebugEnabled()) {
					logger.debug("Class " + className + " is not a subclass of RuntimeException");
				}
			}
		}
		catch (ClassNotFoundException e) {
			if (logger.isDebugEnabled()) {
				logger.debug("Cannot load class: " + className);
			}
		}
		catch (Exception e) {
			if (logger.isDebugEnabled()) {
				logger.debug("Error loading class: " + className, e);
			}
		}
		return null;
	}

}
