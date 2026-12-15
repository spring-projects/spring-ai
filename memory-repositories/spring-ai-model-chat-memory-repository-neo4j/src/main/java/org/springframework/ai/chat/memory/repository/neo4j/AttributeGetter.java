/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.memory.repository.neo4j;

import java.util.Map;

import org.springframework.util.Assert;

/**
 * Convenience interface for retrieving named attributes out of result maps.
 *
 * @deprecated since 2.1.0, for removal in 3.0.0, in favor of session memory:
 * {@code org.springframework.ai.session.SessionRepository} in {@code spring-ai-session},
 * with a JDBC store in {@code spring-ai-session-jdbc}. There is no session store for
 * Neo4j yet; one is planned before 3.0.0, when this module is removed.
 */
@Deprecated(since = "2.1.0", forRemoval = true)
interface AttributeGetter {

	/**
	 * Extract and return this required attribute from the provided map, as a String.
	 */
	default String stringFrom(Map<String, Object> map) {
		Object v = map.get(this.getValue());
		Assert.state(v != null, "value for attribute %s was null".formatted(this.getValue()));
		return (String) v;
	}

	/**
	 * Extract and return this required attribute from the provided map, using type
	 * {@code clazz}.
	 */
	default <T> T objectFrom(Map<String, Object> map, Class<T> clazz) {
		Object v = map.get(this.getValue());
		Assert.state(v != null, "value for attribute %s was null".formatted(this.getValue()));
		return clazz.cast(v);
	}

	String getValue();

}
