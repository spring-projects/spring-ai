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

package org.springframework.ai.vectorstore.db2;

import javax.sql.DataSource;

import org.testcontainers.db2.Db2Container;
import org.testcontainers.utility.DockerImageName;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * Provides a connection to a real IBM Db2 for the integration tests.
 * <p>
 * If {@code DB2_JDBC_URL}, {@code DB2_USER} and {@code DB2_PASSWORD} are set, that
 * database is used. Otherwise a Testcontainers {@code Db2Container} is started, which
 * needs Docker and accepts the IBM Db2 license.
 *
 * @author Spring AI contributors
 */
final class Db2TestEnvironment {

	/**
	 * Db2 image used when no external database is configured. Vector support needs Db2
	 * 12.1.2+.
	 */
	static final String IMAGE = "icr.io/db2_community/db2:12.1.6.0";

	private static volatile DataSource dataSource;

	private static Db2Container container;

	private Db2TestEnvironment() {
	}

	static synchronized DataSource dataSource() {
		if (dataSource == null) {
			String url = System.getenv("DB2_JDBC_URL");
			String user = System.getenv("DB2_USER");
			String password = System.getenv("DB2_PASSWORD");
			if (url == null || user == null || password == null) {
				container = new Db2Container(DockerImageName.parse(IMAGE)).acceptLicense();
				container.start();
				url = container.getJdbcUrl();
				user = container.getUsername();
				password = container.getPassword();
			}
			dataSource = newDataSource(url, user, password);
		}
		return dataSource;
	}

	static JdbcTemplate jdbcTemplate() {
		return new JdbcTemplate(dataSource());
	}

	private static DataSource newDataSource(String url, String user, String password) {
		DriverManagerDataSource ds = new DriverManagerDataSource(url, user, password);
		ds.setDriverClassName("com.ibm.db2.jcc.DB2Driver");
		return ds;
	}

}
