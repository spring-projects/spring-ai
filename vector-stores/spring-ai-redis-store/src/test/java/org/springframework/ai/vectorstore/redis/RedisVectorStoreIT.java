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

package org.springframework.ai.vectorstore.redis;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import com.redis.testcontainers.RedisStackContainer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.containers.wait.strategy.WaitAllStrategy;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import redis.clients.jedis.RedisClient;

import org.springframework.ai.document.Document;
import org.springframework.ai.document.DocumentMetadata;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.test.vectorstore.BaseVectorStoreTests;
import org.springframework.ai.transformers.TransformersEmbeddingModel;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.redis.RedisVectorStore.MetadataField;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.data.redis.autoconfigure.DataRedisAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.DefaultResourceLoader;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author Julien Ruaux
 * @author Eddú Meléndez
 * @author Thomas Vitale
 * @author Soby Chacko
 * @author Yanming Zhou
 * @author Taewoong Kim
 */
@Testcontainers
class RedisVectorStoreIT extends BaseVectorStoreTests {

	@Container
	static RedisStackContainer redisContainer = new RedisStackContainer(
			RedisStackContainer.DEFAULT_IMAGE_NAME.withTag(RedisStackContainer.DEFAULT_TAG))
		.waitingFor(new WaitAllStrategy().withStrategy(Wait.forLogMessage(".*Ready to accept connections.*\\s", 1))
			.withStrategy(Wait.forListeningPort())
			.withStartupTimeout(Duration.ofSeconds(60)));

	// Use host and port explicitly since getRedisURI() might not be consistent
	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(DataRedisAutoConfiguration.class))
		.withUserConfiguration(TestApplication.class)
		.withPropertyValues("spring.data.redis.url=" + redisContainer.getRedisURI())
		.withPropertyValues("spring.data.redis.client-type=jedis");

	List<Document> documents = List.of(
			new Document("1", getText("classpath:/test/data/spring.ai.txt"), Map.of("meta1", "meta1")),
			new Document("2", getText("classpath:/test/data/time.shelter.txt"), Map.of()),
			new Document("3", getText("classpath:/test/data/great.depression.txt"), Map.of("meta2", "meta2")));

	public static String getText(String uri) {
		var resource = new DefaultResourceLoader().getResource(uri);
		try {
			return resource.getContentAsString(StandardCharsets.UTF_8);
		}
		catch (IOException e) {
			throw new RuntimeException(e);
		}
	}

	@BeforeEach
	void cleanDatabase() {
		this.contextRunner.run(context -> context.getBean(RedisVectorStore.class).getJedisClient().flushAll());
	}

	@Override
	protected void executeTest(Consumer<VectorStore> testFunction) {
		this.contextRunner.run(context -> {
			VectorStore vectorStore = context.getBean(VectorStore.class);
			testFunction.accept(vectorStore);
		});
	}

	@Test
	void ensureIndexGetsCreated() {
		this.contextRunner.run(context -> assertThat(context.getBean(RedisVectorStore.class).getJedisClient().ftList())
			.contains(RedisVectorStore.DEFAULT_INDEX_NAME));
	}

	@Test
	void searchResultsAreOrderedByScore() {
		this.contextRunner.run(context -> {
			RedisVectorStore vectorStore = context.getBean(RedisVectorStore.class);
			vectorStore.add(this.documents);

			// The best match is the document added last. Unsorted, Redis tends to return
			// results in insertion order, which would put it at the end.
			String query = "The Great Depression and the economic collapse of the 1930s";

			List<Document> results = vectorStore
				.similaritySearch(SearchRequest.builder().query(query).topK(3).similarityThresholdAll().build());
			assertThat(results).hasSize(3);
			assertThat(results.get(0).getId()).isEqualTo("3");
			assertThat(results).extracting(Document::getScore).isSortedAccordingTo(Comparator.reverseOrder());

			List<Document> rangeResults = vectorStore.searchByRange(query, 0.0);
			assertThat(rangeResults).isNotEmpty();
			assertThat(rangeResults.get(0).getId()).isEqualTo("3");
			assertThat(rangeResults).extracting(Document::getScore).isSortedAccordingTo(Comparator.reverseOrder());
		});
	}

	@Test
	void addAndSearch() {

		this.contextRunner.run(context -> {

			VectorStore vectorStore = context.getBean(VectorStore.class);
			RedisVectorStore redisVectorStore = context.getBean(RedisVectorStore.class);

			vectorStore.add(this.documents);

			List<Document> results = vectorStore
				.similaritySearch(SearchRequest.builder().query("Spring").topK(1).build());

			assertThat(results).hasSize(1);
			Document resultDoc = results.get(0);
			assertThat(resultDoc.getId()).isEqualTo(this.documents.get(0).getId());
			assertThat(resultDoc.getText()).contains(
					"Spring AI provides abstractions that serve as the foundation for developing AI applications.");
			assertThat(resultDoc.getMetadata()).hasSize(3);
			assertThat(resultDoc.getMetadata()).containsKeys("meta1", RedisVectorStore.DISTANCE_FIELD_NAME,
					DocumentMetadata.DISTANCE.value());
			assertThat(redisVectorStore.searchByText("Spring", RedisVectorStore.DEFAULT_CONTENT_FIELD_NAME, 5))
				.extracting(Document::getId)
				.contains("1");
			assertThat(redisVectorStore.searchByRange("Spring", 0.0)).extracting(Document::getId).contains("1");

			// Remove all documents from the store
			vectorStore.delete(this.documents.stream().map(doc -> doc.getId()).toList());

			results = vectorStore.similaritySearch(SearchRequest.builder().query("Spring").topK(1).build());
			assertThat(results).isEmpty();
		});
	}

	@Test
	void searchWithFilters() throws InterruptedException {

		this.contextRunner.run(context -> {
			VectorStore vectorStore = context.getBean(VectorStore.class);

			var bgDocument = new Document("The World is Big and Salvation Lurks Around the Corner",
					Map.of("country", "BG", "year", 2020));
			var nlDocument = new Document("The World is Big and Salvation Lurks Around the Corner",
					Map.of("country", "NL"));
			var bgDocument2 = new Document("The World is Big and Salvation Lurks Around the Corner",
					Map.of("country", "BG", "year", 2023));

			vectorStore.add(List.of(bgDocument, nlDocument, bgDocument2));

			List<Document> results = vectorStore
				.similaritySearch(SearchRequest.builder().query("The World").topK(5).build());
			assertThat(results).hasSize(3);

			results = vectorStore.similaritySearch(SearchRequest.builder()
				.query("The World")
				.topK(5)
				.similarityThresholdAll()
				.filterExpression("country == 'NL'")
				.build());
			assertThat(results).hasSize(1);
			assertThat(results.get(0).getId()).isEqualTo(nlDocument.getId());

			results = vectorStore.similaritySearch(SearchRequest.builder()
				.query("The World")
				.topK(5)
				.similarityThresholdAll()
				.filterExpression("country == 'BG'")
				.build());

			assertThat(results).hasSize(2);
			assertThat(results.get(0).getId()).isIn(bgDocument.getId(), bgDocument2.getId());
			assertThat(results.get(1).getId()).isIn(bgDocument.getId(), bgDocument2.getId());

			results = vectorStore.similaritySearch(SearchRequest.builder()
				.query("The World")
				.topK(5)
				.similarityThresholdAll()
				.filterExpression("country == 'BG' && year == 2020")
				.build());

			assertThat(results).hasSize(1);
			assertThat(results.get(0).getId()).isEqualTo(bgDocument.getId());

			results = vectorStore.similaritySearch(SearchRequest.builder()
				.query("The World")
				.topK(5)
				.similarityThresholdAll()
				.filterExpression("NOT(country == 'BG' && year == 2020)")
				.build());

			assertThat(results).hasSize(2);
			assertThat(results.get(0).getId()).isIn(nlDocument.getId(), bgDocument2.getId());
			assertThat(results.get(1).getId()).isIn(nlDocument.getId(), bgDocument2.getId());

		});
	}

	@Test
	void searchByTextWithTagFilterMatchesValueLiterally() {

		this.contextRunner.run(context -> {
			RedisVectorStore vectorStore = context.getBean(RedisVectorStore.class);

			var usDocument = new Document("1", "Sample seed document", Map.of("country", "US"));
			var usEastDocument = new Document("2", "Sample seed document", Map.of("country", "US-EAST"));
			var bgDocument = new Document("3", "Sample seed document", Map.of("country", "BG"));

			vectorStore.add(List.of(usDocument, usEastDocument, bgDocument));

			assertThat(vectorStore.searchByText("seed", RedisVectorStore.DEFAULT_CONTENT_FIELD_NAME, 10,
					"country == 'US'"))
				.extracting(Document::getId)
				.containsExactly(usDocument.getId());
			assertThat(vectorStore.searchByText("seed", RedisVectorStore.DEFAULT_CONTENT_FIELD_NAME, 10,
					"country == 'US-EAST'"))
				.extracting(Document::getId)
				.containsExactly(usEastDocument.getId());
			assertThat(vectorStore.searchByText("seed", RedisVectorStore.DEFAULT_CONTENT_FIELD_NAME, 10,
					"country == 'US\\-EAST'"))
				.isEmpty();
			assertThat(vectorStore.searchByText("seed", RedisVectorStore.DEFAULT_CONTENT_FIELD_NAME, 10,
					"country == 'US} | @country:{BG'"))
				.isEmpty();
			assertThat(vectorStore.searchByText("seed", RedisVectorStore.DEFAULT_CONTENT_FIELD_NAME, 10,
					"country == 'US\\} | @country:{BG'"))
				.isEmpty();
			assertThat(vectorStore.searchByText("seed", RedisVectorStore.DEFAULT_CONTENT_FIELD_NAME, 10,
					"country == 'US*'"))
				.isEmpty();
			assertThat(vectorStore.searchByText("seed", RedisVectorStore.DEFAULT_CONTENT_FIELD_NAME, 10,
					"country == US == x | @country:{BG}"))
				.isEmpty();
		});
	}

	@Test
	void documentUpdate() {

		this.contextRunner.run(context -> {

			VectorStore vectorStore = context.getBean(VectorStore.class);

			Document document = new Document(UUID.randomUUID().toString(), "Spring AI rocks!!",
					Collections.singletonMap("meta1", "meta1"));

			vectorStore.add(List.of(document));

			List<Document> results = vectorStore
				.similaritySearch(SearchRequest.builder().query("Spring").topK(5).build());

			assertThat(results).hasSize(1);
			Document resultDoc = results.get(0);
			assertThat(resultDoc.getId()).isEqualTo(document.getId());
			assertThat(resultDoc.getText()).isEqualTo("Spring AI rocks!!");
			assertThat(resultDoc.getMetadata()).containsKey("meta1");
			assertThat(resultDoc.getMetadata()).containsKey(RedisVectorStore.DISTANCE_FIELD_NAME);
			assertThat(resultDoc.getMetadata()).containsKey(DocumentMetadata.DISTANCE.value());

			Document sameIdDocument = new Document(document.getId(),
					"The World is Big and Salvation Lurks Around the Corner",
					Collections.singletonMap("meta2", "meta2"));

			vectorStore.add(List.of(sameIdDocument));

			results = vectorStore.similaritySearch(SearchRequest.builder().query("FooBar").topK(5).build());

			assertThat(results).hasSize(1);
			resultDoc = results.get(0);
			assertThat(resultDoc.getId()).isEqualTo(document.getId());
			assertThat(resultDoc.getText()).isEqualTo("The World is Big and Salvation Lurks Around the Corner");
			assertThat(resultDoc.getMetadata()).containsKey("meta2");
			assertThat(resultDoc.getMetadata()).containsKey(RedisVectorStore.DISTANCE_FIELD_NAME);
			assertThat(resultDoc.getMetadata()).containsKey(DocumentMetadata.DISTANCE.value());

			vectorStore.delete(List.of(document.getId()));

		});
	}

	@Test
	void searchWithThreshold() {

		this.contextRunner.run(context -> {

			VectorStore vectorStore = context.getBean(VectorStore.class);

			vectorStore.add(this.documents);

			List<Document> fullResult = vectorStore
				.similaritySearch(SearchRequest.builder().query("Spring").topK(5).similarityThresholdAll().build());

			List<Double> scores = fullResult.stream().map(Document::getScore).toList();

			assertThat(scores).hasSize(3);

			double similarityThreshold = (scores.get(0) + scores.get(1)) / 2;

			List<Document> results = vectorStore.similaritySearch(
					SearchRequest.builder().query("Spring").topK(5).similarityThreshold(similarityThreshold).build());

			assertThat(results).hasSize(1);
			Document resultDoc = results.get(0);
			assertThat(resultDoc.getId()).isEqualTo(this.documents.get(0).getId());
			assertThat(resultDoc.getText()).contains(
					"Spring AI provides abstractions that serve as the foundation for developing AI applications.");
			assertThat(resultDoc.getMetadata()).containsKeys("meta1", RedisVectorStore.DISTANCE_FIELD_NAME,
					DocumentMetadata.DISTANCE.value());
			assertThat(resultDoc.getScore()).isGreaterThanOrEqualTo(similarityThreshold);
		});
	}

	@Test
	void deleteWithComplexFilterExpression() {
		this.contextRunner.run(context -> {
			VectorStore vectorStore = context.getBean(VectorStore.class);

			var doc1 = new Document("Content 1", Map.of("type", "A", "priority", 1));
			var doc2 = new Document("Content 2", Map.of("type", "A", "priority", 2));
			var doc3 = new Document("Content 3", Map.of("type", "B", "priority", 1));

			vectorStore.add(List.of(doc1, doc2, doc3));

			// Complex filter expression: (type == 'A' AND priority > 1)
			Filter.Expression priorityFilter = new Filter.Expression(Filter.ExpressionType.GT,
					new Filter.Key("priority"), new Filter.Value(1));
			Filter.Expression typeFilter = new Filter.Expression(Filter.ExpressionType.EQ, new Filter.Key("type"),
					new Filter.Value("A"));
			Filter.Expression complexFilter = new Filter.Expression(Filter.ExpressionType.AND, typeFilter,
					priorityFilter);

			vectorStore.delete(complexFilter);

			var results = vectorStore
				.similaritySearch(SearchRequest.builder().query("Content").topK(5).similarityThresholdAll().build());

			assertThat(results).hasSize(2);
			assertThat(results.stream().map(doc -> doc.getMetadata().get("type")).collect(Collectors.toList()))
				.containsExactlyInAnyOrder("A", "B");
			assertThat(results.stream()
				.map(doc -> Integer.parseInt(doc.getMetadata().get("priority").toString()))
				.collect(Collectors.toList())).containsExactlyInAnyOrder(1, 1);
		});
	}

	@Test
	void deleteByFilterShouldDeleteAll() {
		this.contextRunner.run(context -> {
			VectorStore vectorStore = context.getBean(VectorStore.class);

			int docCount = 1500;
			List<Document> docs = java.util.stream.IntStream.range(0, docCount)
				.mapToObj(i -> new Document("Content " + i, Map.of("type", "test", "priority", i)))
				.toList();

			vectorStore.add(docs);

			Filter.Expression typeFilter = new Filter.Expression(Filter.ExpressionType.EQ, new Filter.Key("type"),
					new Filter.Value("test"));
			vectorStore.delete(typeFilter);

			var results = vectorStore
				.similaritySearch(SearchRequest.builder().query("Content").topK(100).similarityThresholdAll().build());

			assertThat(results.stream().filter(d -> "test".equals(d.getMetadata().get("type")))).isEmpty();
		});
	}

	@Test
	void getNativeClientTest() {
		this.contextRunner.run(context -> {
			RedisVectorStore vectorStore = context.getBean(RedisVectorStore.class);
			Optional<RedisClient> nativeClient = vectorStore.getNativeClient();
			assertThat(nativeClient).isPresent();
		});
	}

	@SpringBootConfiguration
	public static class TestApplication {

		@Bean
		public RedisVectorStore vectorStore(EmbeddingModel embeddingModel) {
			// Create RedisClient directly with container properties for more reliable
			// connection
			return RedisVectorStore
				.builder(RedisClient.builder()
					.hostAndPort(redisContainer.getHost(), redisContainer.getFirstMappedPort())
					.build(), embeddingModel)
				.metadataFields(MetadataField.tag("meta1"), MetadataField.tag("meta2"), MetadataField.tag("country"),
						MetadataField.numeric("year"), MetadataField.numeric("priority"), MetadataField.tag("type"))
				.initializeSchema(true)
				.build();
		}

		@Bean
		public EmbeddingModel embeddingModel() {
			return new TransformersEmbeddingModel();
		}

	}

}
