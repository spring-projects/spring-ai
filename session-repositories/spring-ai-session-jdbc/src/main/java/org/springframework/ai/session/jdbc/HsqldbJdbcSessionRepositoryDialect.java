/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.session.jdbc;

/**
 * The dialect of HSQLDB.
 * <p>
 * The upsert is a standard {@code MERGE ... USING}, so that an update leaves
 * {@code created_at} alone as the other dialects do. HSQLDB needs a type for each
 * parameter of the {@code VALUES} row, so the parameters are cast. The id is cast to the
 * type of its column: HSQLDB rejects a longer id rather than cutting it, and the
 * comparison stays one of character strings when the database maps {@code LONGVARCHAR} to
 * a LOB ({@code sql.longvar_is_lob=true}). A failed statement does not abort the
 * enclosing transaction on HSQLDB, so the insert-if-absent is the default plain
 * {@code INSERT}, and the default {@code LIMIT} serves as the row limit.
 * <p>
 * By default HSQLDB ignores trailing spaces when it compares strings
 * ({@code sql.pad_space}), so two ids that differ only by trailing spaces are the same
 * id.
 *
 * @author Durga Dasepalli
 * @author Christian Tzolov
 * @since 2.1.1
 */
public class HsqldbJdbcSessionRepositoryDialect implements JdbcSessionRepositoryDialect {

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
