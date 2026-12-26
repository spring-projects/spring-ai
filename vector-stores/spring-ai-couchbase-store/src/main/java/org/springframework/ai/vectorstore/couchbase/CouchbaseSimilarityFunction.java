/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.couchbase;

/**
 * Choose the method to calculate the similarity between the vector embedding in a Vector
 * Search index and the vector embedding in a Vector Search query. See
 * https://docs.couchbase.com/server/current/search/child-field-options-reference.html for
 * more details.
 *
 * @author Laurent Doguin
 * @since 1.0.0
 */
public enum CouchbaseSimilarityFunction {

	/**
	 * It’s best to use l2_norm similarity when your embeddings contain information about
	 * the count or measure of specific things, and your embedding model uses the same
	 * similarity metric.
	 */
	l2_norm,
	/**
	 * Dot product similarity is commonly used by Large Language Models (LLMs). Use
	 * dot_product to get the best results with an embedding model that uses dot product
	 * similarity.
	 */
	dot_product

}
