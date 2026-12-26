/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chroma.vectorstore;

import java.util.Map;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.ai.vectorstore.filter.Filter.Expression;
import org.springframework.ai.vectorstore.filter.FilterExpressionTextParser;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * metadata keys must JSON-escape when building Chroma {@code where} JSON (same
 * serialization as
 * {@link org.springframework.ai.chroma.vectorstore.ChromaFilterExpressionConverter} /
 * Pinecone converter). Ensures {@link ChromaApi#where(String)} parses a single top-level
 * property.
 */
class ChromaFilterExpressionConverterWhereJsonTests {

	private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

	@Test
	void quotedKeyWithEmbeddedJsonSyntaxParsesAsSingleWhereProperty() throws Exception {
		Expression expression = new FilterExpressionTextParser().parse("'x\" : { \"$or\": [ {} ] }, \"y' == 'ignored'");
		String whereClause = new ChromaFilterExpressionConverter().convertExpression(expression);

		ChromaApi chromaApi = ChromaApi.builder().baseUrl("http://localhost").jsonMapper(JSON_MAPPER).build();
		Map<String, Object> where = chromaApi.where(whereClause);

		assertThat(where).hasSize(1);
		assertThat(where).containsKey("x\" : { \"$or\": [ {} ] }, \"y");
		@SuppressWarnings("unchecked")
		Map<String, Object> inner = (Map<String, Object>) where.get("x\" : { \"$or\": [ {} ] }, \"y");
		assertThat(inner).containsEntry("$eq", "ignored");
	}

}
