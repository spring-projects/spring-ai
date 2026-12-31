/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.opensearch.autoconfigure;

import org.jspecify.annotations.Nullable;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch._types.HealthStatus;
import org.opensearch.client.opensearch.cluster.HealthRequest;
import org.opensearch.client.opensearch.cluster.HealthResponse;
import org.opensearch.client.opensearch.indices.ExistsRequest;

import org.springframework.boot.health.contributor.AbstractHealthIndicator;
import org.springframework.boot.health.contributor.Health;
import org.springframework.util.Assert;

/**
 * {@link AbstractHealthIndicator Health indicator} for the OpenSearch vector store.
 * <p>
 * Reports {@code UP} when the configured index exists and {@code DOWN} when it is missing
 * or OpenSearch cannot be reached. Cluster health is added as a detail when the cluster
 * exposes it; a {@code red} cluster is reported as {@code OUT_OF_SERVICE}. Amazon
 * OpenSearch Serverless does not support the cluster health API, so a failure there does
 * not affect the reported status.
 *
 * @author Raja Rao Rontala
 * @since 2.1.2
 */
public class OpenSearchVectorStoreHealthIndicator extends AbstractHealthIndicator {

	private final OpenSearchClient openSearchClient;

	private final String indexName;

	public OpenSearchVectorStoreHealthIndicator(OpenSearchClient openSearchClient, String indexName) {
		super("OpenSearch vector store health check failed");
		Assert.notNull(openSearchClient, "OpenSearchClient must not be null");
		Assert.hasText(indexName, "indexName must not be empty");
		this.openSearchClient = openSearchClient;
		this.indexName = indexName;
	}

	@Override
	protected void doHealthCheck(Health.Builder builder) throws Exception {
		builder.withDetail("index", this.indexName);

		boolean indexExists = this.openSearchClient.indices()
			.exists(ExistsRequest.of(e -> e.index(this.indexName)))
			.value();
		if (!indexExists) {
			builder.down().withDetail("reason", "Index does not exist");
			return;
		}

		HealthStatus clusterStatus = clusterStatus(builder);
		if (clusterStatus == HealthStatus.Red) {
			builder.outOfService();
		}
		else {
			builder.up();
		}
	}

	private @Nullable HealthStatus clusterStatus(Health.Builder builder) {
		try {
			HealthResponse response = this.openSearchClient.cluster().health(HealthRequest.of(h -> h));
			builder.withDetail("clusterName", response.clusterName())
				.withDetail("clusterStatus", response.status().jsonValue());
			return response.status();
		}
		catch (Exception ex) {
			// e.g. Amazon OpenSearch Serverless, which has no cluster health API
			return null;
		}
	}

}
