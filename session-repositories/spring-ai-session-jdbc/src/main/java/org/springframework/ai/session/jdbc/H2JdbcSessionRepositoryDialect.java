/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.session.jdbc;

/**
 * The dialect of H2. The upsert is a standard {@code MERGE ... USING}, so that an update
 * leaves {@code created_at} alone as the other dialects do; H2's shorter {@code MERGE ...
 * KEY} would overwrite every column.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
public class H2JdbcSessionRepositoryDialect implements JdbcSessionRepositoryDialect {

	@Override
	public String getUpsertSessionSql() {
		return """
				MERGE INTO AI_SESSION t
				USING (VALUES (CAST(? AS VARCHAR(255)), CAST(? AS TIMESTAMP), CAST(? AS TIMESTAMP),
						CAST(? AS LONGVARCHAR)))
					AS s (id, created_at, expires_at, metadata)
				ON t.id = s.id
				WHEN MATCHED THEN UPDATE
					SET expires_at = s.expires_at, metadata = s.metadata
				WHEN NOT MATCHED THEN INSERT (id, created_at, expires_at, metadata)
					VALUES (s.id, s.created_at, s.expires_at, s.metadata)
				""";
	}

}
