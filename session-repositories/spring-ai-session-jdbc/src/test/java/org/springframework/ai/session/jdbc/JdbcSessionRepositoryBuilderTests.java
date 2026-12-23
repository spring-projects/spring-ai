/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.session.jdbc;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

/**
 * Tests for {@link JdbcSessionRepository.Builder}.
 *
 * @author Christian Tzolov
 */
class JdbcSessionRepositoryBuilderTests {

	@Test
	void explicitDialectNeverOpensConnection() throws SQLException {
		DataSource dataSource = mock(DataSource.class);
		given(dataSource.getConnection()).willThrow(new SQLException("not now"));

		JdbcSessionRepository repository = JdbcSessionRepository.builder()
			.dataSource(dataSource)
			.dialect(new PostgresJdbcSessionRepositoryDialect())
			.build();

		assertThat(repository).isNotNull();
		then(dataSource).should(never()).getConnection();
	}

	@Test
	void dataSourceComesFromJdbcTemplate() throws SQLException {
		DataSource dataSource = dataSourceReporting("H2");

		JdbcSessionRepository repository = JdbcSessionRepository.builder()
			.jdbcTemplate(new JdbcTemplate(dataSource))
			.build();

		assertThat(repository).isNotNull();
	}

	@Test
	void withoutDataSourceBuildFails() {
		assertThatIllegalArgumentException().isThrownBy(() -> JdbcSessionRepository.builder().build())
			.withMessageContaining("DataSource");
	}

	@Test
	void unreachableDataSourceWithoutDialectFailsFast() throws SQLException {
		DataSource dataSource = mock(DataSource.class);
		given(dataSource.getConnection()).willThrow(new SQLException("connection refused"));

		assertThatIllegalStateException()
			.isThrownBy(() -> JdbcSessionRepository.builder().dataSource(dataSource).build());
	}

	@Test
	void unsupportedDatabaseWithoutDialectFailsFast() throws SQLException {
		DataSource oracle = dataSourceReporting("Oracle");

		assertThatIllegalStateException().isThrownBy(() -> JdbcSessionRepository.builder().dataSource(oracle).build())
			.withMessageContaining("Oracle")
			.withMessageContaining("dialect(")
			.withMessageContaining("JdbcSessionRepositoryBuilderCustomizer");
	}

	@Test
	void settingsAreReadableBeforeTheBuild() {
		JdbcSessionRepository.Builder builder = JdbcSessionRepository.builder();
		assertThat(builder.getDataSource()).isNull();
		assertThat(builder.getJdbcTemplate()).isNull();
		assertThat(builder.getTransactionManager()).isNull();

		DataSource dataSource = mock(DataSource.class);
		JdbcTemplate template = new JdbcTemplate(dataSource);
		PlatformTransactionManager manager = new DataSourceTransactionManager(dataSource);
		builder.dataSource(dataSource).jdbcTemplate(template).transactionManager(manager);

		assertThat(builder.getDataSource()).isSameAs(dataSource);
		assertThat(builder.getJdbcTemplate()).isSameAs(template);
		assertThat(builder.getTransactionManager()).isSameAs(manager);
	}

	private static DataSource dataSourceReporting(String productName) throws SQLException {
		DatabaseMetaData metaData = mock(DatabaseMetaData.class);
		given(metaData.getDatabaseProductName()).willReturn(productName);
		Connection connection = mock(Connection.class);
		given(connection.getMetaData()).willReturn(metaData);
		DataSource dataSource = mock(DataSource.class);
		given(dataSource.getConnection()).willReturn(connection);
		return dataSource;
	}

}
