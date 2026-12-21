/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.memory.repository.jdbc;

/**
 * HSQLDB-specific SQL dialect for chat memory repository.
 *
 * @deprecated since 2.1.0, for removal in 3.0.0, in favor of
 * {@code JdbcSessionRepository} in {@code spring-ai-session-jdbc}. There is no session
 * dialect for HSQLDB yet; one is planned before 3.0.0, and until then a dialect of your
 * own implements {@code JdbcSessionRepositoryDialect}.
 */
@Deprecated(since = "2.1.0", forRemoval = true)
@SuppressWarnings("removal")
public class HsqldbChatMemoryRepositoryDialect implements JdbcChatMemoryRepositoryDialect {

}
