/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.gemfire;

import org.junit.jupiter.api.Disabled;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.transformers.TransformersEmbeddingModel;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * @author Jason Huynh
 */
@Disabled
public class GemFireWithBasicAuthenticationVectorStoreIT extends GemFireVectorStoreAuthenticationBaseIT {

	@Override
	Class getTestApplicationClass() {
		return TestApplication.class;
	}

	@SpringBootConfiguration
	@EnableAutoConfiguration
	public static class TestApplication {

		@Bean
		public GemFireVectorStore vectorStore(EmbeddingModel embeddingModel) {
			return GemFireVectorStore.builder(embeddingModel)
				.host("localhost")
				.port(HTTP_SERVICE_PORT)
				.username("cluster,data")
				.password("cluster,data")
				.indexName(INDEX_NAME)
				.fields(new String[] { "year", "country", "activationDate" })
				.initializeSchema(true)
				.build();
		}

		@Bean
		public EmbeddingModel embeddingModel() {
			return new TransformersEmbeddingModel();
		}

	}

}
