/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.opensearch.autoconfigure;

import java.util.List;

import org.jspecify.annotations.Nullable;

import org.springframework.boot.autoconfigure.service.connection.ConnectionDetails;

public interface OpenSearchConnectionDetails extends ConnectionDetails {

	List<String> getUris();

	@Nullable String getUsername();

	@Nullable String getPassword();

}
