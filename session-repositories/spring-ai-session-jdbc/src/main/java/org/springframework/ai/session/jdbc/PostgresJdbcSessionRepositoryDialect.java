/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.session.jdbc;

/**
 * The dialect of PostgreSQL.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
public class PostgresJdbcSessionRepositoryDialect implements JdbcSessionRepositoryDialect {

	@Override
	public String getUpsertSessionSql() {
		return """
				INSERT INTO AI_SESSION (id, created_at, expires_at, metadata)
				VALUES (?, ?, ?, ?)
				ON CONFLICT (id) DO UPDATE
					SET expires_at        = EXCLUDED.expires_at,
						metadata          = EXCLUDED.metadata
				""";
	}

	@Override
	public String getInsertSessionIfAbsentSql() {
		// A failed INSERT would abort an enclosing PostgreSQL transaction; ignore the
		// conflict instead and report it through the update count.
		return """
				INSERT INTO AI_SESSION (id, created_at, expires_at, metadata)
				VALUES (?, ?, ?, ?)
				ON CONFLICT (id) DO NOTHING
				""";
	}

	@Override
	public String toMessageContent(String text) {
		// PostgreSQL rejects the NUL character in a text column
		return text.replace('\u0000', '\uFFFD');
	}

}
