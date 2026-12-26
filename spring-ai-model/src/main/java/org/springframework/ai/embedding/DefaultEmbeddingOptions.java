/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.embedding;

import org.jspecify.annotations.Nullable;

/**
 * Default implementation of {@link EmbeddingOptions}.
 *
 * @author Thomas Vitale
 * @author Sebastien Deleuze
 */
public class DefaultEmbeddingOptions implements EmbeddingOptions {

	private final @Nullable String model;

	private final @Nullable Integer dimensions;

	protected DefaultEmbeddingOptions(@Nullable String model, @Nullable Integer dimensions) {
		this.model = model;
		this.dimensions = dimensions;
	}

	public static Builder builder() {
		return new Builder();
	}

	@Override
	public @Nullable String getModel() {
		return this.model;
	}

	@Override
	public @Nullable Integer getDimensions() {
		return this.dimensions;
	}

	public static final class Builder implements EmbeddingOptions.Builder {

		private @Nullable String model;

		private @Nullable Integer dimensions;

		private Builder() {
		}

		public Builder model(@Nullable String model) {
			this.model = model;
			return this;
		}

		public Builder dimensions(@Nullable Integer dimensions) {
			this.dimensions = dimensions;
			return this;
		}

		public DefaultEmbeddingOptions build() {
			return new DefaultEmbeddingOptions(this.model, this.dimensions);
		}

	}

}
