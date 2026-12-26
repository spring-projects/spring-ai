/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.systemone.api.response;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * An answer whose {@code type} this client version does not model. The raw JSON is
 * preserved so a new primitive of the protocol does not break an existing application:
 * the call still succeeds and the unrecognised answer can be read out of {@link #raw()}.
 *
 * @param typeName the {@code type} value as it arrived, or {@code null} when absent
 * @param raw the whole answer object as parsed JSON
 * @author Christian Tzolov
 * @since 2.1.0
 */
public record UnknownAnswer(@Nullable String typeName, Map<String, Object> raw) implements Answer {

	public UnknownAnswer {
		// Not Map.copyOf: it rejects null values, and an unmodelled answer is exactly the
		// place a JSON null may turn up. Failing here would defeat the fallback.
		raw = raw == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(raw));
	}

	@Override
	public AnswerType type() {
		return AnswerType.UNKNOWN;
	}
}
