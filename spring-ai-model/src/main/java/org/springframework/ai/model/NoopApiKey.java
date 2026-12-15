/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model;

/**
 * This implementation of ApiKey indicates that no API key should be used, e.g. no HTTP
 * headers should be set.
 *
 * @author Paul Bakker
 */
public class NoopApiKey implements ApiKey {

	@Override
	public String getValue() {
		return "";
	}

}
