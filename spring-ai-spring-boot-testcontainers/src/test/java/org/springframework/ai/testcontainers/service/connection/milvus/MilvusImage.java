/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.testcontainers.service.connection.milvus;

import org.testcontainers.utility.DockerImageName;

/**
 * @author Thomas Vitale
 */
public final class MilvusImage {

	public static final DockerImageName DEFAULT_IMAGE = DockerImageName.parse("milvusdb/milvus:v2.6.18");

	private MilvusImage() {

	}

}
