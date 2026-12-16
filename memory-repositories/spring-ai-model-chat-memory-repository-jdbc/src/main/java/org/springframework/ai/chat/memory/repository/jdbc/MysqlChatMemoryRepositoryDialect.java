/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.memory.repository.jdbc;

/**
 * MySQL dialect for chat memory repository.
 *
 * @author Mark Pollack
 * @author Yanming Zhou
 * @since 1.0.0
 * @deprecated since 2.1.0, for removal in 3.0.0, in favor of
 * {@code MysqlJdbcSessionRepositoryDialect} in {@code spring-ai-session-jdbc}
 */
@Deprecated(since = "2.1.0", forRemoval = true)
@SuppressWarnings("removal")
public class MysqlChatMemoryRepositoryDialect implements JdbcChatMemoryRepositoryDialect {

	@Override
	public String getSelectMessagesSql() {
		return "SELECT content, type, `timestamp` FROM SPRING_AI_CHAT_MEMORY WHERE conversation_id = ? ORDER BY sequence_id";
	}

	@Override
	public String getInsertMessageSql() {
		return "INSERT INTO SPRING_AI_CHAT_MEMORY (conversation_id, content, type, `timestamp`, sequence_id) VALUES (?, ?, ?, ?, ?)";
	}

}
