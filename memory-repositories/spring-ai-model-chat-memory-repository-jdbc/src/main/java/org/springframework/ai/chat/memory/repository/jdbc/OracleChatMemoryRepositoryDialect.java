/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.memory.repository.jdbc;

/**
 * Dialect for Oracle.
 *
 * @author Xiaotong Fan
 * @author Pablo Silberkasten
 * @author Yanming Zhou
 * @since 1.1.0
 */

public class OracleChatMemoryRepositoryDialect implements JdbcChatMemoryRepositoryDialect {

	@Override
	public String getSelectMessagesSql() {
		return "SELECT content, type, \"TIMESTAMP\" FROM SPRING_AI_CHAT_MEMORY WHERE CONVERSATION_ID = ? ORDER BY SEQUENCE_ID";
	}

	@Override
	public String getInsertMessageSql() {
		return "INSERT INTO SPRING_AI_CHAT_MEMORY (CONVERSATION_ID, CONTENT, TYPE, \"TIMESTAMP\", SEQUENCE_ID) VALUES (?, ?, ?, ?, ?)";
	}

}
