/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.chat.memory.repository.jdbc.autoconfigure;

import javax.sql.DataSource;

import org.springframework.boot.jdbc.init.PropertiesBasedDataSourceScriptDatabaseInitializer;

/**
 * Performs database initialization for the JDBC Chat Memory Repository.
 *
 * @author Mark Pollack
 * @author Yanming Zhou
 * @since 1.0.0
 * @deprecated since 2.1.0, for removal in 3.0.0, in favor of
 * {@code JdbcSessionRepositorySchemaInitializer} in
 * {@code spring-ai-autoconfigure-model-session-jdbc}
 */
@Deprecated(since = "2.1.0", forRemoval = true)
@SuppressWarnings("removal")
class JdbcChatMemoryRepositorySchemaInitializer
		extends PropertiesBasedDataSourceScriptDatabaseInitializer<JdbcChatMemoryRepositoryProperties> {

	JdbcChatMemoryRepositorySchemaInitializer(DataSource dataSource, JdbcChatMemoryRepositoryProperties properties) {
		super(dataSource, properties);
	}

}
