/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.session.jdbc.autoconfigure;

import java.util.LinkedHashSet;
import java.util.Set;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.init.DatabaseInitializationProperties;

/**
 * The properties of the JDBC session repository, under {@code
 * spring.ai.session.repository.jdbc}: Spring Boot's schema initialization settings and
 * the indexed attributes.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
@ConfigurationProperties(JdbcSessionRepositoryProperties.CONFIG_PREFIX)
public class JdbcSessionRepositoryProperties extends DatabaseInitializationProperties {

	public static final String CONFIG_PREFIX = "spring.ai.session.repository.jdbc";

	private static final String DEFAULT_SCHEMA_LOCATION = "classpath:org/springframework/ai/session/jdbc/schema-@@platform@@.sql";

	/**
	 * The metadata keys indexed in {@code AI_SESSION_INDEX} besides the principal name,
	 * so that {@code findByMetadata} answers for them.
	 */
	private Set<String> indexedAttributes = new LinkedHashSet<>();

	public Set<String> getIndexedAttributes() {
		return this.indexedAttributes;
	}

	public void setIndexedAttributes(Set<String> indexedAttributes) {
		this.indexedAttributes = indexedAttributes;
	}

	@Override
	public String getDefaultSchemaLocation() {
		return DEFAULT_SCHEMA_LOCATION;
	}

}
