/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.session.jdbc;

/**
 * The dialect of MySQL and MariaDB.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
public class MysqlJdbcSessionRepositoryDialect implements JdbcSessionRepositoryDialect {

	@Override
	public String getUpsertSessionSql() {
		return """
				INSERT INTO AI_SESSION (id, created_at, expires_at, metadata)
				VALUES (?, ?, ?, ?)
				ON DUPLICATE KEY UPDATE
					expires_at        = VALUES(expires_at),
					metadata          = VALUES(metadata)
				""";
	}

}
