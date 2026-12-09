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

package org.springframework.ai.vectorstore.db2;

import java.util.UUID;
import java.util.function.Consumer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.test.vectorstore.AbstractVectorStoreUpsertTests;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Runs the shared {@code upsert} / query-embedding suite against a real IBM Db2.
 *
 * @author Spring AI contributors
 */
class Db2VectorStoreUpsertIT extends AbstractVectorStoreUpsertTests {

	private static final int DIMENSIONS = 8;

	private final JdbcTemplate jdbcTemplate = Db2TestEnvironment.jdbcTemplate();

	private String table;

	@BeforeEach
	void tableName() {
		this.table = "UPSERT_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
	}

	@AfterEach
	void dropTables() {
		this.jdbcTemplate.execute("DROP TABLE IF EXISTS " + this.table);
		this.jdbcTemplate.execute("DROP TABLE IF EXISTS " + this.table + "_2");
	}

	@Override
	protected int embeddingDimensions() {
		return DIMENSIONS;
	}

	@Override
	protected void executeTest(Consumer<VectorStore> testFunction) {
		Db2VectorStore store = newStore(this.table, new HashingEmbeddingModel(DIMENSIONS), true, DIMENSIONS);
		store.afterPropertiesSet();
		testFunction.accept(store);
	}

	@Override
	protected VectorStore createStoreOverExistingSchema(VectorStore schemaOwner, EmbeddingModel embeddingModel) {
		return newStore(this.table, embeddingModel, false, -1);
	}

	@Override
	protected VectorStore createStoreWithConfiguredDimensions(VectorStore schemaOwner, EmbeddingModel embeddingModel,
			int dimensions) {
		Db2VectorStore store = newStore(this.table + "_2", embeddingModel, true, dimensions);
		store.afterPropertiesSet();
		return store;
	}

	private Db2VectorStore newStore(String tableName, EmbeddingModel embeddingModel, boolean initializeSchema,
			int dimensions) {
		Db2VectorStore.Db2VectorStoreBuilder builder = Db2VectorStore.builder(this.jdbcTemplate, embeddingModel)
			.vectorTableName(tableName)
			.initializeSchema(initializeSchema)
			.maxDocumentBatchSize(7);
		if (dimensions > 0) {
			builder.dimensions(dimensions);
		}
		return builder.build();
	}

}
