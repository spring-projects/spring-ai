/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.gemfire.autoconfigure;

import org.jspecify.annotations.Nullable;

import org.springframework.boot.autoconfigure.service.connection.ConnectionDetails;

/**
 * Connection details for a GemFire service.
 *
 * @author Geet Rawat
 */
public interface GemFireConnectionDetails extends ConnectionDetails {

	String getHost();

	int getPort();

	default @Nullable String getUsername() {
		return null;
	}

	default @Nullable String getPassword() {
		return null;
	}

	default @Nullable String getToken() {
		return null;
	}

}
