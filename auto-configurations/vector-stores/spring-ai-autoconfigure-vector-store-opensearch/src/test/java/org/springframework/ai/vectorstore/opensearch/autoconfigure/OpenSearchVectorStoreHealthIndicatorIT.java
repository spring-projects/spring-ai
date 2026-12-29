/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.opensearch.autoconfigure;

import org.junit.jupiter.api.Test;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.testcontainers.OpenSearchContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import software.amazon.awssdk.http.apache.ApacheHttpClient;
import software.amazon.awssdk.regions.Region;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Integration tests for {@link OpenSearchVectorStoreHealthIndicator} against a real
 * OpenSearch instance.
 *
 * @author Raja Rao Rontala
 */
@Testcontainers
class OpenSearchVectorStoreHealthIndicatorIT {

	@Container
	private static final OpenSearchContainer<?> opensearchContainer = new OpenSearchContainer<>(
			DockerImageName.parse("opensearchproject/opensearch:2.13.0"));

	private static final String INDEX = "health-it-index";

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(OpenSearchVectorStoreAutoConfiguration.class,
				OpenSearchVectorStoreHealthAutoConfiguration.class))
		.withClassLoader(new FilteredClassLoader(Region.class, ApacheHttpClient.class))
		.withUserConfiguration(Config.class)
		.withPropertyValues("spring.ai.vectorstore.opensearch.aws.enabled=false",
				OpenSearchVectorStoreProperties.CONFIG_PREFIX + ".uris=" + opensearchContainer.getHttpHostAddress(),
				OpenSearchVectorStoreProperties.CONFIG_PREFIX + ".indexName=" + INDEX,
				OpenSearchVectorStoreProperties.CONFIG_PREFIX + ".mappingJson=" + """
						{
							"properties":{
								"embedding":{
									"type":"knn_vector",
									"dimension":384
								}
							}
						}
						""");

	@Test
	void reportsUpWhenIndexExists() {
		this.contextRunner.withPropertyValues("spring.ai.vectorstore.opensearch.initialize-schema=true")
			.run(context -> {
				Health health = context.getBean("opensearchHealthIndicator", HealthIndicator.class).health();

				assertThat(health.getStatus()).isEqualTo(Status.UP);
				assertThat(health.getDetails()).containsEntry("index", INDEX).containsKey("clusterStatus");
			});
	}

	@Test
	void reportsDownWhenIndexIsMissing() {
		this.contextRunner.run(context -> {
			OpenSearchClient client = context.getBean(OpenSearchClient.class);
			client.indices().delete(d -> d.index(INDEX).ignoreUnavailable(true));

			Health health = context.getBean("opensearchHealthIndicator", HealthIndicator.class).health();

			assertThat(health.getStatus()).isEqualTo(Status.DOWN);
			assertThat(health.getDetails()).containsEntry("reason", "Index does not exist");
		});
	}

	@Test
	void reportsDownWhenOpenSearchIsUnreachable() {
		this.contextRunner
			.withPropertyValues(OpenSearchVectorStoreProperties.CONFIG_PREFIX + ".uris=http://localhost:1")
			.run(context -> {
				Health health = context.getBean("opensearchHealthIndicator", HealthIndicator.class).health();

				assertThat(health.getStatus()).isEqualTo(Status.DOWN);
			});
	}

	@Configuration(proxyBeanMethods = false)
	static class Config {

		@Bean
		EmbeddingModel embeddingModel() {
			EmbeddingModel embeddingModel = mock(EmbeddingModel.class);
			when(embeddingModel.dimensions()).thenReturn(384);
			return embeddingModel;
		}

	}

}
