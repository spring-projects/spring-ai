/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.testcontainers.service.connection.qdrant;

import org.testcontainers.utility.DockerImageName;

/**
 * @author Thomas Vitale
 */
public final class QdrantImage {

	public static final DockerImageName DEFAULT_IMAGE = DockerImageName.parse("qdrant/qdrant:v1.18.0");

	private QdrantImage() {

	}

}
