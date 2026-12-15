/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model;

import org.springframework.util.Assert;

/**
 * A simple implementation of {@link ApiKey} that holds an immutable API key value. This
 * implementation is suitable for cases where the API key is static and does not need to
 * be refreshed or rotated.
 *
 * @author Adib Saikali
 * @author Christian Tzolov
 * @since 1.0.0
 */
public record SimpleApiKey(String value) implements ApiKey {

	/**
	 * Create a new SimpleApiKey.
	 * @param value the API key value, must not be null
	 * @throws IllegalArgumentException if value is null
	 */
	public SimpleApiKey(String value) {
		Assert.notNull(value, "API key value must not be null");
		this.value = value;
	}

	@Override
	public String getValue() {
		return this.value();
	}

	@Override
	public String toString() {
		return "SimpleApiKey{value='***'}";
	}
}
