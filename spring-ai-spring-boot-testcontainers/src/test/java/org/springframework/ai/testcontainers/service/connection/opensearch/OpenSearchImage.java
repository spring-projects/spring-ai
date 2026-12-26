/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.testcontainers.service.connection.opensearch;

import org.testcontainers.utility.DockerImageName;

/**
 * @author Thomas Vitale
 */
public final class OpenSearchImage {

	public static final DockerImageName DEFAULT_IMAGE = DockerImageName.parse("opensearchproject/opensearch:2.17.1");

	private OpenSearchImage() {

	}

}
