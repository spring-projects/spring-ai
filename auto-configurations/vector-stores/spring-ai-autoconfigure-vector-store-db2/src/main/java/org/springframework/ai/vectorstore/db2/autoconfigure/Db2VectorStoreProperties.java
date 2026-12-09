/*
 * Copyright 2023-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.springframework.ai.vectorstore.db2.autoconfigure;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.vectorstore.db2.Db2VectorStore;
import org.springframework.ai.vectorstore.properties.CommonVectorStoreProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for the IBM Db2 Vector Store.
 *
 * @author Spring AI contributors
 * @since 2.1.1
 */
@ConfigurationProperties(Db2VectorStoreProperties.CONFIG_PREFIX)
public class Db2VectorStoreProperties extends CommonVectorStoreProperties {

	/**
	 * Configuration prefix.
	 */
	public static final String CONFIG_PREFIX = "spring.ai.vectorstore.db2";

	private String tableName = Db2VectorStore.DEFAULT_TABLE_NAME;

	private @Nullable String schemaName;

	/**
	 * Embedding dimensions; when unset (-1) the embedding model's dimension is used.
	 */
	private int dimensions = -1;

	private Db2VectorStore.Db2DistanceType distanceType = Db2VectorStore.Db2DistanceType.COSINE;

	private boolean removeExistingVectorStoreTable;

	private boolean createVectorIndex;

	private int maxDocumentBatchSize = Db2VectorStore.DEFAULT_MAX_DOCUMENT_BATCH_SIZE;

	public String getTableName() {
		return this.tableName;
	}

	public void setTableName(String tableName) {
		this.tableName = tableName;
	}

	public @Nullable String getSchemaName() {
		return this.schemaName;
	}

	public void setSchemaName(@Nullable String schemaName) {
		this.schemaName = schemaName;
	}

	public int getDimensions() {
		return this.dimensions;
	}

	public void setDimensions(int dimensions) {
		this.dimensions = dimensions;
	}

	public Db2VectorStore.Db2DistanceType getDistanceType() {
		return this.distanceType;
	}

	public void setDistanceType(Db2VectorStore.Db2DistanceType distanceType) {
		this.distanceType = distanceType;
	}

	public boolean isRemoveExistingVectorStoreTable() {
		return this.removeExistingVectorStoreTable;
	}

	public void setRemoveExistingVectorStoreTable(boolean removeExistingVectorStoreTable) {
		this.removeExistingVectorStoreTable = removeExistingVectorStoreTable;
	}

	public boolean isCreateVectorIndex() {
		return this.createVectorIndex;
	}

	public void setCreateVectorIndex(boolean createVectorIndex) {
		this.createVectorIndex = createVectorIndex;
	}

	public int getMaxDocumentBatchSize() {
		return this.maxDocumentBatchSize;
	}

	public void setMaxDocumentBatchSize(int maxDocumentBatchSize) {
		this.maxDocumentBatchSize = maxDocumentBatchSize;
	}

}
