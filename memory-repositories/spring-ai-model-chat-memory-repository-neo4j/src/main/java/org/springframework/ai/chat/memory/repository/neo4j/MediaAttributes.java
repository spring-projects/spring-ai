/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.memory.repository.neo4j;

/**
 * @author Enrico Rampazzo
 * @deprecated since 2.1.0, for removal in 3.0.0, in favor of session memory:
 * {@code org.springframework.ai.session.SessionRepository} in {@code spring-ai-session},
 * with a JDBC store in {@code spring-ai-session-jdbc}. There is no session store for
 * Neo4j yet; one is planned before 3.0.0, when this module is removed.
 */
@Deprecated(since = "2.1.0", forRemoval = true)
@SuppressWarnings("removal")
public enum MediaAttributes implements AttributeGetter {

	ID("id"), MIME_TYPE("mimeType"), DATA("data"), NAME("name"), URL("url"), IDX("idx");

	private final String value;

	MediaAttributes(String value) {
		this.value = value;
	}

	public String getValue() {
		return this.value;
	}

}
