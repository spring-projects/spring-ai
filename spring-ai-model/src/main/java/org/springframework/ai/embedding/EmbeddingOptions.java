/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.embedding;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.model.ModelOptions;

/**
 * Options for embedding models.
 *
 * @author Christian Tzolov
 * @author Thomas Vitale
 */
public interface EmbeddingOptions extends ModelOptions {

	@Nullable String getModel();

	@Nullable Integer getDimensions();

	static Builder builder() {
		return new DefaultEmbeddingOptionsBuilder();
	}

	interface Builder {

		Builder model(String model);

		Builder dimensions(Integer dimensions);

		EmbeddingOptions build();

	}

}
