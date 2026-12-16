/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.tool;

import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.DefaultChatOptions;
import org.springframework.ai.chat.prompt.DefaultChatOptionsBuilder;

/**
 * Default implementation of {@link StructuredOutputChatOptions}.
 *
 * Mainly to be used in model generic tests, as concrete chat implementations typically
 * use dedicated sub implementations specific to the model.
 *
 * @author Eric Bottard
 * @author Sebastien Deleuze
 */
public class DefaultStructuredOutputChatOptions extends DefaultChatOptions implements StructuredOutputChatOptions {

	private final @Nullable String outputSchema;

	protected DefaultStructuredOutputChatOptions(@Nullable String model, @Nullable Double frequencyPenalty,
			@Nullable Integer maxTokens, @Nullable Double presencePenalty, @Nullable List<String> stopSequences,
			@Nullable Double temperature, @Nullable Integer topK, @Nullable Double topP,
			@Nullable String outputSchema) {
		super(model, frequencyPenalty, maxTokens, presencePenalty, stopSequences, temperature, topK, topP);
		this.outputSchema = outputSchema;
	}

	@Override
	public @Nullable String getOutputSchema() {
		return this.outputSchema;
	}

	@Override
	public StructuredOutputChatOptions.Builder<?> mutate() {
		return StructuredOutputChatOptions.builder()
			.model(this.getModel())
			.frequencyPenalty(this.getFrequencyPenalty())
			.maxTokens(this.getMaxTokens())
			.presencePenalty(this.getPresencePenalty())
			.stopSequences(this.getStopSequences())
			.temperature(this.getTemperature())
			.topK(this.getTopK())
			.topP(this.getTopP())
			.outputSchema(this.getOutputSchema());
	}

	@Override
	public boolean equals(@Nullable Object o) {
		if (this == o) {
			return true;
		}
		if (o == null || getClass() != o.getClass()) {
			return false;
		}
		if (!super.equals(o)) {
			return false;
		}
		DefaultStructuredOutputChatOptions that = (DefaultStructuredOutputChatOptions) o;
		return Objects.equals(this.outputSchema, that.outputSchema);
	}

	@Override
	public int hashCode() {
		return Objects.hash(super.hashCode(), this.outputSchema);
	}

	public static class Builder<B extends DefaultStructuredOutputChatOptions.Builder<B>>
			extends DefaultChatOptionsBuilder<B> implements StructuredOutputChatOptions.Builder<B> {

		protected @Nullable String outputSchema;

		@Override
		public B outputSchema(@Nullable String outputSchema) {
			this.outputSchema = outputSchema;
			return self();
		}

		@Override
		public B clone() {
			B copy = super.clone();
			copy.outputSchema = this.outputSchema;
			return copy;
		}

		@Override
		public StructuredOutputChatOptions build() {
			return new DefaultStructuredOutputChatOptions(this.model, this.frequencyPenalty, this.maxTokens,
					this.presencePenalty, this.stopSequences, this.temperature, this.topK, this.topP,
					this.outputSchema);
		}

		@Override
		public B combineWith(ChatOptions.Builder<?> other) {
			super.combineWith(other);
			if (other instanceof DefaultStructuredOutputChatOptions.Builder<?> that) {
				if (that.outputSchema != null) {
					this.outputSchema = that.outputSchema;
				}
			}
			return self();
		}

	}

}
