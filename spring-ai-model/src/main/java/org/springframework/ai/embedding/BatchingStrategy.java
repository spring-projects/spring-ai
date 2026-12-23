/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.embedding;

import java.util.List;

import org.springframework.ai.document.Document;

/**
 * Contract for batching {@link Document} objects so that the call to embed them could be
 * optimized.
 *
 * @author Soby Chacko
 * @since 1.0.0
 */
public interface BatchingStrategy {

	/**
	 * EmbeddingModel implementations can call this method to optimize embedding tokens.
	 * The incoming collection of {@link Document}s are split into sub-batches. It is
	 * important to preserve the order of the list of {@link Document}s when batching as
	 * they are mapped to their corresponding embeddings by their order.
	 * @param documents to batch
	 * @return a list of sub-batches that contain {@link Document}s.
	 */
	List<List<Document>> batch(List<Document> documents);

}
