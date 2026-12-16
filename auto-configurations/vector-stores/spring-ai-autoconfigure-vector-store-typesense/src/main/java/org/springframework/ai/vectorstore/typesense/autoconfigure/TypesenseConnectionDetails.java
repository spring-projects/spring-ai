/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.typesense.autoconfigure;

import org.jspecify.annotations.Nullable;

import org.springframework.boot.autoconfigure.service.connection.ConnectionDetails;

/**
 * Connection details for a Typesense service client.
 *
 * @author Pablo Sanchidrian Herrera
 */
public interface TypesenseConnectionDetails extends ConnectionDetails {

	String getHost();

	String getProtocol();

	int getPort();

	@Nullable String getApiKey();

}
