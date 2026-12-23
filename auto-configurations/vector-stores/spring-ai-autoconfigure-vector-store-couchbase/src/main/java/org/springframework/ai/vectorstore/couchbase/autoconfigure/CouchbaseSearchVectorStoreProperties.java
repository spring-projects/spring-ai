/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.couchbase.autoconfigure;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.vectorstore.couchbase.CouchbaseIndexOptimization;
import org.springframework.ai.vectorstore.couchbase.CouchbaseSimilarityFunction;
import org.springframework.ai.vectorstore.properties.CommonVectorStoreProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @author Laurent Doguin
 * @since 1.0.0
 */
@ConfigurationProperties(prefix = CouchbaseSearchVectorStoreProperties.CONFIG_PREFIX)
public class CouchbaseSearchVectorStoreProperties extends CommonVectorStoreProperties {

	public static final String CONFIG_PREFIX = "spring.ai.vectorstore.couchbase";

	/**
	 * The name of the index to store the vectors.
	 */
	private @Nullable String indexName;

	/**
	 * The name of the Couchbase collection to store the Documents.
	 */
	private @Nullable String collectionName;

	/**
	 * The name of the Couchbase scope, parent of the collection. Search queries will be
	 * executed in the scope context.
	 */
	private @Nullable String scopeName;

	/**
	 * The name of the Couchbase Bucket, parent of the scope.
	 */
	private @Nullable String bucketName;

	/**
	 * The total number of elements in the vector embedding array, up to 2048 elements.
	 * Arrays can be an array of arrays.
	 */
	private @Nullable Integer dimensions;

	/**
	 * The method to calculate the similarity between the vector embedding in a Vector
	 * Search index and the vector embedding in a Vector Search query.
	 */
	private @Nullable CouchbaseSimilarityFunction similarity;

	/**
	 * Choose whether the Search Service should prioritize recall or latency when
	 * returning similar vectors in search results.
	 */
	private @Nullable CouchbaseIndexOptimization optimization;

	public @Nullable String getIndexName() {
		return this.indexName;
	}

	public void setIndexName(@Nullable String indexName) {
		this.indexName = indexName;
	}

	public @Nullable String getCollectionName() {
		return this.collectionName;
	}

	public void setCollectionName(@Nullable String collectionName) {
		this.collectionName = collectionName;
	}

	public @Nullable String getScopeName() {
		return this.scopeName;
	}

	public void setScopeName(@Nullable String scopeName) {
		this.scopeName = scopeName;
	}

	public @Nullable String getBucketName() {
		return this.bucketName;
	}

	public void setBucketName(@Nullable String bucketName) {
		this.bucketName = bucketName;
	}

	public @Nullable Integer getDimensions() {
		return this.dimensions;
	}

	public void setDimensions(@Nullable Integer dimensions) {
		this.dimensions = dimensions;
	}

	public @Nullable CouchbaseSimilarityFunction getSimilarity() {
		return this.similarity;
	}

	public void setSimilarity(@Nullable CouchbaseSimilarityFunction similarity) {
		this.similarity = similarity;
	}

	public @Nullable CouchbaseIndexOptimization getOptimization() {
		return this.optimization;
	}

	public void setOptimization(@Nullable CouchbaseIndexOptimization optimization) {
		this.optimization = optimization;
	}

}
