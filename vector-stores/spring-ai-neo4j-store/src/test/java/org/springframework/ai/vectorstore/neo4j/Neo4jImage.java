/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.neo4j;

import org.testcontainers.utility.DockerImageName;

/**
 * @author Thomas Vitale
 */
public final class Neo4jImage {

	public static final DockerImageName DEFAULT_IMAGE = DockerImageName.parse("neo4j:5.24");

	private Neo4jImage() {

	}

}
