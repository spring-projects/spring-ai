/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.docker.compose.service.connection.chroma;

import org.junit.jupiter.api.Test;
import org.testcontainers.utility.DockerImageName;

import org.springframework.ai.vectorstore.chroma.autoconfigure.ChromaConnectionDetails;
import org.springframework.boot.docker.compose.service.connection.test.AbstractDockerComposeIT;

import static org.assertj.core.api.Assertions.assertThat;

class ChromaWithTokenDockerComposeConnectionDetailsFactoryIT extends AbstractDockerComposeIT {

	ChromaWithTokenDockerComposeConnectionDetailsFactoryIT() {
		super("chroma-with-token-compose.yaml", DockerImageName.parse("chromadb/chroma"));
	}

	@Test
	void runCreatesConnectionDetails() {
		ChromaConnectionDetails connectionDetails = run(ChromaConnectionDetails.class);
		assertThat(connectionDetails.getHost()).isNotNull();
		assertThat(connectionDetails.getPort()).isGreaterThan(0);
		assertThat(connectionDetails.getKeyToken()).isEqualTo("secret");
	}

}
