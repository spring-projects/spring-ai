/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.embedding;

import java.util.List;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.model.ModelRequest;

/**
 * Request to embed a list of input instructions.
 *
 * @author Christian Tzolov
 */
public class EmbeddingRequest implements ModelRequest<List<String>> {

	private final List<String> inputs;

	private final @Nullable EmbeddingOptions options;

	public EmbeddingRequest(List<String> inputs, @Nullable EmbeddingOptions options) {
		this.inputs = inputs;
		this.options = options;
	}

	@Override
	public List<String> getInstructions() {
		return this.inputs;
	}

	@Override
	public @Nullable EmbeddingOptions getOptions() {
		return this.options;
	}

}
