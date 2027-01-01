/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.weaviate.autoconfigure;

import java.util.Map;

import org.springframework.ai.vectorstore.weaviate.WeaviateVectorStore;
import org.springframework.ai.vectorstore.weaviate.WeaviateVectorStore.ConsistentLevel;
import org.springframework.ai.vectorstore.weaviate.WeaviateVectorStore.MetadataField;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for Weaviate Vector Store.
 *
 * @author Christian Tzolov
 * @author Jonghoon Park
 */
@ConfigurationProperties(WeaviateVectorStoreProperties.CONFIG_PREFIX)
public class WeaviateVectorStoreProperties {

	public static final String CONFIG_PREFIX = "spring.ai.vectorstore.weaviate";

	private String scheme = "http";

	private String host = "localhost:8080";

	/**
	 * gRPC host. When left empty it defaults to the host part of the HTTP host.
	 */
	private String grpcHost = "";

	/**
	 * gRPC port. Defaults to the standard Weaviate gRPC port 50051.
	 */
	private int grpcPort = WeaviateConnectionDetails.DEFAULT_GRPC_PORT;

	private String apiKey = "";

	private String objectClass = "SpringAiWeaviate";

	private String contentFieldName = "content";

	private String metaFieldPrefix = "meta_";

	private ConsistentLevel consistencyLevel = WeaviateVectorStore.ConsistentLevel.ONE;

	/**
	 * spring.ai.vectorstore.weaviate.filter-field.<field-name>=<field-type>
	 */
	private Map<String, MetadataField.Type> filterField = Map.of();

	private Map<String, String> headers = Map.of();

	public String getScheme() {
		return this.scheme;
	}

	public void setScheme(String scheme) {
		this.scheme = scheme;
	}

	public String getHost() {
		return this.host;
	}

	public void setHost(String host) {
		this.host = host;
	}

	/**
	 * @since 2.1.0
	 */
	public String getGrpcHost() {
		return this.grpcHost;
	}

	/**
	 * @since 2.1.0
	 */
	public void setGrpcHost(String grpcHost) {
		this.grpcHost = grpcHost;
	}

	/**
	 * @since 2.1.0
	 */
	public int getGrpcPort() {
		return this.grpcPort;
	}

	/**
	 * @since 2.1.0
	 */
	public void setGrpcPort(int grpcPort) {
		this.grpcPort = grpcPort;
	}

	public String getApiKey() {
		return this.apiKey;
	}

	public void setApiKey(String apiKey) {
		this.apiKey = apiKey;
	}

	public String getObjectClass() {
		return this.objectClass;
	}

	public void setObjectClass(String indexName) {
		this.objectClass = indexName;
	}

	/**
	 * @since 1.1.0
	 */
	public String getContentFieldName() {
		return this.contentFieldName;
	}

	/**
	 * @since 1.1.0
	 */
	public void setContentFieldName(String contentFieldName) {
		this.contentFieldName = contentFieldName;
	}

	/**
	 * @since 1.1.0
	 */
	public String getMetaFieldPrefix() {
		return this.metaFieldPrefix;
	}

	/**
	 * @since 1.1.0
	 */
	public void setMetaFieldPrefix(String metaFieldPrefix) {
		this.metaFieldPrefix = metaFieldPrefix;
	}

	public ConsistentLevel getConsistencyLevel() {
		return this.consistencyLevel;
	}

	public void setConsistencyLevel(ConsistentLevel consistencyLevel) {
		this.consistencyLevel = consistencyLevel;
	}

	public Map<String, String> getHeaders() {
		return this.headers;
	}

	public void setHeaders(Map<String, String> headers) {
		this.headers = headers;
	}

	public Map<String, MetadataField.Type> getFilterField() {
		return this.filterField;
	}

	public void setFilterField(Map<String, MetadataField.Type> filterMetadataFields) {
		this.filterField = filterMetadataFields;
	}

}
