/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.memory.repository.jdbc;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.jdbc.Sql;

/**
 * Integration tests for {@link JdbcChatMemoryRepository} with MariaDB.
 *
 * @author Jonathan Leijendekker
 * @author Thomas Vitale
 * @author Mark Pollack
 * @author Yanming Zhou
 */
@SpringBootTest
@TestPropertySource(properties = "spring.datasource.url=jdbc:tc:mariadb:10.3.39:///")
@Sql(scripts = "classpath:org/springframework/ai/chat/memory/repository/jdbc/schema-mariadb.sql")
class JdbcChatMemoryRepositoryMariaDbIT extends AbstractJdbcChatMemoryRepositoryIT {

}
