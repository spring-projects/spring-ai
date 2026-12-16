/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.docker.compose.service.connection.milvus;

import org.junit.jupiter.api.Test;
import org.testcontainers.utility.DockerImageName;

import org.springframework.ai.vectorstore.milvus.autoconfigure.MilvusServiceClientConnectionDetails;
import org.springframework.boot.docker.compose.service.connection.test.AbstractDockerComposeIT;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author Eddú Meléndez
 */
class MilvusDockerComposeConnectionDetailsFactoryIT extends AbstractDockerComposeIT {

	MilvusDockerComposeConnectionDetailsFactoryIT() {
		super("milvus-compose.yaml", DockerImageName.parse("milvusdb/milvus"));
	}

	@Test
	void runCreatesConnectionDetails() {
		MilvusServiceClientConnectionDetails connectionDetails = run(MilvusServiceClientConnectionDetails.class);
		assertThat(connectionDetails.getHost()).isNotNull();
		assertThat(connectionDetails.getPort()).isGreaterThan(0);
	}

}
