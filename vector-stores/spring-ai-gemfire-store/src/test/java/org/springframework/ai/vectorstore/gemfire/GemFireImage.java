/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.gemfire;

import org.testcontainers.utility.DockerImageName;

/**
 * @author Thomas Vitale
 */
public final class GemFireImage {

	public static final DockerImageName DEFAULT_IMAGE = DockerImageName.parse("gemfire/gemfire-all:10.2-jdk17");

	private GemFireImage() {

	}

}
