/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.memory.repository.jdbc;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.jdbc.Sql;

/**
 * Integration tests for {@link JdbcChatMemoryRepository} with Sqlite.
 *
 * @author guan xu
 */
@SpringBootTest
@TestPropertySource(properties = { "spring.datasource.url=jdbc:sqlite::memory:",
		"spring.datasource.driver-class-name=org.sqlite.JDBC",
		"spring.ai.chat.memory.repository.jdbc.initialize-schema=always" })
@Sql(scripts = "classpath:org/springframework/ai/chat/memory/repository/jdbc/schema-sqlite.sql")
class JdbcChatMemoryRepositorySqliteIT extends AbstractJdbcChatMemoryRepositoryIT {

}
