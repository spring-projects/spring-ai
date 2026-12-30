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

package org.springframework.ai.vectorstore.opensearch;

import java.util.List;
import java.util.Map;

import org.apache.hc.core5.http.HttpHost;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.transport.httpclient5.ApacheHttpClient5TransportBuilder;
import org.opensearch.testcontainers.OpenSearchContainer;

import org.springframework.ai.document.Document;
import org.springframework.ai.test.vectorstore.FixedDimensionEmbeddingModel;
import org.springframework.ai.vectorstore.EmbeddedDocument;

import static org.assertj.core.api.Assertions.assertThat;

class OpenSearchCosineSimilarityIT {

	@ParameterizedTest
	@ValueSource(strings = { "2.18.0", "2.19.0" })
	void exactCosineSearchUsesTheSameScoreRangeAcrossIndexVersions(String version) throws Exception {
		try (var container = new OpenSearchContainer<>(OpenSearchImage.DEFAULT_IMAGE.withTag(version))) {
			container.start();
			try (var transport = ApacheHttpClient5TransportBuilder
				.builder(HttpHost.create(container.getHttpHostAddress()))
				.build()) {
				var client = new OpenSearchClient(transport);
				var store = OpenSearchVectorStore.builder(client, new FixedDimensionEmbeddingModel(2))
					.initializeSchema(true)
					.build();
				store.afterPropertiesSet();
				float[] query = { 1, 0 };
				store.upsert(List.of(new EmbeddedDocument(new Document("a", "same", Map.of()), query),
						new EmbeddedDocument(new Document("b", "orthogonal", Map.of()), new float[] { 0, 1 })));
				client.indices().refresh(r -> r.index(OpenSearchVectorStore.DEFAULT_INDEX_NAME));

				assertThat(store.similaritySearch(query, 2, 0.0, null)).extracting(Document::getScore)
					.containsExactly(1.0, 0.5);
				assertThat(store.similaritySearch(query, 2, 0.8, null)).extracting(Document::getId)
					.containsExactly("a");
			}
		}
	}

}
