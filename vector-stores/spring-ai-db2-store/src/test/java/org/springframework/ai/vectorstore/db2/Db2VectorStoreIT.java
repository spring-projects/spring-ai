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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import io.micrometer.observation.tck.TestObservationRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import org.springframework.ai.document.Document;
import org.springframework.ai.document.DocumentMetadata;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.EmbeddedDocument;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.ai.vectorstore.filter.FilterExpressionTextParser;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests for {@link Db2VectorStore} against a real IBM Db2 (see
 * {@link Db2TestEnvironment}).
 *
 * @author Spring AI contributors
 */
class Db2VectorStoreIT {

	private static final int DIMENSIONS = 64;

	private final JdbcTemplate jdbcTemplate = Db2TestEnvironment.jdbcTemplate();

	private final EmbeddingModel embeddingModel = new HashingEmbeddingModel(DIMENSIONS);

	private final FilterExpressionBuilder b = new FilterExpressionBuilder();

	private final List<String> tables = new ArrayList<>();

	private String table;

	@BeforeEach
	void createTableName() {
		this.table = newTableName();
	}

	@AfterEach
	void dropTables() {
		for (String t : this.tables) {
			this.jdbcTemplate.execute("DROP TABLE IF EXISTS " + t);
		}
	}

	private String newTableName() {
		String name = "IT_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
		this.tables.add(name);
		return name;
	}

	private Db2VectorStore store(Db2VectorStore.Db2DistanceType distance) {
		return store(this.table, DIMENSIONS, distance, this.embeddingModel, TestObservationRegistry.create());
	}

	private Db2VectorStore store(String tableName, int dimensions, Db2VectorStore.Db2DistanceType distance,
			EmbeddingModel model, TestObservationRegistry registry) {
		Db2VectorStore store = Db2VectorStore.builder(this.jdbcTemplate, model)
			.vectorTableName(tableName)
			.dimensions(dimensions)
			.distanceType(distance)
			.initializeSchema(true)
			.observationRegistry(registry)
			.build();
		store.afterPropertiesSet();
		return store;
	}

	private static List<Document> sample() {
		return List.of(
				new Document("1", "Spring AI makes building AI applications with Java easy",
						Map.of("country", "BG", "year", 2020, "active", true, "dept", "eng")),
				new Document("2", "IBM Db2 stores vectors natively and supports similarity search",
						Map.of("country", "NL", "year", 2023, "active", false, "dept", "db")),
				new Document("3", "Cooking pasta requires boiling water and salt",
						Map.of("country", "BG", "year", 2022, "active", true, "dept", "food")));
	}

	@Test
	void addAndSearchReturnsNearestWithScoreAndMetadata() {
		Db2VectorStore store = store(Db2VectorStore.Db2DistanceType.COSINE);
		store.add(sample());

		List<Document> results = store
			.similaritySearch(SearchRequest.builder().query("native vectors in Db2").topK(3).build());

		assertThat(results).hasSize(3);
		Document best = results.get(0);
		assertThat(best.getId()).isEqualTo("2");
		assertThat(best.getText()).contains("Db2");
		assertThat(best.getScore()).isBetween(0.0, 1.0);
		assertThat(best.getMetadata()).containsEntry("country", "NL").containsEntry("year", 2023);
		assertThat(best.getMetadata()).containsKey(DocumentMetadata.DISTANCE.value());
		assertThat(best.getScore()).isGreaterThan(results.get(1).getScore());
		assertThat(1.0 - best.getScore()).isCloseTo(
				((Number) best.getMetadata().get(DocumentMetadata.DISTANCE.value())).doubleValue(),
				org.assertj.core.data.Offset.offset(1e-4));
	}

	@Test
	void topKLimitsResults() {
		Db2VectorStore store = store(Db2VectorStore.Db2DistanceType.COSINE);
		store.add(sample());
		assertThat(store.similaritySearch(SearchRequest.builder().query("Db2").topK(1).build())).hasSize(1);
		assertThat(store.similaritySearch(SearchRequest.builder().query("Db2").topK(2).build())).hasSize(2);
		assertThat(store.similaritySearch(SearchRequest.builder().query("Db2").topK(50).build())).hasSize(3);
	}

	@Test
	void emptyStoreReturnsEmptyResult() {
		Db2VectorStore store = store(Db2VectorStore.Db2DistanceType.COSINE);
		assertThat(store.similaritySearch("anything")).isEmpty();
	}

	@Test
	void similarityThresholdFiltersByScore() {
		Db2VectorStore store = store(Db2VectorStore.Db2DistanceType.COSINE);
		store.add(sample());
		List<Document> all = store
			.similaritySearch(SearchRequest.builder().query("native vectors in Db2").topK(3).build());
		double cutoff = (all.get(0).getScore() + all.get(1).getScore()) / 2;

		List<Document> filtered = store.similaritySearch(
				SearchRequest.builder().query("native vectors in Db2").topK(3).similarityThreshold(cutoff).build());

		assertThat(filtered).extracting(Document::getId).containsExactly(all.get(0).getId());
		assertThat(store.similaritySearch(
				SearchRequest.builder().query("native vectors in Db2").similarityThreshold(0.9999999).topK(5).build())
			.stream()
			.allMatch(d -> d.getScore() >= 0.9999999)).isTrue();
	}

	@Test
	void addWithExistingIdReplacesTheRow() {
		Db2VectorStore store = store(Db2VectorStore.Db2DistanceType.COSINE);
		store.add(List.of(new Document("dup", "first version about apples", Map.of("v", 1))));
		store.add(List.of(new Document("dup", "second version about oranges", Map.of("v", 2))));

		List<Document> results = store.similaritySearch(SearchRequest.builder().query("oranges").topK(10).build());
		assertThat(results).hasSize(1);
		assertThat(results.get(0).getText()).isEqualTo("second version about oranges");
		assertThat(results.get(0).getMetadata()).containsEntry("v", 2);
		assertThat(this.jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + this.table, Integer.class)).isEqualTo(1);
	}

	@Test
	void deleteByIds() {
		Db2VectorStore store = store(Db2VectorStore.Db2DistanceType.COSINE);
		store.add(sample());
		store.delete(List.of("1", "3", "does-not-exist"));
		assertThat(store.similaritySearch(SearchRequest.builder().query("Db2").topK(10).build()))
			.extracting(Document::getId)
			.containsExactly("2");
	}

	@Test
	void deleteByFilter() {
		Db2VectorStore store = store(Db2VectorStore.Db2DistanceType.COSINE);
		store.add(sample());
		store.delete(this.b.eq("country", "BG").build());
		assertThat(store.similaritySearch(SearchRequest.builder().query("Db2").topK(10).build()))
			.extracting(Document::getId)
			.containsExactly("2");
	}

	@Test
	void filterOperators() {
		Db2VectorStore store = store(Db2VectorStore.Db2DistanceType.COSINE);
		store.add(sample());

		assertThat(ids(store, this.b.eq("country", "BG").build())).containsExactlyInAnyOrder("1", "3");
		assertThat(ids(store, this.b.ne("country", "BG").build())).containsExactly("2");
		assertThat(ids(store, this.b.gt("year", 2020).build())).containsExactlyInAnyOrder("2", "3");
		assertThat(ids(store, this.b.gte("year", 2022).build())).containsExactlyInAnyOrder("2", "3");
		assertThat(ids(store, this.b.lt("year", 2022).build())).containsExactly("1");
		assertThat(ids(store, this.b.lte("year", 2022).build())).containsExactlyInAnyOrder("1", "3");
		assertThat(ids(store, this.b.in("dept", "eng", "db").build())).containsExactlyInAnyOrder("1", "2");
		assertThat(ids(store, this.b.nin("dept", "eng", "db").build())).containsExactly("3");
		assertThat(ids(store, this.b.eq("active", true).build())).containsExactlyInAnyOrder("1", "3");
		assertThat(ids(store, this.b.and(this.b.eq("country", "BG"), this.b.gt("year", 2020)).build()))
			.containsExactly("3");
		assertThat(ids(store, this.b.or(this.b.eq("dept", "eng"), this.b.eq("dept", "db")).build()))
			.containsExactlyInAnyOrder("1", "2");
		assertThat(ids(store, this.b.not(this.b.eq("country", "BG")).build())).containsExactly("2");
		assertThat(ids(store, this.b.in("year", 2020, 2023).build())).containsExactlyInAnyOrder("1", "2");
		assertThat(ids(store,
				new FilterExpressionTextParser().parse("country == 'BG' && (year >= 2022 || dept == 'eng')")))
			.containsExactlyInAnyOrder("1", "3");
	}

	@Test
	void filterOnMissingNullAndNestedMetadata() {
		Db2VectorStore store = store(Db2VectorStore.Db2DistanceType.COSINE);
		store.add(List.of(new Document("a", "alpha doc", Map.of("opt", "x", "address", Map.of("city", "Sofia"))),
				new Document("b", "beta doc", Map.of("other", 1)), new Document("c", "gamma doc", Map.of("note", "n")),
				new Document("d", "delta doc", Map.of("address", Map.of("city", "Oslo"), "arr", List.of(1, 2)))));

		assertThat(ids(store, this.b.isNull("opt").build())).containsExactlyInAnyOrder("b", "c", "d");
		assertThat(ids(store, this.b.isNotNull("opt").build())).containsExactly("a");
		assertThat(ids(store, this.b.eq("address.city", "Sofia").build())).containsExactly("a");
		assertThat(ids(store, this.b.in("address.city", "Sofia", "Oslo").build())).containsExactlyInAnyOrder("a", "d");
		// a missing key never matches equality or inequality
		assertThat(ids(store, this.b.ne("opt", "zzz").build())).containsExactly("a");
		assertThat(ids(store, this.b.isNotNull("arr").build())).containsExactly("d");
	}

	@Test
	void numericFilterIgnoresNonNumericValuesInsteadOfFailing() {
		Db2VectorStore store = store(Db2VectorStore.Db2DistanceType.COSINE);
		store
			.add(List.of(new Document("n", "numeric", Map.of("k", 10)), new Document("s", "string", Map.of("k", "abc")),
					new Document("m", "missing", Map.of("z", 1)), new Document("t", "bool", Map.of("k", true)),
					new Document("l", "long string", Map.of("k", "x".repeat(30000)))));

		assertThat(ids(store, this.b.gt("k", 5).build())).containsExactly("n");
		assertThat(ids(store, this.b.eq("k", 10).build())).containsExactly("n");
		assertThat(ids(store, this.b.lt("k", 5).build())).isEmpty();
	}

	@Test
	void filterValuesWithQuotesAndInjectionAttemptsAreInert() {
		Db2VectorStore store = store(Db2VectorStore.Db2DistanceType.COSINE);
		String tricky = "O'Brien \"quoted\" ; DROP TABLE " + this.table + " --";
		store.add(List.of(new Document("q", "tricky", Map.of("name", tricky)),
				new Document("r", "plain", Map.of("name", "x"))));

		assertThat(ids(store, this.b.eq("name", tricky).build())).containsExactly("q");
		assertThat(ids(store, this.b.eq("name", "x' OR '1'='1").build())).isEmpty();
		assertThat(this.jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + this.table, Integer.class)).isEqualTo(2);
		assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> store.similaritySearch(
				SearchRequest.builder().query("x").filterExpression(this.b.eq("a') OR 1=1 --", "v").build()).build()));
	}

	@Test
	void unicodeAndLargeContentRoundTrip() {
		Db2VectorStore store = store(Db2VectorStore.Db2DistanceType.COSINE);
		String unicode = "Grüße, 世界, мир, 🙂 — Db2";
		String large = "word ".repeat(40_000);
		store.add(List.of(new Document("u", unicode, Map.of("lang", "мир"))));
		// bypasses the token-count batching of add(), which rejects documents this large
		store.upsert(
				List.of(new EmbeddedDocument(new Document("big", large, Map.of()), this.embeddingModel.embed("big"))));

		assertThat(store.similaritySearch(SearchRequest.builder().query(unicode + " big").topK(5).build()))
			.extracting(Document::getId, Document::getText)
			.contains(org.assertj.core.groups.Tuple.tuple("u", unicode),
					org.assertj.core.groups.Tuple.tuple("big", large));
		assertThat(ids(store, this.b.eq("lang", "мир").build())).containsExactly("u");
	}

	@ParameterizedTest
	@EnumSource(Db2VectorStore.Db2DistanceType.class)
	void everyDistanceTypeRanksIdenticalVectorFirst(Db2VectorStore.Db2DistanceType distance) {
		Db2VectorStore store = store(distance);
		store.add(sample());
		List<Document> results = store
			.similaritySearch(SearchRequest.builder().query(sample().get(1).getText()).topK(3).build());
		assertThat(results).hasSize(3);
		assertThat(results.get(0).getId()).isEqualTo("2");
		assertThat(results.get(0).getScore()).isGreaterThanOrEqualTo(results.get(1).getScore());
		if (distance == Db2VectorStore.Db2DistanceType.COSINE) {
			assertThat(results.get(0).getScore()).isCloseTo(1.0, org.assertj.core.data.Offset.offset(1e-4));
		}
		if (distance == Db2VectorStore.Db2DistanceType.EUCLIDEAN) {
			assertThat(results.get(0).getScore()).isCloseTo(1.0, org.assertj.core.data.Offset.offset(1e-4));
		}
		if (distance == Db2VectorStore.Db2DistanceType.DOT) {
			// vectors are L2-normalised, so the dot product of identical vectors is 1
			assertThat(results.get(0).getScore()).isCloseTo(1.0, org.assertj.core.data.Offset.offset(1e-4));
		}
	}

	@Test
	void queryEmbeddingSearchBypassesTheEmbeddingModel() {
		Db2VectorStore store = store(Db2VectorStore.Db2DistanceType.COSINE);
		store.add(sample());
		float[] query = this.embeddingModel.embed("cooking pasta");
		List<Document> results = store.similaritySearch(query, SearchRequest.builder().topK(1).build());
		assertThat(results).extracting(Document::getId).containsExactly("3");
	}

	@Test
	void invalidDimensionsAreRejectedBeforeAnyWrite() {
		Db2VectorStore store = store(Db2VectorStore.Db2DistanceType.COSINE);
		assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> store
			.upsert(List.of(new EmbeddedDocument(new Document("w", "wrong", Map.of()), new float[DIMENSIONS + 1]))));
		assertThatExceptionOfType(IllegalArgumentException.class)
			.isThrownBy(() -> store.similaritySearch(new float[] { 0.1f, 0.2f }, SearchRequest.builder().build()));
		assertThat(this.jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + this.table, Integer.class)).isZero();
	}

	@Test
	void zeroVectorIsRejectedForCosine() {
		Db2VectorStore store = store(Db2VectorStore.Db2DistanceType.COSINE);
		assertThatThrownBy(() -> store.similaritySearch(new float[DIMENSIONS], SearchRequest.builder().build()))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("zero vector");
	}

	@Test
	void databaseErrorsSurfaceWithDetails() {
		Db2VectorStore store = Db2VectorStore.builder(this.jdbcTemplate, this.embeddingModel)
			.vectorTableName("DOES_NOT_EXIST_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8))
			.dimensions(DIMENSIONS)
			.build();
		assertThatThrownBy(() -> store.add(sample())).isInstanceOf(org.springframework.dao.DataAccessException.class)
			.hasMessageContaining("DOES_NOT_EXIST");
	}

	@Test
	void largeDimensionsRoundTrip() {
		int dims = 4096;
		EmbeddingModel big = new HashingEmbeddingModel(dims);
		Db2VectorStore store = store(newTableName(), dims, Db2VectorStore.Db2DistanceType.COSINE, big,
				TestObservationRegistry.create());
		store.add(sample());
		assertThat(store.similaritySearch(SearchRequest.builder().query("cooking pasta salt").topK(1).build()))
			.extracting(Document::getId)
			.containsExactly("3");
	}

	@Test
	void schemaInitializationIsIdempotentAndCanRecreate() {
		Db2VectorStore first = store(Db2VectorStore.Db2DistanceType.COSINE);
		first.add(sample());
		// same table again: must not fail and must keep the data
		Db2VectorStore second = store(Db2VectorStore.Db2DistanceType.COSINE);
		assertThat(second.similaritySearch(SearchRequest.builder().query("Db2").topK(10).build())).hasSize(3);

		Db2VectorStore recreated = Db2VectorStore.builder(this.jdbcTemplate, this.embeddingModel)
			.vectorTableName(this.table)
			.dimensions(DIMENSIONS)
			.initializeSchema(true)
			.removeExistingVectorStoreTable(true)
			.build();
		recreated.afterPropertiesSet();
		assertThat(recreated.similaritySearch(SearchRequest.builder().query("Db2").topK(10).build())).isEmpty();
	}

	@Test
	void dimensionIsTakenFromTheEmbeddingModelWhenNotConfigured() {
		Db2VectorStore store = Db2VectorStore.builder(this.jdbcTemplate, this.embeddingModel)
			.vectorTableName(this.table)
			.initializeSchema(true)
			.build();
		store.afterPropertiesSet();
		store.add(sample());
		assertThat(store.similaritySearch(SearchRequest.builder().query("Db2").topK(10).build())).hasSize(3);
		assertThat(this.jdbcTemplate.queryForObject(
				"SELECT LENGTH FROM SYSCAT.COLUMNS WHERE TABSCHEMA = CURRENT SCHEMA AND TABNAME = ? AND COLNAME = 'EMBEDDING'",
				Integer.class, this.table.toUpperCase(java.util.Locale.ROOT)))
			.isEqualTo(DIMENSIONS);
	}

	@Test
	void vectorIndexIsCreatedOnceWhenRequested() {
		String t = newTableName();
		Db2VectorStore.Db2VectorStoreBuilder builder = Db2VectorStore.builder(this.jdbcTemplate, this.embeddingModel)
			.vectorTableName(t)
			.dimensions(DIMENSIONS)
			.initializeSchema(true)
			.createVectorIndex(true);
		builder.build().afterPropertiesSet();
		builder.build().afterPropertiesSet();
		assertThat(this.jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM SYSCAT.INDEXES WHERE INDSCHEMA = CURRENT SCHEMA AND INDNAME = ?", Integer.class,
				(t + "_vec_idx").toUpperCase(java.util.Locale.ROOT)))
			.isEqualTo(1);
		Db2VectorStore store = builder.build();
		store.add(sample());
		assertThat(store.similaritySearch(SearchRequest.builder().query("cooking pasta").topK(1).build())).isNotEmpty();
	}

	@Test
	void observationsAreRecordedWithDb2Provider() {
		TestObservationRegistry registry = TestObservationRegistry.create();
		Db2VectorStore store = store(this.table, DIMENSIONS, Db2VectorStore.Db2DistanceType.COSINE, this.embeddingModel,
				registry);
		store.add(sample());
		store.similaritySearch("Db2");
		store.delete(List.of("1"));

		io.micrometer.observation.tck.TestObservationRegistryAssert.assertThat(registry)
			.hasObservationWithNameEqualTo("db.vector.client.operation")
			.that()
			.hasLowCardinalityKeyValue("db.system", "db2")
			.hasLowCardinalityKeyValue("db.operation.name", "add");
	}

	private List<String> ids(Db2VectorStore store, Filter.Expression filter) {
		return store
			.similaritySearch(SearchRequest.builder().query("document").topK(50).filterExpression(filter).build())
			.stream()
			.map(Document::getId)
			.toList();
	}

}
