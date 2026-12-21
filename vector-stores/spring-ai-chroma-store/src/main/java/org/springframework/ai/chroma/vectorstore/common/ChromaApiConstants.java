/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chroma.vectorstore.common;

/**
 * Common value constants for Chroma api.
 *
 * @author Jonghoon Park
 */
public final class ChromaApiConstants {

	public static final String DEFAULT_BASE_URL = "http://localhost:8000";

	public static final String DEFAULT_TENANT_NAME = "SpringAiTenant";

	public static final String DEFAULT_DATABASE_NAME = "SpringAiDatabase";

	public static final String DEFAULT_COLLECTION_NAME = "SpringAiCollection";

	private ChromaApiConstants() {
		// prevents instantiation.
	}

}
