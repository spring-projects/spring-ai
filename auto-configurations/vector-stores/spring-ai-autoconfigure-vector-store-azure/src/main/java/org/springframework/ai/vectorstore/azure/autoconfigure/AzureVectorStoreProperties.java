/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.azure.autoconfigure;

import java.util.List;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.vectorstore.azure.AzureVectorStore;
import org.springframework.ai.vectorstore.properties.CommonVectorStoreProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for Azure Vector Store.
 *
 * @author Christian Tzolov
 * @author Alexandros Pappas
 */
@ConfigurationProperties(AzureVectorStoreProperties.CONFIG_PREFIX)
public class AzureVectorStoreProperties extends CommonVectorStoreProperties {

	public static final String CONFIG_PREFIX = "spring.ai.vectorstore.azure";

	private @Nullable String url;

	private @Nullable String apiKey;

	private String indexName = AzureVectorStore.DEFAULT_INDEX_NAME;

	private int defaultTopK = -1;

	private double defaultSimilarityThreshold = -1;

	private boolean useKeylessAuth;

	private @Nullable String contentFieldName;

	private @Nullable String embeddingFieldName;

	private @Nullable String metadataFieldName;

	private List<AzureVectorStore.MetadataField> metadataFields = List.of();

	public @Nullable String getUrl() {
		return this.url;
	}

	public void setUrl(@Nullable String endpointUrl) {
		this.url = endpointUrl;
	}

	public @Nullable String getApiKey() {
		return this.apiKey;
	}

	public void setApiKey(@Nullable String apiKey) {
		this.apiKey = apiKey;
	}

	public String getIndexName() {
		return this.indexName;
	}

	public void setIndexName(String indexName) {
		this.indexName = indexName;
	}

	public int getDefaultTopK() {
		return this.defaultTopK;
	}

	public void setDefaultTopK(int defaultTopK) {
		this.defaultTopK = defaultTopK;
	}

	public double getDefaultSimilarityThreshold() {
		return this.defaultSimilarityThreshold;
	}

	public void setDefaultSimilarityThreshold(double defaultSimilarityThreshold) {
		this.defaultSimilarityThreshold = defaultSimilarityThreshold;
	}

	public boolean isUseKeylessAuth() {
		return this.useKeylessAuth;
	}

	public void setUseKeylessAuth(boolean useKeylessAuth) {
		this.useKeylessAuth = useKeylessAuth;
	}

	public @Nullable String getContentFieldName() {
		return this.contentFieldName;
	}

	public void setContentFieldName(@Nullable String contentFieldName) {
		this.contentFieldName = contentFieldName;
	}

	public @Nullable String getEmbeddingFieldName() {
		return this.embeddingFieldName;
	}

	public void setEmbeddingFieldName(@Nullable String embeddingFieldName) {
		this.embeddingFieldName = embeddingFieldName;
	}

	public @Nullable String getMetadataFieldName() {
		return this.metadataFieldName;
	}

	public void setMetadataFieldName(@Nullable String metadataFieldName) {
		this.metadataFieldName = metadataFieldName;
	}

	public List<AzureVectorStore.MetadataField> getMetadataFields() {
		return this.metadataFields;
	}

	public void setMetadataFields(List<AzureVectorStore.MetadataField> metadataFields) {
		this.metadataFields = metadataFields != null ? metadataFields : List.of();
	}

}
