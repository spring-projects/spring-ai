/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.chroma.autoconfigure;

import org.springframework.ai.chroma.vectorstore.common.ChromaApiConstants;
import org.springframework.ai.vectorstore.properties.CommonVectorStoreProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for Chroma Vector Store.
 *
 * @author Christian Tzolov
 * @author Soby Chacko
 * @author Jonghoon Park
 */
@ConfigurationProperties(ChromaVectorStoreProperties.CONFIG_PREFIX)
public class ChromaVectorStoreProperties extends CommonVectorStoreProperties {

	public static final String CONFIG_PREFIX = "spring.ai.vectorstore.chroma";

	private String tenantName = ChromaApiConstants.DEFAULT_TENANT_NAME;

	private String databaseName = ChromaApiConstants.DEFAULT_DATABASE_NAME;

	private String collectionName = ChromaApiConstants.DEFAULT_COLLECTION_NAME;

	public String getTenantName() {
		return this.tenantName;
	}

	public void setTenantName(String tenantName) {
		this.tenantName = tenantName;
	}

	public String getDatabaseName() {
		return this.databaseName;
	}

	public void setDatabaseName(String databaseName) {
		this.databaseName = databaseName;
	}

	public String getCollectionName() {
		return this.collectionName;
	}

	public void setCollectionName(String collectionName) {
		this.collectionName = collectionName;
	}

}
