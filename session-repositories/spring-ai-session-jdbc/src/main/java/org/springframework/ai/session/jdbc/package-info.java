/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

/**
 * JDBC-backed implementation of {@link org.springframework.ai.session.SessionRepository}.
 *
 * <p>
 * Entry point: {@link org.springframework.ai.session.jdbc.JdbcSessionRepository}.
 *
 * <p>
 * DDL scripts for each supported database are available on the classpath at
 * {@code org/springframework/ai/session/jdbc/schema-{db}.sql} (e.g.
 * {@code schema-postgresql.sql}, {@code schema-h2.sql}, {@code schema-mysql.sql}).
 */
@org.jspecify.annotations.NullMarked
package org.springframework.ai.session.jdbc;
