/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.observation.autoconfigure;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for vector store observations.
 *
 * @author Christian Tzolov
 * @since 1.0.0
 */
@ConfigurationProperties(VectorStoreObservationProperties.CONFIG_PREFIX)
public class VectorStoreObservationProperties {

	public static final String CONFIG_PREFIX = "spring.ai.vectorstore.observations";

	/**
	 * Whether to log the search response content in the observations.
	 */
	private boolean logQueryResponse = false;

	public boolean isLogQueryResponse() {
		return this.logQueryResponse;
	}

	public void setLogQueryResponse(boolean logQueryResponse) {
		this.logQueryResponse = logQueryResponse;
	}

}
