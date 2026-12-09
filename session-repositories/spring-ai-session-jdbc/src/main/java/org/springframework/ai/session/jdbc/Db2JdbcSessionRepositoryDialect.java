/*
 * Copyright 2023-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.springframework.ai.session.jdbc;

/**
 * The dialect of IBM Db2 for Linux, UNIX and Windows (verified on Db2 12.1).
 * <p>
 * The upsert and the insert-if-absent are a {@code MERGE} over a one-row
 * {@code SYSIBM.SYSDUMMY1} source. Db2 cannot infer the type of a parameter in the select
 * list of the source, so every parameter is cast; the id is cast to the length of the
 * {@code id} column, and the metadata to a {@code CLOB} as large as the column. The
 * insert-if-absent is a {@code MERGE} rather than a plain {@code INSERT} so that an
 * existing id is reported by an update count of zero and not by a duplicate-key error.
 * Db2 has no {@code LIMIT}; rows are limited with {@code FETCH FIRST ? ROWS ONLY}, which
 * accepts a parameter. The default keyword predicate works unchanged on the {@code CLOB}
 * column {@code message_content}.
 *
 * @author Spring AI contributors
 * @since 2.1.1
 */
public class Db2JdbcSessionRepositoryDialect implements JdbcSessionRepositoryDialect {

	private static final String MERGE_SESSION = """
			MERGE INTO AI_SESSION t
			USING (SELECT CAST(? AS VARCHAR(255)) AS id, CAST(? AS TIMESTAMP(6)) AS created_at,
					CAST(? AS TIMESTAMP(6)) AS expires_at, CAST(? AS CLOB(1G)) AS metadata
					FROM SYSIBM.SYSDUMMY1) s
			ON t.id = s.id
			""";

	private static final String UPDATE_WHEN_MATCHED = """
			WHEN MATCHED THEN UPDATE
				SET expires_at = s.expires_at, metadata = s.metadata
			""";

	private static final String INSERT_WHEN_NOT_MATCHED = """
			WHEN NOT MATCHED THEN INSERT (id, created_at, expires_at, metadata)
				VALUES (s.id, s.created_at, s.expires_at, s.metadata)
			""";

	@Override
	public String getUpsertSessionSql() {
		return MERGE_SESSION + UPDATE_WHEN_MATCHED + INSERT_WHEN_NOT_MATCHED;
	}

	@Override
	public String getInsertSessionIfAbsentSql() {
		return MERGE_SESSION + INSERT_WHEN_NOT_MATCHED;
	}

	@Override
	public String getLimitClause() {
		return "FETCH FIRST ? ROWS ONLY";
	}

}
