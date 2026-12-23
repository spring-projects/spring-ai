/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.qdrant.autoconfigure;

import org.jspecify.annotations.Nullable;

import org.springframework.boot.autoconfigure.service.connection.ConnectionDetails;

/**
 * Connection details for a Qdrant service client.
 *
 * @author Eddú Meléndez
 */
public interface QdrantConnectionDetails extends ConnectionDetails {

	String getHost();

	int getPort();

	@Nullable String getApiKey();

}
