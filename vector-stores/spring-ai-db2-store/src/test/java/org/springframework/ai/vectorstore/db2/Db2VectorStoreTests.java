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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Unit tests for {@link Db2VectorStore} that need no database.
 *
 * @author Spring AI contributors
 */
class Db2VectorStoreTests {

	private final JdbcTemplate jdbcTemplate = Mockito.mock(JdbcTemplate.class);

	private final EmbeddingModel embeddingModel = Mockito.mock(EmbeddingModel.class);

	@Test
	void vectorTextIsBracketedCommaSeparated() {
		assertThat(Db2VectorStore.toVectorText(new float[] { 0.1f, -2f, 3.5e-3f })).isEqualTo("[0.1,-2.0,0.0035]");
	}

	@Test
	void subnormalValuesAreFlushedToZero() {
		assertThat(Db2VectorStore.toVectorText(new float[] { 1.4E-45f, 1f })).isEqualTo("[0.0,1.0]");
	}

	@Test
	void vectorTextRoundTripsFloatsExactly() {
		float[] original = { 0.123456789f, -1.0e10f, 7.7e-30f, 3.3333333f };
		String[] parts = Db2VectorStore.toVectorText(original).replaceAll("[\\[\\]]", "").split(",");
		for (int i = 0; i < original.length; i++) {
			assertThat(Float.parseFloat(parts[i])).isEqualTo(original[i]);
		}
	}

	@ParameterizedTest
	@ValueSource(strings = { "vector_store; DROP TABLE x", "1abc", "a-b", "a b", "a.b", "\"quoted\"" })
	void invalidTableNamesAreRejected(String name) {
		assertThatIllegalArgumentException().isThrownBy(() -> builder().vectorTableName(name).build());
	}

	@Test
	void blankTableNameFallsBackToDefault() {
		Db2VectorStore store = builder().vectorTableName(" ").dimensions(3).build();
		assertThat(store.createObservationContextBuilder("add").build().getCollectionName())
			.isEqualTo(Db2VectorStore.DEFAULT_TABLE_NAME);
	}

	@Test
	void invalidSchemaNameIsRejected() {
		assertThatIllegalArgumentException().isThrownBy(() -> builder().schemaName("s;--").build());
	}

	@ParameterizedTest
	@ValueSource(ints = { 0, -2, 8169, 100_000 })
	void dimensionsOutsideDb2LimitsAreRejected(int dimensions) {
		assertThatIllegalArgumentException().isThrownBy(() -> builder().dimensions(dimensions).build());
	}

	@Test
	void vectorIndexIsRejectedForDot() {
		assertThatIllegalArgumentException().isThrownBy(
				() -> builder().distanceType(Db2VectorStore.Db2DistanceType.DOT).createVectorIndex(true).build());
	}

	@Test
	void batchSizeMustBePositive() {
		assertThatIllegalArgumentException().isThrownBy(() -> builder().maxDocumentBatchSize(0).build());
	}

	@Test
	void validConfigurationBuilds() {
		Db2VectorStore store = builder().schemaName("MYSCHEMA")
			.vectorTableName("docs_1")
			.dimensions(8168)
			.distanceType(Db2VectorStore.Db2DistanceType.EUCLIDEAN)
			.build();
		assertThat(store.getDistanceType()).isEqualTo(Db2VectorStore.Db2DistanceType.EUCLIDEAN);
		assertThat(store.getName()).isNotBlank();
	}

	@Test
	void observationContextIdentifiesDb2() {
		Db2VectorStore store = builder().dimensions(3).vectorTableName("t1").build();
		var context = store.createObservationContextBuilder("add").build();
		assertThat(context.getDatabaseSystem()).isEqualTo("db2");
		assertThat(context.getCollectionName()).isEqualTo("t1");
		assertThat(context.getSimilarityMetric()).isEqualTo("cosine");
		assertThat(context.getDimensions()).isEqualTo(3);
	}

	private Db2VectorStore.Db2VectorStoreBuilder builder() {
		return Db2VectorStore.builder(this.jdbcTemplate, this.embeddingModel);
	}

}
