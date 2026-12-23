/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.systemone.api;

import java.time.Duration;

/**
 * Client defaults of the System One API.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
public final class SystemOneApiConstants {

	/** The API root of the hosted System One service. */
	public static final String DEFAULT_BASE_URL = "https://api.typesafe.ai";

	/** The model used when none is configured. */
	public static final String DEFAULT_MODEL = SystemOneModel.LATEST.id();

	/**
	 * Timeout applied to each HTTP operation when the client builds its own transport.
	 */
	public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(10);

	private SystemOneApiConstants() {
	}

}
