/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.pinecone.autoconfigure;

import java.time.Duration;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.document.DocumentMetadata;
import org.springframework.ai.vectorstore.pinecone.PineconeVectorStore;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.DeprecatedConfigurationProperty;

/**
 * Configuration properties for Pinecone Vector Store.
 *
 * @author Christian Tzolov
 * @author Thomas Vitale
 */
@ConfigurationProperties(PineconeVectorStoreProperties.CONFIG_PREFIX)
public class PineconeVectorStoreProperties {

	public static final String CONFIG_PREFIX = "spring.ai.vectorstore.pinecone";

	private @Nullable String apiKey;

	private String environment = "gcp-starter";

	private @Nullable String projectId;

	private @Nullable String indexName;

	private String namespace = "";

	private String contentFieldName = PineconeVectorStore.CONTENT_FIELD_NAME;

	private String distanceMetadataFieldName = DocumentMetadata.DISTANCE.value();

	private Duration serverSideTimeout = Duration.ofSeconds(20);

	public @Nullable String getApiKey() {
		return this.apiKey;
	}

	public void setApiKey(@Nullable String apiKey) {
		this.apiKey = apiKey;
	}

	/**
	 * @deprecated this property has no effect, as the Pinecone client is not configured
	 * with an environment
	 */
	@DeprecatedConfigurationProperty(since = "2.1.2",
			reason = "The Pinecone client is not configured with an environment.")
	@Deprecated(since = "2.1.2", forRemoval = true)
	public String getEnvironment() {
		return this.environment;
	}

	/**
	 * @deprecated this property has no effect, as the Pinecone client is not configured
	 * with an environment
	 */
	@Deprecated(since = "2.1.2", forRemoval = true)
	public void setEnvironment(String environment) {
		this.environment = environment;
	}

	/**
	 * @deprecated this property has no effect, as the Pinecone client is not configured
	 * with a project id
	 */
	@DeprecatedConfigurationProperty(since = "2.1.2",
			reason = "The Pinecone client is not configured with a project id.")
	@Deprecated(since = "2.1.2", forRemoval = true)
	public @Nullable String getProjectId() {
		return this.projectId;
	}

	/**
	 * @deprecated this property has no effect, as the Pinecone client is not configured
	 * with a project id
	 */
	@Deprecated(since = "2.1.2", forRemoval = true)
	public void setProjectId(@Nullable String projectId) {
		this.projectId = projectId;
	}

	public String getNamespace() {
		return this.namespace;
	}

	public void setNamespace(String namespace) {
		this.namespace = namespace;
	}

	public @Nullable String getIndexName() {
		return this.indexName;
	}

	public void setIndexName(@Nullable String indexName) {
		this.indexName = indexName;
	}

	/**
	 * @deprecated this property has no effect, as the Pinecone client is not configured
	 * with a server-side timeout
	 */
	@DeprecatedConfigurationProperty(since = "2.1.2",
			reason = "The Pinecone client is not configured with a server-side timeout.")
	@Deprecated(since = "2.1.2", forRemoval = true)
	public Duration getServerSideTimeout() {
		return this.serverSideTimeout;
	}

	/**
	 * @deprecated this property has no effect, as the Pinecone client is not configured
	 * with a server-side timeout
	 */
	@Deprecated(since = "2.1.2", forRemoval = true)
	public void setServerSideTimeout(Duration serverSideTimeout) {
		this.serverSideTimeout = serverSideTimeout;
	}

	public String getContentFieldName() {
		return this.contentFieldName;
	}

	public void setContentFieldName(String contentFieldName) {
		this.contentFieldName = contentFieldName;
	}

	public String getDistanceMetadataFieldName() {
		return this.distanceMetadataFieldName;
	}

	public void setDistanceMetadataFieldName(String distanceMetadataFieldName) {
		this.distanceMetadataFieldName = distanceMetadataFieldName;
	}

}
