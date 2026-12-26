/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.elasticsearch;

/**
 * Provided Elasticsearch vector option configuration.
 * https://www.elastic.co/guide/en/elasticsearch/reference/current/dense-vector.html
 *
 * @author Wei Jiang
 * @author Jonghoon Park
 * @since 1.0.0
 */
public class ElasticsearchVectorStoreOptions {

	/**
	 * The name of the index to store the vectors.
	 */
	private String indexName = "spring-ai-document-index";

	/**
	 * The number of dimensions in the vector.
	 */
	private int dimensions = 1536;

	// Whether dimensions was set, as opposed to being the default of 1536.
	private boolean dimensionsConfigured;

	/**
	 * The similarity function to use.
	 */
	private SimilarityFunction similarity = SimilarityFunction.cosine;

	/**
	 * The name of the vector field to search against
	 */
	private String embeddingFieldName = "embedding";

	public String getIndexName() {
		return this.indexName;
	}

	public void setIndexName(String indexName) {
		this.indexName = indexName;
	}

	public int getDimensions() {
		return this.dimensions;
	}

	public void setDimensions(int dims) {
		this.dimensions = dims;
		this.dimensionsConfigured = true;
	}

	/**
	 * Whether {@link #setDimensions(int) dimensions} was set, as opposed to being the
	 * default. Only a set value says anything about the size of an existing index.
	 */
	boolean isDimensionsConfigured() {
		return this.dimensionsConfigured;
	}

	public SimilarityFunction getSimilarity() {
		return this.similarity;
	}

	public void setSimilarity(SimilarityFunction similarity) {
		this.similarity = similarity;
	}

	public String getEmbeddingFieldName() {
		return this.embeddingFieldName;
	}

	public void setEmbeddingFieldName(String embeddingFieldName) {
		this.embeddingFieldName = embeddingFieldName;
	}

}
