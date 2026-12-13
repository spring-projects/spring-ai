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

package org.springframework.ai.model.anthropic.autoconfigure;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.anthropic.models.messages.Metadata;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.ThinkingConfigAdaptive;
import com.anthropic.models.messages.ThinkingConfigDisabled;
import com.anthropic.models.messages.ThinkingConfigEnabled;
import com.anthropic.models.messages.ThinkingConfigParam;
import com.anthropic.models.messages.ToolChoice;
import com.anthropic.models.messages.ToolChoiceAny;
import com.anthropic.models.messages.ToolChoiceAuto;
import com.anthropic.models.messages.ToolChoiceNone;
import com.anthropic.models.messages.ToolChoiceTool;
import org.jspecify.annotations.Nullable;

import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.anthropic.AnthropicServiceTier;
import org.springframework.ai.anthropic.AnthropicWebSearchTool;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.DeprecatedConfigurationProperty;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

/**
 * Anthropic Chat autoconfiguration properties.
 *
 * @author Soby Chacko
 * @author Sebastien Deleuze
 * @author Bach Luu
 * @since 2.0.0
 */
@ConfigurationProperties(AnthropicChatProperties.CONFIG_PREFIX)
public class AnthropicChatProperties {

	public static final String CONFIG_PREFIX = "spring.ai.anthropic.chat";

	private @Nullable String model;

	private @Nullable Integer maxTokens;

	private @Nullable MetadataProperties metadata;

	private @Nullable List<String> stopSequences;

	private @Nullable Double temperature;

	private @Nullable Double topP;

	private @Nullable Integer topK;

	private @Nullable ToolChoiceProperties toolChoice;

	private @Nullable ThinkingProperties thinking;

	private @Nullable Boolean disableParallelToolUse;

	private @Nullable OutputConfigProperties outputConfig;

	private @Nullable AnthropicWebSearchTool webSearchTool;

	private @Nullable AnthropicServiceTier serviceTier;

	private @Nullable String inferenceGeo;

	private @Nullable AnthropicCacheProperties cacheOptions;

	private Map<String, String> httpHeaders = new HashMap<>();

	private boolean connectionPoolMetricsEnabled = false;

	private Options options = new Options();

	public AnthropicChatProperties() {
	}

	public @Nullable String getModel() {
		return this.model;
	}

	public void setModel(@Nullable String model) {
		this.model = model;
	}

	public @Nullable Integer getMaxTokens() {
		return this.maxTokens;
	}

	public void setMaxTokens(@Nullable Integer maxTokens) {
		this.maxTokens = maxTokens;
	}

	public @Nullable MetadataProperties getMetadata() {
		return this.metadata;
	}

	public void setMetadata(@Nullable MetadataProperties metadata) {
		this.metadata = metadata;
	}

	public @Nullable List<String> getStopSequences() {
		return this.stopSequences;
	}

	public void setStopSequences(@Nullable List<String> stopSequences) {
		this.stopSequences = stopSequences;
	}

	@DeprecatedConfigurationProperty(reason = "Anthropic API 2026-10-21 rejects sampling options")
	@Deprecated(since = "2.1.0", forRemoval = true)
	public @Nullable Double getTemperature() {
		return this.temperature;
	}

	@Deprecated(since = "2.1.0", forRemoval = true)
	public void setTemperature(@Nullable Double temperature) {
		this.temperature = temperature;
	}

	@DeprecatedConfigurationProperty(reason = "Anthropic API 2026-10-21 rejects sampling options")
	@Deprecated(since = "2.1.0", forRemoval = true)
	public @Nullable Double getTopP() {
		return this.topP;
	}

	@Deprecated(since = "2.1.0", forRemoval = true)
	public void setTopP(@Nullable Double topP) {
		this.topP = topP;
	}

	@DeprecatedConfigurationProperty(reason = "Anthropic API 2026-10-21 rejects sampling options")
	@Deprecated(since = "2.1.0", forRemoval = true)
	public @Nullable Integer getTopK() {
		return this.topK;
	}

	@Deprecated(since = "2.1.0", forRemoval = true)
	public void setTopK(@Nullable Integer topK) {
		this.topK = topK;
	}

	public @Nullable ToolChoiceProperties getToolChoice() {
		return this.toolChoice;
	}

	public void setToolChoice(@Nullable ToolChoiceProperties toolChoice) {
		this.toolChoice = toolChoice;
	}

	public @Nullable ThinkingProperties getThinking() {
		return this.thinking;
	}

	public void setThinking(@Nullable ThinkingProperties thinking) {
		this.thinking = thinking;
	}

	public @Nullable Boolean getDisableParallelToolUse() {
		return this.disableParallelToolUse;
	}

	public void setDisableParallelToolUse(@Nullable Boolean disableParallelToolUse) {
		this.disableParallelToolUse = disableParallelToolUse;
	}

	public @Nullable OutputConfigProperties getOutputConfig() {
		return this.outputConfig;
	}

	public void setOutputConfig(@Nullable OutputConfigProperties outputConfig) {
		this.outputConfig = outputConfig;
	}

	public @Nullable AnthropicWebSearchTool getWebSearchTool() {
		return this.webSearchTool;
	}

	public void setWebSearchTool(@Nullable AnthropicWebSearchTool webSearchTool) {
		this.webSearchTool = webSearchTool;
	}

	public @Nullable AnthropicServiceTier getServiceTier() {
		return this.serviceTier;
	}

	public void setServiceTier(@Nullable AnthropicServiceTier serviceTier) {
		this.serviceTier = serviceTier;
	}

	public @Nullable String getInferenceGeo() {
		return this.inferenceGeo;
	}

	public void setInferenceGeo(@Nullable String inferenceGeo) {
		this.inferenceGeo = inferenceGeo;
	}

	public @Nullable AnthropicCacheProperties getCacheOptions() {
		return this.cacheOptions;
	}

	public void setCacheOptions(@Nullable AnthropicCacheProperties cacheOptions) {
		this.cacheOptions = cacheOptions;
	}

	public Map<String, String> getHttpHeaders() {
		return this.httpHeaders;
	}

	public void setHttpHeaders(Map<String, String> httpHeaders) {
		this.httpHeaders = httpHeaders;
	}

	public boolean isConnectionPoolMetricsEnabled() {
		return this.connectionPoolMetricsEnabled;
	}

	public void setConnectionPoolMetricsEnabled(boolean connectionPoolMetricsEnabled) {
		this.connectionPoolMetricsEnabled = connectionPoolMetricsEnabled;
	}

	public AnthropicChatOptions toOptions() {
		return AnthropicChatOptions.builder()
			.model(this.getModel())
			.maxTokens(this.maxTokens)
			.metadata(this.metadata != null ? this.metadata.toMetadata() : null)
			.stopSequences(this.stopSequences)
			.temperature(this.temperature)
			.topP(this.topP)
			.topK(this.topK)
			.toolChoice(this.toolChoice != null ? this.toolChoice.toToolChoice() : null)
			.thinking(this.thinking != null ? this.thinking.toThinkingConfigParam() : null)
			.disableParallelToolUse(this.disableParallelToolUse)
			.outputConfig(this.outputConfig != null ? this.outputConfig.toOutputConfig() : null)
			.webSearchTool(this.webSearchTool)
			.serviceTier(this.serviceTier)
			.inferenceGeo(this.inferenceGeo)
			.cacheOptions(this.cacheOptions != null ? this.cacheOptions.toOptions() : null)
			.httpHeaders(this.httpHeaders)
			.build();
	}

	@DeprecatedConfigurationProperty(replacement = "spring.ai.anthropic.chat")
	@Deprecated(since = "2.0.0", forRemoval = true)
	public Options getOptions() {
		return this.options;
	}

	public void setOptions(Options options) {
		this.options = options;
	}

	public class Options {

		@DeprecatedConfigurationProperty(replacement = "spring.ai.anthropic.chat.model")
		@Deprecated(since = "2.0.0", forRemoval = true)
		public @Nullable String getModel() {
			return AnthropicChatProperties.this.getModel();
		}

		public void setModel(@Nullable String model) {
			AnthropicChatProperties.this.setModel(model);
		}

		@DeprecatedConfigurationProperty(replacement = "spring.ai.anthropic.chat.max-tokens")
		@Deprecated(since = "2.0.0", forRemoval = true)
		public @Nullable Integer getMaxTokens() {
			return AnthropicChatProperties.this.getMaxTokens();
		}

		public void setMaxTokens(@Nullable Integer maxTokens) {
			AnthropicChatProperties.this.setMaxTokens(maxTokens);
		}

		@DeprecatedConfigurationProperty(replacement = "spring.ai.anthropic.chat.metadata")
		@Deprecated(since = "2.0.0", forRemoval = true)
		public @Nullable MetadataProperties getMetadata() {
			return AnthropicChatProperties.this.getMetadata();
		}

		public void setMetadata(@Nullable MetadataProperties metadata) {
			AnthropicChatProperties.this.setMetadata(metadata);
		}

		@DeprecatedConfigurationProperty(replacement = "spring.ai.anthropic.chat.stop-sequences")
		@Deprecated(since = "2.0.0", forRemoval = true)
		public @Nullable List<String> getStopSequences() {
			return AnthropicChatProperties.this.getStopSequences();
		}

		public void setStopSequences(@Nullable List<String> stopSequences) {
			AnthropicChatProperties.this.setStopSequences(stopSequences);
		}

		@DeprecatedConfigurationProperty(reason = "Anthropic API 2026-10-21 rejects sampling options")
		@Deprecated(since = "2.0.0", forRemoval = true)
		public @Nullable Double getTemperature() {
			return AnthropicChatProperties.this.getTemperature();
		}

		public void setTemperature(@Nullable Double temperature) {
			AnthropicChatProperties.this.setTemperature(temperature);
		}

		@DeprecatedConfigurationProperty(reason = "Anthropic API 2026-10-21 rejects sampling options")
		@Deprecated(since = "2.0.0", forRemoval = true)
		public @Nullable Double getTopP() {
			return AnthropicChatProperties.this.getTopP();
		}

		public void setTopP(@Nullable Double topP) {
			AnthropicChatProperties.this.setTopP(topP);
		}

		@DeprecatedConfigurationProperty(reason = "Anthropic API 2026-10-21 rejects sampling options")
		@Deprecated(since = "2.0.0", forRemoval = true)
		public @Nullable Integer getTopK() {
			return AnthropicChatProperties.this.getTopK();
		}

		public void setTopK(@Nullable Integer topK) {
			AnthropicChatProperties.this.setTopK(topK);
		}

		@DeprecatedConfigurationProperty(replacement = "spring.ai.anthropic.chat.tool-choice")
		@Deprecated(since = "2.0.0", forRemoval = true)
		public @Nullable ToolChoiceProperties getToolChoice() {
			return AnthropicChatProperties.this.getToolChoice();
		}

		public void setToolChoice(@Nullable ToolChoiceProperties toolChoice) {
			AnthropicChatProperties.this.setToolChoice(toolChoice);
		}

		@DeprecatedConfigurationProperty(replacement = "spring.ai.anthropic.chat.thinking")
		@Deprecated(since = "2.0.0", forRemoval = true)
		public @Nullable ThinkingProperties getThinking() {
			return AnthropicChatProperties.this.getThinking();
		}

		public void setThinking(@Nullable ThinkingProperties thinking) {
			AnthropicChatProperties.this.setThinking(thinking);
		}

		@DeprecatedConfigurationProperty(replacement = "spring.ai.anthropic.chat.disable-parallel-tool-use")
		@Deprecated(since = "2.0.0", forRemoval = true)
		public @Nullable Boolean getDisableParallelToolUse() {
			return AnthropicChatProperties.this.getDisableParallelToolUse();
		}

		public void setDisableParallelToolUse(@Nullable Boolean disableParallelToolUse) {
			AnthropicChatProperties.this.setDisableParallelToolUse(disableParallelToolUse);
		}

		@DeprecatedConfigurationProperty(replacement = "spring.ai.anthropic.chat.output-config")
		@Deprecated(since = "2.0.0", forRemoval = true)
		public @Nullable OutputConfigProperties getOutputConfig() {
			return AnthropicChatProperties.this.getOutputConfig();
		}

		public void setOutputConfig(@Nullable OutputConfigProperties outputConfig) {
			AnthropicChatProperties.this.setOutputConfig(outputConfig);
		}

		@DeprecatedConfigurationProperty(replacement = "spring.ai.anthropic.chat.web-search-tool")
		@Deprecated(since = "2.0.0", forRemoval = true)
		public @Nullable AnthropicWebSearchTool getWebSearchTool() {
			return AnthropicChatProperties.this.getWebSearchTool();
		}

		public void setWebSearchTool(@Nullable AnthropicWebSearchTool webSearchTool) {
			AnthropicChatProperties.this.setWebSearchTool(webSearchTool);
		}

		@DeprecatedConfigurationProperty(replacement = "spring.ai.anthropic.chat.service-tier")
		@Deprecated(since = "2.0.0", forRemoval = true)
		public @Nullable AnthropicServiceTier getServiceTier() {
			return AnthropicChatProperties.this.getServiceTier();
		}

		public void setServiceTier(@Nullable AnthropicServiceTier serviceTier) {
			AnthropicChatProperties.this.setServiceTier(serviceTier);
		}

		@DeprecatedConfigurationProperty(replacement = "spring.ai.anthropic.chat.inference-geo")
		@Deprecated(since = "2.0.0", forRemoval = true)
		public @Nullable String getInferenceGeo() {
			return AnthropicChatProperties.this.getInferenceGeo();
		}

		public void setInferenceGeo(@Nullable String inferenceGeo) {
			AnthropicChatProperties.this.setInferenceGeo(inferenceGeo);
		}

		@DeprecatedConfigurationProperty(replacement = "spring.ai.anthropic.chat.cache-options")
		@Deprecated(since = "2.0.0", forRemoval = true)
		public @Nullable AnthropicCacheProperties getCacheOptions() {
			return AnthropicChatProperties.this.getCacheOptions();
		}

		public void setCacheOptions(@Nullable AnthropicCacheProperties cacheOptions) {
			AnthropicChatProperties.this.setCacheOptions(cacheOptions);
		}

		@DeprecatedConfigurationProperty(replacement = "spring.ai.anthropic.chat.http-headers")
		@Deprecated(since = "2.0.0", forRemoval = true)
		public Map<String, String> getHttpHeaders() {
			return AnthropicChatProperties.this.getHttpHeaders();
		}

		public void setHttpHeaders(Map<String, String> httpHeaders) {
			AnthropicChatProperties.this.setHttpHeaders(httpHeaders);
		}

	}

	/**
	 * Configuration properties for the thinking configuration of a request.
	 *
	 * @since 2.1.1
	 */
	public static class ThinkingProperties {

		/**
		 * How Claude thinks before it answers: with a thinking budget, adaptively, or not
		 * at all. The configurations a model accepts depend on the model.
		 */
		private @Nullable Type type;

		/**
		 * Thinking budget in tokens when the type is enabled. Must be at least 1024 and
		 * less than max-tokens.
		 */
		private @Nullable Long budgetTokens;

		/**
		 * How thinking content appears in the response when the type is enabled or
		 * adaptive.
		 */
		private @Nullable Display display;

		public @Nullable Type getType() {
			return this.type;
		}

		public void setType(@Nullable Type type) {
			this.type = type;
		}

		public @Nullable Long getBudgetTokens() {
			return this.budgetTokens;
		}

		public void setBudgetTokens(@Nullable Long budgetTokens) {
			this.budgetTokens = budgetTokens;
		}

		public @Nullable Display getDisplay() {
			return this.display;
		}

		public void setDisplay(@Nullable Display display) {
			this.display = display;
		}

		@Nullable ThinkingConfigParam toThinkingConfigParam() {
			if (this.type == null) {
				return null;
			}
			return switch (this.type) {
				case ENABLED -> {
					Long budget = this.budgetTokens;
					Assert.state(budget != null,
							"spring.ai.anthropic.chat.thinking.budget-tokens must be set when the thinking type is enabled");
					ThinkingConfigEnabled.Builder enabled = ThinkingConfigEnabled.builder().budgetTokens(budget);
					if (this.display != null) {
						enabled.display(this.display == Display.SUMMARIZED ? ThinkingConfigEnabled.Display.SUMMARIZED
								: ThinkingConfigEnabled.Display.OMITTED);
					}
					yield ThinkingConfigParam.ofEnabled(enabled.build());
				}
				case ADAPTIVE -> {
					ThinkingConfigAdaptive.Builder adaptive = ThinkingConfigAdaptive.builder();
					if (this.display != null) {
						adaptive.display(this.display == Display.SUMMARIZED ? ThinkingConfigAdaptive.Display.SUMMARIZED
								: ThinkingConfigAdaptive.Display.OMITTED);
					}
					yield ThinkingConfigParam.ofAdaptive(adaptive.build());
				}
				case DISABLED -> ThinkingConfigParam.ofDisabled(ThinkingConfigDisabled.builder().build());
			};
		}

		/**
		 * The types of thinking configuration.
		 */
		public enum Type {

			/**
			 * Think with a budget of tokens.
			 */
			ENABLED,

			/**
			 * Let Claude decide whether and how much to think.
			 */
			ADAPTIVE,

			/**
			 * Do not think.
			 */
			DISABLED

		}

		/**
		 * How thinking content appears in the response.
		 */
		public enum Display {

			/**
			 * Return a summary of the thinking.
			 */
			SUMMARIZED,

			/**
			 * Return no thinking content.
			 */
			OMITTED

		}

	}

	/**
	 * Configuration properties for the tool choice of a request.
	 *
	 * @since 2.1.1
	 */
	public static class ToolChoiceProperties {

		/**
		 * How Claude uses the tools it is given.
		 */
		private @Nullable Type type;

		/**
		 * Name of the tool Claude must use when the type is tool.
		 */
		private @Nullable String name;

		public @Nullable Type getType() {
			return this.type;
		}

		public void setType(@Nullable Type type) {
			this.type = type;
		}

		public @Nullable String getName() {
			return this.name;
		}

		public void setName(@Nullable String name) {
			this.name = name;
		}

		@Nullable ToolChoice toToolChoice() {
			if (this.type == null) {
				return null;
			}
			return switch (this.type) {
				case AUTO -> ToolChoice.ofAuto(ToolChoiceAuto.builder().build());
				case ANY -> ToolChoice.ofAny(ToolChoiceAny.builder().build());
				case TOOL -> {
					String toolName = this.name;
					Assert.state(StringUtils.hasText(toolName),
							"spring.ai.anthropic.chat.tool-choice.name must be set when the tool choice type is tool");
					yield ToolChoice.ofTool(ToolChoiceTool.builder().name(toolName).build());
				}
				case NONE -> ToolChoice.ofNone(ToolChoiceNone.builder().build());
			};
		}

		/**
		 * The types of tool choice.
		 */
		public enum Type {

			/**
			 * Let Claude decide whether to use a tool.
			 */
			AUTO,

			/**
			 * Use one of the tools.
			 */
			ANY,

			/**
			 * Use the tool that the name names.
			 */
			TOOL,

			/**
			 * Use no tool.
			 */
			NONE

		}

	}

	/**
	 * Configuration properties for the output configuration of a request.
	 *
	 * @since 2.1.1
	 */
	public static class OutputConfigProperties {

		/**
		 * How much effort Claude spends on the response. The levels a model accepts
		 * depend on the model.
		 */
		private @Nullable Effort effort;

		public @Nullable Effort getEffort() {
			return this.effort;
		}

		public void setEffort(@Nullable Effort effort) {
			this.effort = effort;
		}

		@Nullable OutputConfig toOutputConfig() {
			if (this.effort == null) {
				return null;
			}
			OutputConfig.Effort effort = switch (this.effort) {
				case LOW -> OutputConfig.Effort.LOW;
				case MEDIUM -> OutputConfig.Effort.MEDIUM;
				case HIGH -> OutputConfig.Effort.HIGH;
				case XHIGH -> OutputConfig.Effort.XHIGH;
				case MAX -> OutputConfig.Effort.MAX;
			};
			return OutputConfig.builder().effort(effort).build();
		}

		/**
		 * The effort levels.
		 */
		public enum Effort {

			/**
			 * Low effort.
			 */
			LOW,

			/**
			 * Medium effort.
			 */
			MEDIUM,

			/**
			 * High effort.
			 */
			HIGH,

			/**
			 * Extra high effort.
			 */
			XHIGH,

			/**
			 * Maximum effort.
			 */
			MAX

		}

	}

	/**
	 * Configuration properties for the metadata of a request.
	 *
	 * @since 2.1.1
	 */
	public static class MetadataProperties {

		/**
		 * External identifier of the user the request is made for, such as a UUID or a
		 * hash. Do not use a name, an email address or a phone number.
		 */
		private @Nullable String userId;

		public @Nullable String getUserId() {
			return this.userId;
		}

		public void setUserId(@Nullable String userId) {
			this.userId = userId;
		}

		@Nullable Metadata toMetadata() {
			return (StringUtils.hasText(this.userId) ? Metadata.builder().userId(this.userId).build() : null);
		}

	}

}
