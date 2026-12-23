/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.couchbase.autoconfigure;

import org.testcontainers.couchbase.BucketDefinition;
import org.testcontainers.utility.DockerImageName;

/**
 * @author Laurent Doguin
 * @since 1.0.0
 */
public final class CouchbaseContainerMetadata {

	public static final String BUCKET_NAME = "example";

	public static final String USERNAME = "Administrator";

	public static final String PASSWORD = "password";

	public static final BucketDefinition bucketDefinition = new BucketDefinition(BUCKET_NAME);

	public static final DockerImageName COUCHBASE_IMAGE_ENTERPRISE = DockerImageName.parse("couchbase:enterprise")
		.asCompatibleSubstituteFor("couchbase/server")
		.withTag("enterprise-7.6.5");

	private CouchbaseContainerMetadata() {
		// Avoids instantiation
	}

}
