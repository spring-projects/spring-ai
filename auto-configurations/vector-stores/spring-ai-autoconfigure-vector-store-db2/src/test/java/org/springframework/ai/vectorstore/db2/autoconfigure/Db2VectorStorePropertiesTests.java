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

import org.junit.jupiter.api.Test;

import org.springframework.ai.vectorstore.db2.Db2VectorStore;
import org.springframework.ai.vectorstore.db2.Db2VectorStore.Db2DistanceType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link Db2VectorStoreProperties}.
 *
 * @author Spring AI contributors
 */
class Db2VectorStorePropertiesTests {

	@Test
	void defaultValues() {
		var props = new Db2VectorStoreProperties();
		assertThat(props.getTableName()).isEqualTo(Db2VectorStore.DEFAULT_TABLE_NAME);
		assertThat(props.getSchemaName()).isNull();
		assertThat(props.getDimensions()).isEqualTo(-1);
		assertThat(props.getDistanceType()).isEqualTo(Db2DistanceType.COSINE);
		assertThat(props.isRemoveExistingVectorStoreTable()).isFalse();
		assertThat(props.isCreateVectorIndex()).isFalse();
		assertThat(props.isInitializeSchema()).isFalse();
		assertThat(props.getMaxDocumentBatchSize()).isEqualTo(Db2VectorStore.DEFAULT_MAX_DOCUMENT_BATCH_SIZE);
	}

	@Test
	void customValues() {
		var props = new Db2VectorStoreProperties();
		props.setTableName("docs");
		props.setSchemaName("APP");
		props.setDimensions(1536);
		props.setDistanceType(Db2DistanceType.EUCLIDEAN);
		props.setRemoveExistingVectorStoreTable(true);
		props.setCreateVectorIndex(true);
		props.setMaxDocumentBatchSize(50);
		props.setInitializeSchema(true);

		assertThat(props.getTableName()).isEqualTo("docs");
		assertThat(props.getSchemaName()).isEqualTo("APP");
		assertThat(props.getDimensions()).isEqualTo(1536);
		assertThat(props.getDistanceType()).isEqualTo(Db2DistanceType.EUCLIDEAN);
		assertThat(props.isRemoveExistingVectorStoreTable()).isTrue();
		assertThat(props.isCreateVectorIndex()).isTrue();
		assertThat(props.getMaxDocumentBatchSize()).isEqualTo(50);
		assertThat(props.isInitializeSchema()).isTrue();
	}

}
