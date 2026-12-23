/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.memory.repository.cassandra;

import org.testcontainers.utility.DockerImageName;

/**
 * @author Thomas Vitale
 */
public final class CassandraImage {

	public static final DockerImageName DEFAULT_IMAGE = DockerImageName.parse("cassandra:5.0");

	private CassandraImage() {

	}

}
