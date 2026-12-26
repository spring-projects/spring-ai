/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.embedding;

import java.util.Arrays;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.model.ModelResult;

/**
 * Represents a single embedding vector.
 */
public class Embedding implements ModelResult<float[]> {

	private final float[] embedding;

	private final Integer index;

	private final EmbeddingResultMetadata metadata;

	/**
	 * Creates a new {@link Embedding} instance.
	 * @param embedding the embedding vector values.
	 * @param index the embedding index in a list of embeddings.
	 */
	public Embedding(float[] embedding, Integer index) {
		this(embedding, index, EmbeddingResultMetadata.EMPTY);
	}

	/**
	 * Creates a new {@link Embedding} instance.
	 * @param embedding the embedding vector values.
	 * @param index the embedding index in a list of embeddings.
	 * @param metadata the metadata associated with the embedding.
	 */
	public Embedding(float[] embedding, Integer index, EmbeddingResultMetadata metadata) {
		this.embedding = embedding;
		this.index = index;
		this.metadata = metadata;
	}

	/**
	 * @return Get the embedding vector values.
	 */
	@Override
	public float[] getOutput() {
		return this.embedding;
	}

	/**
	 * @return Get the embedding index in a list of embeddings.
	 */
	public Integer getIndex() {
		return this.index;
	}

	/**
	 * @return Get the metadata associated with the embedding.
	 */
	public EmbeddingResultMetadata getMetadata() {
		return this.metadata;
	}

	@Override
	public boolean equals(@Nullable Object o) {
		if (this == o) {
			return true;
		}
		if (o == null || getClass() != o.getClass()) {
			return false;
		}
		Embedding other = (Embedding) o;
		return Arrays.equals(this.embedding, other.embedding) && Objects.equals(this.index, other.index);
	}

	@Override
	public int hashCode() {
		return Objects.hash(Arrays.hashCode(this.embedding), this.index);
	}

	@Override
	public String toString() {
		String message = this.embedding.length == 0 ? "<empty>" : "<has data>";
		return "Embedding{" + "embedding=" + message + ", index=" + this.index + '}';
	}

}
