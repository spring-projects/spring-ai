/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.opensearch.autoconfigure;

import org.jspecify.annotations.Nullable;

import org.springframework.boot.autoconfigure.service.connection.ConnectionDetails;

public interface AwsOpenSearchConnectionDetails extends ConnectionDetails {

	@Nullable String getRegion();

	@Nullable String getAccessKey();

	@Nullable String getSecretKey();

	@Nullable String getHost(@Nullable String domainName);

}
