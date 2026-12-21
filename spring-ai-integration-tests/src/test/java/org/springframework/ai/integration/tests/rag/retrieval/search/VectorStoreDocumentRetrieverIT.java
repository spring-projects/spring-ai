/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.integration.tests.rag.retrieval.search;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.ai.document.Document;
import org.springframework.ai.integration.tests.TestApplication;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.retrieval.search.DocumentRetriever;
import org.springframework.ai.rag.retrieval.search.VectorStoreDocumentRetriever;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.ai.vectorstore.filter.Filter.ExpressionType.EQ;

/**
 * Integration tests for {@link VectorStoreDocumentRetriever}.
 *
 * @author Thomas Vitale
 */
@SpringBootTest(classes = TestApplication.class)
@EnabledIfEnvironmentVariable(named = "OPENAI_API_KEY", matches = ".+")
class VectorStoreDocumentRetrieverIT {

	// @formatter:off
	private static final Map<String, Document> documents = Map.of(
			"1", new Document(
					"Anacletus was a majestic snowy owl with unusually bright golden eyes and distinctive black speckles across his wings.",
					Map.of("location", "Whispering Woods")),
			"2", new Document(
					"Anacletus made his home in an ancient hollow oak tree deep within the Whispering Woods, where local villagers often heard his haunting calls at midnight.",
					Map.of("location", "Whispering Woods")),
			"3", new Document(
					"Despite being a nocturnal hunter like other owls, Anacletus had developed a peculiar habit of collecting shiny objects, especially lost coins and jewelry that glinted in the moonlight.",
					Map.of()),
			"4", new Document(
					"Birba was a plump Siamese cat with mismatched eyes - one blue and one green - who spent her days lounging on velvet cushions and judging everyone with a perpetual look of disdain.",
					Map.of("location", "Alfea")));
	// @formatter:on

	@Autowired
	PgVectorStore pgVectorStore;

	@BeforeEach
	void setUp() {
		this.pgVectorStore.add(List.copyOf(documents.values()));
	}

	@AfterEach
	void tearDown() {
		this.pgVectorStore.delete(documents.values().stream().map(Document::getId).toList());
	}

	@Test
	void withBuildFilter() {
		DocumentRetriever documentRetriever = VectorStoreDocumentRetriever.builder()
			.vectorStore(this.pgVectorStore)
			.similarityThreshold(0.50)
			.topK(3)
			.filterExpression(
					new Filter.Expression(EQ, new Filter.Key("location"), new Filter.Value("Whispering Woods")))
			.build();

		List<Document> retrievedDocuments = documentRetriever.retrieve(new Query("Who is Anacletus?"));

		assertThat(retrievedDocuments).hasSize(2);
		assertThat(retrievedDocuments).anyMatch(document -> document.getId().equals(documents.get("1").getId()));
		assertThat(retrievedDocuments).anyMatch(document -> document.getId().equals(documents.get("2").getId()));

		retrievedDocuments = documentRetriever.retrieve(new Query("Who is Birba?"));
		assertThat(retrievedDocuments).noneMatch(document -> document.getId().equals(documents.get("4").getId()));
	}

	@Test
	void withNoBuildFilter() {
		DocumentRetriever documentRetriever = VectorStoreDocumentRetriever.builder()
			.vectorStore(this.pgVectorStore)
			.similarityThreshold(0.50)
			.topK(3)
			.build();

		List<Document> retrievedDocuments = documentRetriever.retrieve(new Query("Who is Anacletus?"));

		assertThat(retrievedDocuments).hasSize(3);
		assertThat(retrievedDocuments).anyMatch(document -> document.getId().equals(documents.get("1").getId()));
		assertThat(retrievedDocuments).anyMatch(document -> document.getId().equals(documents.get("2").getId()));
		assertThat(retrievedDocuments).anyMatch(document -> document.getId().equals(documents.get("3").getId()));
	}

	@Test
	void withRequestFilter() {
		DocumentRetriever documentRetriever = VectorStoreDocumentRetriever.builder()
			.vectorStore(this.pgVectorStore)
			.similarityThreshold(0.50)
			.topK(3)
			.build();

		Query query = Query.builder()
			.text("Who is Anacletus?")
			.context(Map.of(VectorStoreDocumentRetriever.FILTER_EXPRESSION, "location == 'Whispering Woods'"))
			.build();
		List<Document> retrievedDocuments = documentRetriever.retrieve(query);

		assertThat(retrievedDocuments).hasSize(2);
		assertThat(retrievedDocuments).anyMatch(document -> document.getId().equals(documents.get("1").getId()));
		assertThat(retrievedDocuments).anyMatch(document -> document.getId().equals(documents.get("2").getId()));

		// No request filter expression applied, so full access to all documents.
		retrievedDocuments = documentRetriever.retrieve(new Query("Who is Birba?"));
		assertThat(retrievedDocuments).anyMatch(document -> document.getId().equals(documents.get("4").getId()));
	}

}
