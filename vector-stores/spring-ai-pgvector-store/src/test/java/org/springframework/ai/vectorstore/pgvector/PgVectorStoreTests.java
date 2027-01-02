/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.pgvector;

import java.sql.ResultSet;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.postgresql.util.PGobject;

import org.springframework.ai.document.Document;
import org.springframework.ai.document.DocumentMetadata;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.EmbeddedDocument;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionTextParser;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.only;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * @author Muthukumaran Navaneethakrishnan
 * @author Soby Chacko
 * @author Minju Kim
 */
public class PgVectorStoreTests {

	@ParameterizedTest(name = "{0} - Verifies valid Table name")
	@CsvSource({
			// Standard valid cases
			"customvectorstore, true", "user_data, true", "test123, true", "valid_table_name, true",

			// Edge cases
			"'', false", // Empty string
			"   , false", // Spaces only
			"custom vector store, false", // Spaces in name
			"customvectorstore;, false", // Semicolon appended
			"customvectorstore--, false", // SQL comment appended
			"drop table users;, false", // SQL command as a name
			"customvectorstore;drop table users;, false", // Valid name followed by
			// command
			"customvectorstore#, false", // Hash character included
			"customvectorstore$, false", // Dollar sign included
			"1, false", // Numeric only
			"customvectorstore or 1=1, false", // SQL Injection attempt
			"customvectorstore;--, false", // Ending with comment
			"custom_vector_store; DROP TABLE users;, false", // Injection with valid part
			"'customvectorstore\u0000', false", // Null byte included
			"'customvectorstore\n', false", // Newline character
			"12345678901234567890123456789012345678901234567890123456789012345, false" // More
	// than
	// 64
	// characters
	})
	void isValidTable(String tableName, Boolean expected) {
		assertThat(PgVectorSchemaValidator.isValidNameForDatabaseObject(tableName)).isEqualTo(expected);
	}

	@Test
	void invalidTableNameIsRejectedBeforeAnySqlReachesTheDatabase() {
		var jdbcTemplate = mock(JdbcTemplate.class);
		var embeddingModel = mock(EmbeddingModel.class);

		// Names are interpolated into the initialization SQL, reject them before it runs
		var vectorStore = PgVectorStore.builder(jdbcTemplate, embeddingModel)
			.vectorTableName("vector_store; DROP TABLE users;")
			.dimensions(1024)
			.initializeSchema(true)
			.vectorTableValidationsEnabled(true)
			.build();

		assertThatIllegalArgumentException().isThrownBy(vectorStore::afterPropertiesSet);
		verify(jdbcTemplate, never()).execute(anyString());
	}

	@Test
	void invalidContentFieldNameIsRejectedBeforeAnySqlReachesTheDatabase() {
		var jdbcTemplate = mock(JdbcTemplate.class);
		var embeddingModel = mock(EmbeddingModel.class);

		assertThatIllegalArgumentException().isThrownBy(() -> PgVectorStore.builder(jdbcTemplate, embeddingModel)
			.contentFieldName("content; DROP TABLE users;")
			.build());
	}

	@Test
	void customColumnNamesAreUsedInUpsertAndSimilaritySearchSql() {
		var jdbcTemplate = mock(JdbcTemplate.class);
		var embeddingModel = mock(EmbeddingModel.class);
		when(embeddingModel.dimensions()).thenReturn(3);
		when(embeddingModel.embed(anyString())).thenReturn(new float[] { 0.1f, 0.2f, 0.3f });
		when(jdbcTemplate.query(anyString(), ArgumentMatchers.<RowMapper<Document>>any(), any(), any(), any(), any()))
			.thenReturn(List.of());

		var store = PgVectorStore.builder(jdbcTemplate, embeddingModel)
			.contentFieldName("body")
			.metadataFieldName("meta")
			.embeddingFieldName("vec")
			.build();

		store.doAdd(List.of(new Document("foo")));

		var upsertSqlCaptor = ArgumentCaptor.forClass(String.class);
		verify(jdbcTemplate).batchUpdate(upsertSqlCaptor.capture(), any(BatchPreparedStatementSetter.class));
		assertThat(upsertSqlCaptor.getValue()).contains("body", "meta", "vec").doesNotContain("content", "embedding");

		store.doSimilaritySearch(SearchRequest.builder().query("hello").topK(5).similarityThresholdAll().build());

		var searchSqlCaptor = ArgumentCaptor.forClass(String.class);
		verify(jdbcTemplate).query(searchSqlCaptor.capture(), ArgumentMatchers.<RowMapper<Document>>any(), any(), any(),
				any(), any());
		assertThat(searchSqlCaptor.getValue()).contains("vec").doesNotContain("embedding <");
	}

	@Test
	void customMetadataColumnNameIsUsedInFilteredSimilaritySearch() {
		var jdbcTemplate = mock(JdbcTemplate.class);
		var embeddingModel = mock(EmbeddingModel.class);
		when(embeddingModel.embed(anyString())).thenReturn(new float[] { 0.1f, 0.2f, 0.3f });
		when(jdbcTemplate.query(anyString(), ArgumentMatchers.<RowMapper<Document>>any(), any(), any(), any(), any()))
			.thenReturn(List.of());

		var store = PgVectorStore.builder(jdbcTemplate, embeddingModel).metadataFieldName("meta").build();

		store.doSimilaritySearch(SearchRequest.builder()
			.query("hello")
			.topK(5)
			.similarityThresholdAll()
			.filterExpression("author == 'jane'")
			.build());

		var sqlCaptor = ArgumentCaptor.forClass(String.class);
		verify(jdbcTemplate).query(sqlCaptor.capture(), ArgumentMatchers.<RowMapper<Document>>any(), any(), any(),
				any(), any());
		assertThat(sqlCaptor.getValue()).contains("meta::jsonb @@").doesNotContain("metadata");
	}

	@Test
	void emptyQueryWithFilterSkipsEmbeddingAndLimitsResultsById() {
		var jdbcTemplate = mock(JdbcTemplate.class);
		var embeddingModel = mock(EmbeddingModel.class);
		var store = PgVectorStore.builder(jdbcTemplate, embeddingModel)
			.schemaName("library")
			.vectorTableName("books")
			.contentFieldName("body")
			.metadataFieldName("meta")
			.build();

		store.similaritySearch(SearchRequest.builder().filterExpression("author == 'jane'").topK(2).build());

		verify(embeddingModel, never()).embed(anyString());
		var sql = ArgumentCaptor.forClass(String.class);
		verify(jdbcTemplate).query(sql.capture(), ArgumentMatchers.<RowMapper<Document>>any(), eq(2));
		assertThat(sql.getValue()).contains("body", "meta", "FROM library.books WHERE meta::jsonb @@", "jane")
			.endsWith("ORDER BY id LIMIT ?")
			.doesNotContain("embedding");
	}

	@Test
	void emptyQueryWithoutFilterStillUsesEmbeddingSearch() {
		var jdbcTemplate = mock(JdbcTemplate.class);
		var embeddingModel = mock(EmbeddingModel.class);
		when(embeddingModel.embed("")).thenReturn(new float[] { 0.1f, 0.2f, 0.3f });
		var store = PgVectorStore.builder(jdbcTemplate, embeddingModel).build();

		store.similaritySearch(SearchRequest.builder().build());

		verify(embeddingModel).embed("");
	}

	@Test
	void upsertReadsVectorSizeFromCustomEmbeddingColumn() {
		var jdbcTemplate = mock(JdbcTemplate.class);
		var embeddingModel = mock(EmbeddingModel.class);
		when(jdbcTemplate.queryForList(anyString(), eq(Integer.class), any(), any(), any())).thenReturn(List.of(3));

		var store = PgVectorStore.builder(jdbcTemplate, embeddingModel).embeddingFieldName("Vec").build();

		store.doUpsert(List.of(new EmbeddedDocument(new Document("foo"), new float[] { 0.1f, 0.2f, 0.3f })));

		verify(jdbcTemplate).queryForList(anyString(), eq(Integer.class), eq("public"), eq("vector_store"), eq("vec"));
		verify(jdbcTemplate).batchUpdate(anyString(), any(BatchPreparedStatementSetter.class));
		verify(embeddingModel, never()).dimensions();
	}

	@Test
	void failedSchemaReadLeavesTheSizeUnknownAndIsRetried() {
		var jdbcTemplate = mock(JdbcTemplate.class);
		var embeddingModel = mock(EmbeddingModel.class);
		when(jdbcTemplate.queryForList(anyString(), eq(Integer.class), any(), any(), any()))
			.thenThrow(new DataAccessResourceFailureException("connection lost"))
			.thenReturn(List.of(4));
		when(jdbcTemplate.query(anyString(), ArgumentMatchers.<RowMapper<Document>>any(), any(), any(), any(), any()))
			.thenReturn(List.of());
		var store = PgVectorStore.builder(jdbcTemplate, embeddingModel).build();
		var request = SearchRequest.builder().query("hello").topK(5).similarityThresholdAll().build();

		// The lookup fails, so the size is unknown and the check is left to Postgres
		// instead of being made against a guess from the model
		assertThatNoException().isThrownBy(() -> store.doSimilaritySearch(new float[] { 0.1f, 0.2f, 0.3f }, request));

		// Once the table can be read again the real size applies
		assertThatIllegalArgumentException()
			.isThrownBy(() -> store.doSimilaritySearch(new float[] { 0.1f, 0.2f, 0.3f }, request))
			.withMessageContaining("dimension 3")
			.withMessageContaining("dimension 4");
		verify(embeddingModel, never()).dimensions();
	}

	@Test
	void columnWithoutDeclaredSizeIsNotCheckedAgainstTheModel() {
		var jdbcTemplate = mock(JdbcTemplate.class);
		var embeddingModel = mock(EmbeddingModel.class);
		when(embeddingModel.dimensions()).thenReturn(3);
		// atttypmod is -1 for a column declared as plain vector
		when(jdbcTemplate.queryForList(anyString(), eq(Integer.class), any(), any(), any())).thenReturn(List.of(-1));
		var store = PgVectorStore.builder(jdbcTemplate, embeddingModel).build();

		store.doUpsert(List.of(new EmbeddedDocument(new Document("foo"), new float[] { 0.1f, 0.2f, 0.3f, 0.4f })));
		store.doUpsert(List.of(new EmbeddedDocument(new Document("bar"), new float[] { 0.1f, 0.2f, 0.3f, 0.4f })));

		verify(jdbcTemplate, times(2)).batchUpdate(anyString(), any(BatchPreparedStatementSetter.class));
		// Known to be unconstrained after the first lookup, so it is not read again
		verify(jdbcTemplate, times(1)).queryForList(anyString(), eq(Integer.class), any(), any(), any());
		verify(embeddingModel, never()).dimensions();
	}

	@Test
	void missingTableLeavesTheSizeUnknownInsteadOfAskingTheModel() {
		var jdbcTemplate = mock(JdbcTemplate.class);
		var embeddingModel = mock(EmbeddingModel.class);
		when(jdbcTemplate.queryForList(anyString(), eq(Integer.class), any(), any(), any())).thenReturn(List.of());
		var store = PgVectorStore.builder(jdbcTemplate, embeddingModel).build();

		store.doUpsert(List.of(new EmbeddedDocument(new Document("foo"), new float[] { 0.1f, 0.2f, 0.3f })));

		verify(jdbcTemplate).batchUpdate(anyString(), any(BatchPreparedStatementSetter.class));
		verify(embeddingModel, never()).dimensions();
	}

	@Test
	void initializingOverAnExistingTableDoesNotAskTheModel() {
		var jdbcTemplate = mock(JdbcTemplate.class);
		var embeddingModel = mock(EmbeddingModel.class);
		when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), any(), any())).thenReturn(1);
		var store = PgVectorStore.builder(jdbcTemplate, embeddingModel).initializeSchema(true).build();

		store.afterPropertiesSet();

		verify(jdbcTemplate, never()).execute(contains("CREATE TABLE"));
		verify(embeddingModel, never()).dimensions();
	}

	@Test
	void initializingCreatesTheTableWithTheModelSizeAndThenChecksAgainstIt() {
		var jdbcTemplate = mock(JdbcTemplate.class);
		var embeddingModel = mock(EmbeddingModel.class);
		when(embeddingModel.dimensions()).thenReturn(3);
		when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), any(), any()))
			.thenThrow(new DataAccessResourceFailureException("no such table"));
		var store = PgVectorStore.builder(jdbcTemplate, embeddingModel).initializeSchema(true).build();

		store.afterPropertiesSet();

		verify(jdbcTemplate).execute(contains("vector(3)"));
		// The table was just created with this size, so there is nothing to read back
		assertThatIllegalArgumentException().isThrownBy(
				() -> store.doUpsert(List.of(new EmbeddedDocument(new Document("foo"), new float[] { 0.1f, 0.2f }))));
		verify(jdbcTemplate, never()).queryForList(anyString(), eq(Integer.class), any(), any(), any());
	}

	@Test
	void customMetadataColumnNameIsUsedInDeleteByFilter() {
		var jdbcTemplate = mock(JdbcTemplate.class);
		var embeddingModel = mock(EmbeddingModel.class);
		var store = PgVectorStore.builder(jdbcTemplate, embeddingModel).metadataFieldName("meta").build();

		store.doDelete(
				new Filter.Expression(Filter.ExpressionType.EQ, new Filter.Key("author"), new Filter.Value("jane")));

		var sqlCaptor = ArgumentCaptor.forClass(String.class);
		verify(jdbcTemplate).update(sqlCaptor.capture());
		assertThat(sqlCaptor.getValue()).contains("meta::jsonb @@").doesNotContain("metadata");
	}

	@Test
	@SuppressWarnings("unchecked")
	void rowMapperUsesCustomContentAndMetadataColumnNames() throws Exception {
		var jdbcTemplate = mock(JdbcTemplate.class);
		var embeddingModel = mock(EmbeddingModel.class);
		ArgumentCaptor<RowMapper<Document>> rowMapperCaptor = ArgumentCaptor.forClass(RowMapper.class);
		when(jdbcTemplate.query(anyString(), rowMapperCaptor.capture(), any(), any(), any(), any()))
			.thenReturn(List.of());

		var store = PgVectorStore.builder(jdbcTemplate, embeddingModel)
			.contentFieldName("body")
			.metadataFieldName("meta")
			.build();
		store.doSimilaritySearch(SearchRequest.builder().query("hello").topK(5).similarityThresholdAll().build());

		var pgMetadata = new PGobject();
		pgMetadata.setType("json");
		pgMetadata.setValue("{\"author\": \"jane\"}");

		var resultSet = mock(ResultSet.class);
		when(resultSet.getString("id")).thenReturn("doc-1");
		when(resultSet.getString("body")).thenReturn("hello world");
		when(resultSet.getObject("meta", PGobject.class)).thenReturn(pgMetadata);
		when(resultSet.getFloat("distance")).thenReturn(0.42f);

		Document document = rowMapperCaptor.getValue().mapRow(resultSet, 0);

		assertThat(document.getText()).isEqualTo("hello world");
		assertThat(document.getMetadata()).containsEntry("author", "jane");
	}

	@Test
	void shouldAddDocumentsInBatchesAndEmbedOnce() {
		// Given
		var jdbcTemplate = mock(JdbcTemplate.class);
		var embeddingModel = mock(EmbeddingModel.class);
		var pgVectorStore = PgVectorStore.builder(jdbcTemplate, embeddingModel).maxDocumentBatchSize(1000).build();

		// Testing with 9989 documents
		var documents = Collections.nCopies(9989, new Document("foo"));

		// When
		pgVectorStore.doAdd(documents);

		// Then
		verify(embeddingModel, only()).embed(eq(documents), any(), any());

		var batchUpdateCaptor = ArgumentCaptor.forClass(BatchPreparedStatementSetter.class);
		verify(jdbcTemplate, times(10)).batchUpdate(anyString(), batchUpdateCaptor.capture());

		assertThat(batchUpdateCaptor.getAllValues()).hasSize(10)
			.allSatisfy(BatchPreparedStatementSetter::getBatchSize)
			.satisfies(batches -> {
				for (int i = 0; i < 9; i++) {
					assertThat(batches.get(i).getBatchSize()).as("Batch at index %d should have size 10", i)
						.isEqualTo(1000);
				}
				assertThat(batches.get(9).getBatchSize()).as("Last batch should have size 989").isEqualTo(989);
			});
	}

	@Test
	void deleteByFilterDoublesSingleQuotesWhenMetadataKeyContainsApostrophe() {
		var jdbcTemplate = mock(JdbcTemplate.class);
		var embeddingModel = mock(EmbeddingModel.class);
		var store = PgVectorStore.builder(jdbcTemplate, embeddingModel).build();

		var expression = new Filter.Expression(Filter.ExpressionType.EQ, new Filter.Key("O'Brien"),
				new Filter.Value("n"));

		store.doDelete(expression);

		var sqlCaptor = ArgumentCaptor.forClass(String.class);
		verify(jdbcTemplate).update(sqlCaptor.capture());
		assertThat(sqlCaptor.getValue()).contains("O''Brien");
		assertThat(sqlCaptor.getValue()).contains("$.\"" + "O''Brien\" == \"n\"");
	}

	@Test
	void deleteByFilterDoublesSingleQuotesWhenStringValueContainsApostrophe() {
		var jdbcTemplate = mock(JdbcTemplate.class);
		var embeddingModel = mock(EmbeddingModel.class);
		var store = PgVectorStore.builder(jdbcTemplate, embeddingModel).build();

		var expression = new Filter.Expression(Filter.ExpressionType.EQ, new Filter.Key("author"),
				new Filter.Value("O'Connor"));

		store.doDelete(expression);

		var sqlCaptor = ArgumentCaptor.forClass(String.class);
		verify(jdbcTemplate).update(sqlCaptor.capture());
		assertThat(sqlCaptor.getValue()).contains("O''Connor");
	}

	@Test
	void deleteByFilterFromTextParserDoublesSingleQuotesForQuotedKeyWithApostrophe() {
		var jdbcTemplate = mock(JdbcTemplate.class);
		var embeddingModel = mock(EmbeddingModel.class);
		var store = PgVectorStore.builder(jdbcTemplate, embeddingModel).build();

		var expression = new FilterExpressionTextParser().parse("\"vendor\" == \"ACME's\"");

		store.doDelete(expression);

		var sqlCaptor = ArgumentCaptor.forClass(String.class);
		verify(jdbcTemplate).update(sqlCaptor.capture());
		assertThat(sqlCaptor.getValue()).contains("ACME''s");
	}

	@Test
	void similaritySearchDoublesSingleQuotesInsideJsonPathSqlLiteral() {
		var jdbcTemplate = mock(JdbcTemplate.class);
		var embeddingModel = mock(EmbeddingModel.class);
		when(embeddingModel.dimensions()).thenReturn(3);
		when(embeddingModel.embed(anyString())).thenReturn(new float[] { 0.1f, 0.2f, 0.3f });
		when(jdbcTemplate.query(anyString(), ArgumentMatchers.<RowMapper<Document>>any(), any(), any(), any(), any()))
			.thenReturn(List.of());

		var store = PgVectorStore.builder(jdbcTemplate, embeddingModel).build();

		var expression = new FilterExpressionTextParser().parse("\"O'Brien\" == 'x'");
		var request = SearchRequest.builder()
			.query("hello")
			.topK(5)
			.similarityThresholdAll()
			.filterExpression(expression)
			.build();

		store.doSimilaritySearch(request);

		var sqlCaptor = ArgumentCaptor.forClass(String.class);
		verify(jdbcTemplate).query(sqlCaptor.capture(), ArgumentMatchers.<RowMapper<Document>>any(), any(), any(),
				any(), any());
		assertThat(sqlCaptor.getValue()).contains("metadata::jsonb @@ '");
		assertThat(sqlCaptor.getValue()).contains("O''Brien");
	}

	@Test
	@SuppressWarnings("unchecked")
	void rowMapperSkipsDistanceMetadataWhenUserAlreadyUsesThatKey() throws Exception {
		var jdbcTemplate = mock(JdbcTemplate.class);
		var embeddingModel = mock(EmbeddingModel.class);
		ArgumentCaptor<RowMapper<Document>> rowMapperCaptor = ArgumentCaptor.forClass(RowMapper.class);
		when(jdbcTemplate.query(anyString(), rowMapperCaptor.capture(), any(), any(), any(), any()))
			.thenReturn(List.of());

		var store = PgVectorStore.builder(jdbcTemplate, embeddingModel).build();
		store.doSimilaritySearch(SearchRequest.builder().query("hello").topK(5).similarityThresholdAll().build());

		var pgMetadata = new PGobject();
		pgMetadata.setType("json");
		pgMetadata.setValue("{\"distance\": \"12.5 miles from depot\"}");

		var resultSet = mock(ResultSet.class);
		when(resultSet.getString("id")).thenReturn("doc-1");
		when(resultSet.getString("content")).thenReturn("hello world");
		when(resultSet.getObject("metadata", PGobject.class)).thenReturn(pgMetadata);
		when(resultSet.getFloat("distance")).thenReturn(0.42f);

		Document document = rowMapperCaptor.getValue().mapRow(resultSet, 0);

		assertThat(document.getMetadata()).containsEntry(DocumentMetadata.DISTANCE.value(), "12.5 miles from depot");
		assertThat(document.getScore()).isEqualTo(1.0 - 0.42f);
	}

	@Test
	@SuppressWarnings("unchecked")
	void rowMapperAddsDistanceMetadataWhenAbsent() throws Exception {
		var jdbcTemplate = mock(JdbcTemplate.class);
		var embeddingModel = mock(EmbeddingModel.class);
		ArgumentCaptor<RowMapper<Document>> rowMapperCaptor = ArgumentCaptor.forClass(RowMapper.class);
		when(jdbcTemplate.query(anyString(), rowMapperCaptor.capture(), any(), any(), any(), any()))
			.thenReturn(List.of());

		var store = PgVectorStore.builder(jdbcTemplate, embeddingModel).build();
		store.doSimilaritySearch(SearchRequest.builder().query("hello").topK(5).similarityThresholdAll().build());

		var pgMetadata = new PGobject();
		pgMetadata.setType("json");
		pgMetadata.setValue("{\"author\": \"jane\"}");

		var resultSet = mock(ResultSet.class);
		when(resultSet.getString("id")).thenReturn("doc-1");
		when(resultSet.getString("content")).thenReturn("hello world");
		when(resultSet.getObject("metadata", PGobject.class)).thenReturn(pgMetadata);
		when(resultSet.getFloat("distance")).thenReturn(0.42f);

		Document document = rowMapperCaptor.getValue().mapRow(resultSet, 0);

		assertThat(document.getMetadata()).containsEntry(DocumentMetadata.DISTANCE.value(), 0.42f);
	}

	@ParameterizedTest(name = "initializeSchema={0}")
	@ValueSource(booleans = { false, true })
	void schemaValidationWithoutConfiguredDimensionsAcceptsTheExistingTable(boolean initializeSchema) {
		var jdbcTemplate = mock(JdbcTemplate.class);
		var embeddingModel = mock(EmbeddingModel.class);
		mockExistingVectorTable(jdbcTemplate, 1536);
		var store = PgVectorStore.builder(jdbcTemplate, embeddingModel)
			.initializeSchema(initializeSchema)
			.vectorTableValidationsEnabled(true)
			.build();

		// No size was configured, so the size of the existing column is not checked
		assertThatNoException().isThrownBy(store::afterPropertiesSet);
		verify(embeddingModel, never()).dimensions();
	}

	@Test
	void schemaValidationRejectsConfiguredDimensionsThatDoNotMatchTheTable() {
		var jdbcTemplate = mock(JdbcTemplate.class);
		var embeddingModel = mock(EmbeddingModel.class);
		mockExistingVectorTable(jdbcTemplate, 1536);
		var store = PgVectorStore.builder(jdbcTemplate, embeddingModel)
			.dimensions(768)
			.vectorTableValidationsEnabled(true)
			.build();

		assertThatIllegalStateException().isThrownBy(store::afterPropertiesSet)
			.withMessageContaining("Actual vector dimensions is 1536, required vector dimensions is 768");
	}

	private static void mockExistingVectorTable(JdbcTemplate jdbcTemplate, int dimensions) {
		when(jdbcTemplate.queryForObject(contains("information_schema.tables"), eq(Integer.class), any(), any()))
			.thenReturn(1);
		when(jdbcTemplate.queryForList(contains("information_schema.columns"), any(Object[].class)))
			.thenReturn(List.of(Map.of("column_name", "id"), Map.of("column_name", "content"),
					Map.of("column_name", "metadata"), Map.of("column_name", "embedding")));
		when(jdbcTemplate.queryForObject(contains("atttypmod"), eq(Integer.class), any(), any(), any()))
			.thenReturn(dimensions);
	}

}
