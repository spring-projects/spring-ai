/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.testcontainers.service.connection.typesense;

import org.testcontainers.utility.DockerImageName;

/**
 * @author Thomas Vitale
 */
public final class TypesenseImage {

	public static final DockerImageName DEFAULT_IMAGE = DockerImageName.parse("typesense/typesense:27.1");

	private TypesenseImage() {

	}

}
