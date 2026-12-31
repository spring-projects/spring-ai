/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.opensearch.autoconfigure;

import java.io.IOException;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch._types.HealthStatus;
import org.opensearch.client.opensearch.cluster.HealthRequest;
import org.opensearch.client.opensearch.cluster.HealthResponse;
import org.opensearch.client.opensearch.cluster.OpenSearchClusterClient;
import org.opensearch.client.opensearch.indices.ExistsRequest;
import org.opensearch.client.opensearch.indices.OpenSearchIndicesClient;
import org.opensearch.client.transport.endpoints.BooleanResponse;

import org.springframework.ai.vectorstore.opensearch.OpenSearchVectorStore;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Tests for {@link OpenSearchVectorStoreHealthAutoConfiguration} and
 * {@link OpenSearchVectorStoreHealthIndicator}.
 *
 * @author Raja Rao Rontala
 */
class OpenSearchVectorStoreHealthAutoConfigurationTests {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(OpenSearchVectorStoreHealthAutoConfiguration.class))
		.withUserConfiguration(MockBeansConfiguration.class);

	private OpenSearchClient client;

	private OpenSearchIndicesClient indicesClient;

	private OpenSearchClusterClient clusterClient;

	@BeforeEach
	void setUp() {
		this.client = mock(OpenSearchClient.class);
		this.indicesClient = mock(OpenSearchIndicesClient.class);
		this.clusterClient = mock(OpenSearchClusterClient.class);
		when(this.client.indices()).thenReturn(this.indicesClient);
		when(this.client.cluster()).thenReturn(this.clusterClient);
	}

	@Test
	void healthIndicatorRegisteredWhenOpenSearchVectorStorePresent() {
		this.contextRunner.run(context -> assertThat(context).hasSingleBean(OpenSearchVectorStoreHealthIndicator.class)
			.hasBean("opensearchHealthIndicator"));
	}

	@Test
	void reportsUpWhenIndexExistsAndClusterIsGreen() throws IOException {
		indexExists(true);
		clusterStatus(HealthStatus.Green);

		Health health = indicator("my-index").health();

		assertThat(health.getStatus()).isEqualTo(Status.UP);
		assertThat(health.getDetails()).containsEntry("index", "my-index")
			.containsEntry("clusterName", "test-cluster")
			.containsEntry("clusterStatus", "green");
	}

	@Test
	void reportsUpWhenClusterIsYellow() throws IOException {
		indexExists(true);
		clusterStatus(HealthStatus.Yellow);

		assertThat(indicator("my-index").health().getStatus()).isEqualTo(Status.UP);
	}

	@Test
	void reportsOutOfServiceWhenClusterIsRed() throws IOException {
		indexExists(true);
		clusterStatus(HealthStatus.Red);

		assertThat(indicator("my-index").health().getStatus()).isEqualTo(Status.OUT_OF_SERVICE);
	}

	@Test
	void reportsDownWhenIndexIsMissing() throws IOException {
		indexExists(false);

		Health health = indicator("my-index").health();

		assertThat(health.getStatus()).isEqualTo(Status.DOWN);
		assertThat(health.getDetails()).containsEntry("index", "my-index")
			.containsEntry("reason", "Index does not exist");
	}

	@Test
	void reportsDownWhenOpenSearchIsUnreachable() throws IOException {
		when(this.indicesClient.exists(any(ExistsRequest.class))).thenThrow(new IOException("Connection refused"));

		assertThat(indicator("my-index").health().getStatus()).isEqualTo(Status.DOWN);
	}

	@Test
	void reportsUpWhenClusterHealthApiIsUnavailable() throws IOException {
		// Amazon OpenSearch Serverless does not support the cluster health API
		indexExists(true);
		when(this.clusterClient.health(any(HealthRequest.class))).thenThrow(new IOException("Not supported"));

		Health health = indicator("my-index").health();

		assertThat(health.getStatus()).isEqualTo(Status.UP);
		assertThat(health.getDetails()).doesNotContainKey("clusterStatus");
	}

	@Test
	void usesConfiguredIndexName() {
		this.contextRunner.withPropertyValues("spring.ai.vectorstore.opensearch.index-name=custom-index")
			.run(context -> {
				OpenSearchClient contextClient = context.getBean(OpenSearchClient.class);
				OpenSearchIndicesClient contextIndices = mock(OpenSearchIndicesClient.class);
				when(contextClient.indices()).thenReturn(contextIndices);
				when(contextIndices.exists(any(ExistsRequest.class))).thenReturn(new BooleanResponse(false));

				Health health = context.getBean("opensearchHealthIndicator", HealthIndicator.class).health();

				assertThat(health.getDetails()).containsEntry("index", "custom-index");
			});
	}

	@Test
	void usesDefaultIndexNameWhenNotConfigured() {
		this.contextRunner.run(context -> {
			OpenSearchClient contextClient = context.getBean(OpenSearchClient.class);
			OpenSearchIndicesClient contextIndices = mock(OpenSearchIndicesClient.class);
			when(contextClient.indices()).thenReturn(contextIndices);
			when(contextIndices.exists(any(ExistsRequest.class))).thenReturn(new BooleanResponse(false));

			Health health = context.getBean("opensearchHealthIndicator", HealthIndicator.class).health();

			assertThat(health.getDetails()).containsEntry("index", OpenSearchVectorStore.DEFAULT_INDEX_NAME);
		});
	}

	@Test
	void usesVectorStoreClientWhenOtherClientsArePresent() {
		this.contextRunner.withBean("otherClient", OpenSearchClient.class, () -> mock(OpenSearchClient.class))
			.run(context -> {
				assertThat(context).hasNotFailed();
				OpenSearchClient storeClient = context.getBean("openSearchClient", OpenSearchClient.class);
				when(storeClient.indices()).thenReturn(this.indicesClient);
				indexExists(false);

				Health health = context.getBean("opensearchHealthIndicator", HealthIndicator.class).health();

				assertThat(health.getDetails()).containsEntry("reason", "Index does not exist");
			});
	}

	@Test
	void healthIndicatorNotRegisteredWhenDisabled() {
		this.contextRunner.withPropertyValues("management.health.opensearch.enabled=false").run(context -> {
			assertThat(context).doesNotHaveBean(OpenSearchVectorStoreHealthIndicator.class);
			assertThat(context).doesNotHaveBean("opensearchHealthIndicator");
		});
	}

	@Test
	void healthIndicatorNotRegisteredWithoutVectorStore() {
		new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(OpenSearchVectorStoreHealthAutoConfiguration.class))
			.run(context -> assertThat(context).doesNotHaveBean(OpenSearchVectorStoreHealthIndicator.class));
	}

	@Test
	void healthIndicatorNotRegisteredWhenSeveralVectorStoresArePresent() {
		this.contextRunner
			.withBean("otherVectorStore", OpenSearchVectorStore.class, () -> mock(OpenSearchVectorStore.class))
			.run(context -> assertThat(context).hasNotFailed()
				.doesNotHaveBean(OpenSearchVectorStoreHealthIndicator.class));
	}

	@Test
	void healthIndicatorBacksOffWhenCustomBeanProvided() {
		this.contextRunner.withUserConfiguration(CustomHealthIndicatorConfiguration.class).run(context -> {
			assertThat(context).doesNotHaveBean(OpenSearchVectorStoreHealthIndicator.class);
			HealthIndicator indicator = context.getBean("opensearchHealthIndicator", HealthIndicator.class);
			assertThat(indicator.health().getStatus()).isEqualTo(Status.UNKNOWN);
		});
	}

	private OpenSearchVectorStoreHealthIndicator indicator(String indexName) {
		return new OpenSearchVectorStoreHealthIndicator(this.client, indexName);
	}

	private void indexExists(boolean exists) throws IOException {
		when(this.indicesClient.exists(any(ExistsRequest.class))).thenReturn(new BooleanResponse(exists));
	}

	private void clusterStatus(HealthStatus status) throws IOException {
		HealthResponse response = mock(HealthResponse.class);
		when(response.clusterName()).thenReturn("test-cluster");
		when(response.status()).thenReturn(status);
		when(this.clusterClient.health(any(HealthRequest.class))).thenReturn(response);
	}

	@Configuration(proxyBeanMethods = false)
	@EnableConfigurationProperties(OpenSearchVectorStoreProperties.class)
	static class MockBeansConfiguration {

		@Bean
		OpenSearchVectorStore openSearchVectorStore(@Qualifier("openSearchClient") OpenSearchClient openSearchClient) {
			OpenSearchVectorStore vectorStore = mock(OpenSearchVectorStore.class);
			when(vectorStore.<OpenSearchClient>getNativeClient()).thenReturn(Optional.of(openSearchClient));
			return vectorStore;
		}

		@Bean
		OpenSearchClient openSearchClient() {
			return mock(OpenSearchClient.class);
		}

	}

	@Configuration(proxyBeanMethods = false)
	static class CustomHealthIndicatorConfiguration {

		@Bean(name = "opensearchHealthIndicator")
		HealthIndicator opensearchHealthIndicator() {
			return () -> Health.unknown().build();
		}

	}

}
