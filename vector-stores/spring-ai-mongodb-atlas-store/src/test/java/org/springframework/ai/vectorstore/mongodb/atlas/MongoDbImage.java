/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.mongodb.atlas;

import org.testcontainers.utility.DockerImageName;

/**
 * @author Thomas Vitale
 */
public final class MongoDbImage {

	public static final DockerImageName DEFAULT_IMAGE = DockerImageName.parse("mongodb/mongodb-atlas-local:8.0.0");

	private MongoDbImage() {

	}

}
