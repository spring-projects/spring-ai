/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.oracle;

import org.testcontainers.utility.DockerImageName;

/**
 * @author Thomas Vitale
 */
public final class OracleImage {

	public static final DockerImageName DEFAULT_IMAGE = DockerImageName.parse("gvenzl/oracle-free:23-slim");

	private OracleImage() {

	}

}
