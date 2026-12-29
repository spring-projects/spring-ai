/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.opensearch.autoconfigure;

import java.util.Optional;

import org.opensearch.client.opensearch.OpenSearchClient;

import org.springframework.ai.vectorstore.opensearch.OpenSearchVectorStore;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.health.autoconfigure.contributor.ConditionalOnEnabledHealthIndicator;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.context.annotation.Bean;

/**
 * {@link AutoConfiguration Auto-configuration} for the OpenSearch vector store
 * {@link OpenSearchVectorStoreHealthIndicator health indicator}.
 *
 * @author Raja Rao Rontala
 * @since 2.1.2
 */
@AutoConfiguration(after = OpenSearchVectorStoreAutoConfiguration.class)
@ConditionalOnClass({ OpenSearchVectorStore.class, OpenSearchClient.class, HealthIndicator.class })
@ConditionalOnSingleCandidate(OpenSearchVectorStore.class)
@ConditionalOnEnabledHealthIndicator("opensearch")
@EnableConfigurationProperties(OpenSearchVectorStoreProperties.class)
public class OpenSearchVectorStoreHealthAutoConfiguration {

	@Bean
	@ConditionalOnMissingBean(name = "opensearchHealthIndicator")
	public HealthIndicator opensearchHealthIndicator(OpenSearchVectorStore vectorStore,
			OpenSearchVectorStoreProperties properties) {
		// Use the store's own client, as the application may define other
		// OpenSearchClient
		// beans.
		OpenSearchClient client = vectorStore.<OpenSearchClient>getNativeClient().orElseThrow();
		String indexName = Optional.ofNullable(properties.getIndexName())
			.orElse(OpenSearchVectorStore.DEFAULT_INDEX_NAME);
		return new OpenSearchVectorStoreHealthIndicator(client, indexName);
	}

}
