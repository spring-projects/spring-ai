/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.pgvector;

import org.testcontainers.utility.DockerImageName;

/**
 * @author Thomas Vitale
 */
public final class PgVectorImage {

	public static final DockerImageName DEFAULT_IMAGE = DockerImageName.parse("pgvector/pgvector:pg17");

	private PgVectorImage() {

	}

}
