/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.testcontainers.service.connection.ollama;

import org.testcontainers.utility.DockerImageName;

/**
 * @author Thomas Vitale
 */
public final class OllamaImage {

	public static final DockerImageName DEFAULT_IMAGE = DockerImageName.parse("ollama/ollama:0.40.9");

	private OllamaImage() {

	}

}
