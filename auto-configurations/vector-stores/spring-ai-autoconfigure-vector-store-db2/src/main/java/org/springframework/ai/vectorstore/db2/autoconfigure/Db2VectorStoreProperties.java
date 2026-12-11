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

import org.springframework.ai.vectorstore.db2.Db2VectorStore;
import org.springframework.ai.vectorstore.properties.CommonVectorStoreProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for the Db2 vector store.
 *
 * @since 2.1.1
 */
@ConfigurationProperties("spring.ai.vectorstore.db2")
public class Db2VectorStoreProperties extends CommonVectorStoreProperties {

	/**
	 * Unquoted table name, optionally qualified by a schema.
	 */
	private String tableName = Db2VectorStore.DEFAULT_TABLE_NAME;

	/**
	 * Number of vector coordinates. Zero infers the dimensions.
	 */
	private int dimensions;

	/**
	 * Request approximate search for unfiltered queries on Db2 12.1.5 or later.
	 */
	private boolean approximateSearch;

	/**
	 * @return the configured table name
	 * @since 2.1.1
	 */
	public String getTableName() {
		return this.tableName;
	}

	/**
	 * @param tableName the table name
	 * @since 2.1.1
	 */
	public void setTableName(String tableName) {
		this.tableName = tableName;
	}

	/**
	 * @return the configured dimensions
	 * @since 2.1.1
	 */
	public int getDimensions() {
		return this.dimensions;
	}

	/**
	 * @param dimensions the vector dimensions
	 * @since 2.1.1
	 */
	public void setDimensions(int dimensions) {
		this.dimensions = dimensions;
	}

	/**
	 * @return whether approximate search is enabled
	 * @since 2.1.1
	 */
	public boolean isApproximateSearch() {
		return this.approximateSearch;
	}

	/**
	 * @param approximateSearch whether to enable approximate search
	 * @since 2.1.1
	 */
	public void setApproximateSearch(boolean approximateSearch) {
		this.approximateSearch = approximateSearch;
	}

}
