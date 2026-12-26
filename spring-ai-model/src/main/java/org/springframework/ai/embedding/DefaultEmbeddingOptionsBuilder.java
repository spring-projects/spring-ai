/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.embedding;

/**
 * Default implementation of {@link EmbeddingOptions.Builder}.
 *
 * @author Thomas Vitale
 * @author Sebastien Deleuze
 */
public class DefaultEmbeddingOptionsBuilder implements EmbeddingOptions.Builder {

	private final DefaultEmbeddingOptions.Builder builder = DefaultEmbeddingOptions.builder();

	@Override
	public EmbeddingOptions.Builder model(String model) {
		this.builder.model(model);
		return this;
	}

	@Override
	public EmbeddingOptions.Builder dimensions(Integer dimensions) {
		this.builder.dimensions(dimensions);
		return this;
	}

	@Override
	public EmbeddingOptions build() {
		return this.builder.build();
	}

}
