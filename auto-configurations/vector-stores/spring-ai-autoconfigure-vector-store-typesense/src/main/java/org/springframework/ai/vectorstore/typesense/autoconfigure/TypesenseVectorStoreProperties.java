/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.typesense.autoconfigure;

import org.springframework.ai.vectorstore.properties.CommonVectorStoreProperties;
import org.springframework.ai.vectorstore.typesense.TypesenseVectorStore;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for Typesense Vector Store.
 *
 * @author Pablo Sanchidrian Herrera
 * @author Soby Chacko
 */
@ConfigurationProperties(TypesenseVectorStoreProperties.CONFIG_PREFIX)
public class TypesenseVectorStoreProperties extends CommonVectorStoreProperties {

	public static final String CONFIG_PREFIX = "spring.ai.vectorstore.typesense";

	/**
	 * Typesense collection name to store the vectors.
	 */
	private String collectionName = TypesenseVectorStore.DEFAULT_COLLECTION_NAME;

	/**
	 * The dimension of the vectors to be stored in the Typesense collection. When not
	 * set, it is read from the collection schema or, for a new collection, from the
	 * embedding model, falling back to 1536 if the model cannot report it.
	 */
	private int embeddingDimension = TypesenseVectorStore.INVALID_EMBEDDING_DIMENSION;

	public String getCollectionName() {
		return this.collectionName;
	}

	public void setCollectionName(String collectionName) {
		this.collectionName = collectionName;
	}

	public int getEmbeddingDimension() {
		return this.embeddingDimension;
	}

	public void setEmbeddingDimension(int embeddingDimension) {
		this.embeddingDimension = embeddingDimension;
	}

}
