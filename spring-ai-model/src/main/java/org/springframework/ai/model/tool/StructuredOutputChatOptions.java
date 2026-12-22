/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.tool;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.chat.prompt.ChatOptions;

/**
 * Mixin interface for ChatModels that support structured output. Provides a unified way
 * to set and get the output JSON schema.
 *
 * @author Christian Tzolov
 */
public interface StructuredOutputChatOptions extends ChatOptions {

	@Nullable String getOutputSchema();

	@Override
	default @Nullable String getOutputType() {
		return (getOutputSchema() != null) ? "json" : null;
	}

	/**
	 * Returns a new {@link StructuredOutputChatOptions.Builder} initialized with the
	 * values of this {@link StructuredOutputChatOptions}.
	 *
	 * Narrows the return type of {@link ChatOptions#mutate()} so generic structured
	 * output code can chain
	 * {@code structuredOptions.mutate().outputSchema(schema).build()} without casting.
	 */
	@Override
	StructuredOutputChatOptions.Builder<?> mutate();

	/**
	 * A builder to create a new {@link StructuredOutputChatOptions} instance.
	 */
	static StructuredOutputChatOptions.Builder<?> builder() {
		return new DefaultStructuredOutputChatOptions.Builder<>();
	}

	interface Builder<B extends StructuredOutputChatOptions.Builder<B>> extends ChatOptions.Builder<B> {

		B outputSchema(@Nullable String outputSchema);

	}

}
