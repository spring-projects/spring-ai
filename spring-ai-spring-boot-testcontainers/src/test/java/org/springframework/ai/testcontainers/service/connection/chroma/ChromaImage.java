/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.testcontainers.service.connection.chroma;

import org.testcontainers.utility.DockerImageName;

/**
 * @author Thomas Vitale
 */
public final class ChromaImage {

	public static final DockerImageName DEFAULT_IMAGE = DockerImageName.parse("ghcr.io/chroma-core/chroma:1.0.0");

	private ChromaImage() {

	}

}
