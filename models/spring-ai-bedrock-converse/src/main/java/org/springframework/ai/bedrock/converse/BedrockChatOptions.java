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

package org.springframework.ai.bedrock.converse;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailStreamProcessingMode;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailTrace;

import org.springframework.ai.bedrock.converse.api.BedrockCacheOptions;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.model.tool.DefaultToolCallingChatOptions;
import org.springframework.ai.model.tool.StructuredOutputChatOptions;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.tool.ToolCallback;

/**
 * The options to be used when sending a chat request to the Bedrock API.
 *
 * @author Sun Yuhan
 * @author Sebastien Deleuze
 */
public class BedrockChatOptions implements ToolCallingChatOptions, StructuredOutputChatOptions {

	private final @Nullable String model;

	private final @Nullable Double frequencyPenalty;

	private final @Nullable Integer maxTokens;

	private final @Nullable Double presencePenalty;

	private final @Nullable Map<String, Object> requestParameters;

	private final @Nullable List<String> stopSequences;

	private final @Nullable Double temperature;

	private final @Nullable Integer topK;

	private final @Nullable Double topP;

	private final @Nullable List<ToolCallback> toolCallbacks;

	private final @Nullable Map<String, Object> toolContext;

	private final @Nullable BedrockCacheOptions cacheOptions;

	private final @Nullable String outputSchema;

	private final @Nullable String guardrailId;

	private final @Nullable String guardrailVersion;

	private final @Nullable GuardrailTrace guardrailTrace;

	private final @Nullable GuardrailStreamProcessingMode guardrailStreamProcessingMode;

	protected BedrockChatOptions(@Nullable String model, @Nullable Double frequencyPenalty, @Nullable Integer maxTokens,
			@Nullable Double presencePenalty, @Nullable Map<String, Object> requestParameters,
			@Nullable List<String> stopSequences, @Nullable Double temperature, @Nullable Integer topK,
			@Nullable Double topP, @Nullable List<ToolCallback> toolCallbacks,
			@Nullable Map<String, Object> toolContext, @Nullable BedrockCacheOptions cacheOptions,
			@Nullable String outputSchema, @Nullable String guardrailId, @Nullable String guardrailVersion,
			@Nullable GuardrailTrace guardrailTrace,
			@Nullable GuardrailStreamProcessingMode guardrailStreamProcessingMode) {
		this.model = model;
		this.frequencyPenalty = frequencyPenalty;
		this.maxTokens = maxTokens;
		this.presencePenalty = presencePenalty;
		this.requestParameters = requestParameters != null ? Map.copyOf(requestParameters) : null;
		this.stopSequences = stopSequences != null ? List.copyOf(stopSequences) : null;
		this.temperature = temperature;
		this.topK = topK;
		this.topP = topP;
		this.toolCallbacks = toolCallbacks != null ? List.copyOf(toolCallbacks) : null;
		this.toolContext = toolContext != null ? Map.copyOf(toolContext) : null;
		this.cacheOptions = cacheOptions;
		this.outputSchema = outputSchema;
		this.guardrailId = guardrailId;
		this.guardrailVersion = guardrailVersion;
		this.guardrailTrace = guardrailTrace;
		this.guardrailStreamProcessingMode = guardrailStreamProcessingMode;
	}

	public static Builder builder() {
		return new Builder();
	}

	@Override
	public @Nullable String getModel() {
		return this.model;
	}

	@Override
	public @Nullable Double getFrequencyPenalty() {
		return this.frequencyPenalty;
	}

	@Override
	public @Nullable Integer getMaxTokens() {
		return this.maxTokens;
	}

	/**
	 * Additional Bedrock Converse {@code additionalModelRequestFields}, passed through
	 * verbatim to the underlying model. Values may be nested {@link Map}s or
	 * {@link List}s (in addition to plain scalars) to express structured fields such as
	 * Anthropic's {@code output_config}, e.g. {@code Map.of("output_config",
	 * Map.of("effort", "low"))}.
	 *
	 * @since 2.1.0
	 */
	public @Nullable Map<String, Object> getRequestParameters() {
		return this.requestParameters;
	}

	@Override
	public @Nullable Double getPresencePenalty() {
		return this.presencePenalty;
	}

	@Override
	public @Nullable List<String> getStopSequences() {
		return this.stopSequences;
	}

	@Override
	public @Nullable Double getTemperature() {
		return this.temperature;
	}

	@Override
	public @Nullable Integer getTopK() {
		return this.topK;
	}

	@Override
	public @Nullable Double getTopP() {
		return this.topP;
	}

	@Override
	public @Nullable List<ToolCallback> getToolCallbacks() {
		return this.toolCallbacks;
	}

	@Override
	public @Nullable Map<String, Object> getToolContext() {
		return this.toolContext;
	}

	public @Nullable BedrockCacheOptions getCacheOptions() {
		return this.cacheOptions;
	}

	@Override
	public @Nullable String getOutputSchema() {
		return this.outputSchema;
	}

	/**
	 * The ID or the ARN of the Amazon Bedrock guardrail to apply. It must be set together
	 * with the {@linkplain #getGuardrailVersion() version}: a request with only one of
	 * them fails.
	 * @since 2.1.1
	 */
	public @Nullable String getGuardrailId() {
		return this.guardrailId;
	}

	/**
	 * The version of the guardrail, such as {@code 1} or {@code DRAFT}.
	 * @since 2.1.1
	 * @see #getGuardrailId()
	 */
	public @Nullable String getGuardrailVersion() {
		return this.guardrailVersion;
	}

	/**
	 * Whether Bedrock returns the trace of the guardrail; {@code disabled} when not set.
	 * The trace is added to the response metadata under
	 * {@link org.springframework.ai.bedrock.converse.api.ConverseApiUtils#GUARDRAIL_TRACE_METADATA_KEY}.
	 * @since 2.1.1
	 */
	public @Nullable GuardrailTrace getGuardrailTrace() {
		return this.guardrailTrace;
	}

	/**
	 * Whether the guardrail checks a streamed response synchronously, before each chunk
	 * is sent, or asynchronously, while the chunks are sent. Used only for streaming;
	 * {@code sync} when not set.
	 * @since 2.1.1
	 */
	public @Nullable GuardrailStreamProcessingMode getGuardrailStreamProcessingMode() {
		return this.guardrailStreamProcessingMode;
	}

	@Override
	public Builder mutate() {
		return BedrockChatOptions.builder()
			// ChatOptions
			.model(this.model)
			.frequencyPenalty(this.frequencyPenalty)
			.maxTokens(this.maxTokens)
			.presencePenalty(this.presencePenalty)
			.stopSequences(this.stopSequences)
			.temperature(this.temperature)
			.topK(this.topK)
			.topP(this.topP)
			// ToolCallingChatOptions
			.toolCallbacks(this.getToolCallbacks())
			.toolContext(this.getToolContext())
			// Bedrock Specific
			.requestParameters(this.requestParameters)
			.cacheOptions(this.cacheOptions)
			.outputSchema(this.outputSchema)
			.guardrailId(this.guardrailId)
			.guardrailVersion(this.guardrailVersion)
			.guardrailTrace(this.guardrailTrace)
			.guardrailStreamProcessingMode(this.guardrailStreamProcessingMode);
	}

	@Override
	public boolean equals(@Nullable Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof BedrockChatOptions that)) {
			return false;
		}
		return Objects.equals(this.model, that.model) && Objects.equals(this.frequencyPenalty, that.frequencyPenalty)
				&& Objects.equals(this.maxTokens, that.maxTokens)
				&& Objects.equals(this.presencePenalty, that.presencePenalty)
				&& Objects.equals(this.requestParameters, that.requestParameters)
				&& Objects.equals(this.stopSequences, that.stopSequences)
				&& Objects.equals(this.temperature, that.temperature) && Objects.equals(this.topK, that.topK)
				&& Objects.equals(this.topP, that.topP) && Objects.equals(this.toolCallbacks, that.toolCallbacks)
				&& Objects.equals(this.toolContext, that.toolContext)
				&& Objects.equals(this.cacheOptions, that.cacheOptions)
				&& Objects.equals(this.outputSchema, that.outputSchema)
				&& Objects.equals(this.guardrailId, that.guardrailId)
				&& Objects.equals(this.guardrailVersion, that.guardrailVersion)
				&& Objects.equals(this.guardrailTrace, that.guardrailTrace)
				&& Objects.equals(this.guardrailStreamProcessingMode, that.guardrailStreamProcessingMode);
	}

	@Override
	public int hashCode() {
		return Objects.hash(this.model, this.frequencyPenalty, this.maxTokens, this.presencePenalty,
				this.requestParameters, this.stopSequences, this.temperature, this.topK, this.topP, this.toolCallbacks,
				this.toolContext, this.cacheOptions, this.outputSchema, this.guardrailId, this.guardrailVersion,
				this.guardrailTrace, this.guardrailStreamProcessingMode);
	}

	// public Builder class exposed to users. Avoids having to deal with noisy generic
	// parameters.
	public static class Builder extends AbstractBuilder<Builder> {

	}

	protected abstract static class AbstractBuilder<B extends AbstractBuilder<B>>
			extends DefaultToolCallingChatOptions.Builder<B> implements StructuredOutputChatOptions.Builder<B> {

		@Override
		public B clone() {
			B copy = super.clone();
			copy.requestParameters = this.requestParameters == null ? null : new HashMap<>(this.requestParameters);
			return copy;
		}

		protected @Nullable Map<String, Object> requestParameters;

		protected @Nullable BedrockCacheOptions cacheOptions;

		private @Nullable String outputSchema;

		private @Nullable String guardrailId;

		private @Nullable String guardrailVersion;

		private @Nullable GuardrailTrace guardrailTrace;

		private @Nullable GuardrailStreamProcessingMode guardrailStreamProcessingMode;

		/**
		 * @see BedrockChatOptions#getRequestParameters()
		 * @since 2.1.0
		 */
		public B requestParameters(@Nullable Map<String, Object> requestParameters) {
			this.requestParameters = requestParameters;
			return self();
		}

		public B cacheOptions(@Nullable BedrockCacheOptions cacheOptions) {
			this.cacheOptions = cacheOptions;
			return self();
		}

		/**
		 * @see BedrockChatOptions#getGuardrailId()
		 * @since 2.1.1
		 */
		public B guardrailId(@Nullable String guardrailId) {
			this.guardrailId = guardrailId;
			return self();
		}

		/**
		 * @see BedrockChatOptions#getGuardrailVersion()
		 * @since 2.1.1
		 */
		public B guardrailVersion(@Nullable String guardrailVersion) {
			this.guardrailVersion = guardrailVersion;
			return self();
		}

		/**
		 * @see BedrockChatOptions#getGuardrailTrace()
		 * @since 2.1.1
		 */
		public B guardrailTrace(@Nullable GuardrailTrace guardrailTrace) {
			this.guardrailTrace = guardrailTrace;
			return self();
		}

		/**
		 * @see BedrockChatOptions#getGuardrailStreamProcessingMode()
		 * @since 2.1.1
		 */
		public B guardrailStreamProcessingMode(@Nullable GuardrailStreamProcessingMode guardrailStreamProcessingMode) {
			this.guardrailStreamProcessingMode = guardrailStreamProcessingMode;
			return self();
		}

		public B combineWith(ChatOptions.Builder<?> other) {
			super.combineWith(other);
			if (other instanceof AbstractBuilder<?> that) {
				if (that.requestParameters != null) {
					if (this.requestParameters == null) {
						this.requestParameters = new HashMap<>(that.requestParameters);
					}
					else {
						Map<String, Object> merged = new HashMap<>(this.requestParameters);
						merged.putAll(that.requestParameters);
						this.requestParameters = merged;
					}
				}
				if (that.cacheOptions != null) {
					this.cacheOptions = that.cacheOptions;
				}
				if (that.outputSchema != null) {
					this.outputSchema = that.outputSchema;
				}
				if (that.guardrailId != null) {
					this.guardrailId = that.guardrailId;
				}
				if (that.guardrailVersion != null) {
					this.guardrailVersion = that.guardrailVersion;
				}
				if (that.guardrailTrace != null) {
					this.guardrailTrace = that.guardrailTrace;
				}
				if (that.guardrailStreamProcessingMode != null) {
					this.guardrailStreamProcessingMode = that.guardrailStreamProcessingMode;
				}
			}
			return self();
		}

		@Override
		public B outputSchema(@Nullable String outputSchema) {
			this.outputSchema = outputSchema;
			return self();
		}

		@Override
		public BedrockChatOptions build() {
			return new BedrockChatOptions(this.model, this.frequencyPenalty, this.maxTokens, this.presencePenalty,
					this.requestParameters, this.stopSequences, this.temperature, this.topK, this.topP,
					this.toolCallbacks, this.toolContext, this.cacheOptions, this.outputSchema, this.guardrailId,
					this.guardrailVersion, this.guardrailTrace, this.guardrailStreamProcessingMode);
		}

	}

}
