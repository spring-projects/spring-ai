/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.elasticsearch;

import org.testcontainers.utility.DockerImageName;

/**
 * @author Thomas Vitale
 */
public final class ElasticsearchImage {

	public static final DockerImageName DEFAULT_IMAGE = DockerImageName.parse("elasticsearch:9.2.0");

	private ElasticsearchImage() {

	}

}
