/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.s3.autoconfigure;

import org.jspecify.annotations.Nullable;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @author Matej Nedic
 */
@ConfigurationProperties(prefix = S3VectorStoreProperties.CONFIG_PREFIX)
public class S3VectorStoreProperties {

	public static final String CONFIG_PREFIX = "spring.ai.vectorstore.s3";

	private @Nullable String indexName;

	private @Nullable String vectorBucketName;

	public @Nullable String getIndexName() {
		return this.indexName;
	}

	public void setIndexName(String indexName) {
		this.indexName = indexName;
	}

	public @Nullable String getVectorBucketName() {
		return this.vectorBucketName;
	}

	public void setVectorBucketName(String vectorBucketName) {
		this.vectorBucketName = vectorBucketName;
	}

}
