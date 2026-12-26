/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.testcontainers.service.connection.weaviate;

import org.testcontainers.utility.DockerImageName;

/**
 * @author Thomas Vitale
 */
public final class WeaviateImage {

	public static final DockerImageName DEFAULT_IMAGE = DockerImageName.parse("semitechnologies/weaviate:1.31.22");

	private WeaviateImage() {

	}

}
