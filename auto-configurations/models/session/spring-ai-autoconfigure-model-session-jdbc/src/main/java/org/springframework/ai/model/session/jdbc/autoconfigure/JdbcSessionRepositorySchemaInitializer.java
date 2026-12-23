/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.session.jdbc.autoconfigure;

import java.util.Map;

import javax.sql.DataSource;

import org.springframework.boot.jdbc.DatabaseDriver;
import org.springframework.boot.jdbc.init.PropertiesBasedDataSourceScriptDatabaseInitializer;

/**
 * Runs the schema script of the JDBC session repository; MariaDB uses the MySQL script.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
class JdbcSessionRepositorySchemaInitializer
		extends PropertiesBasedDataSourceScriptDatabaseInitializer<JdbcSessionRepositoryProperties> {

	JdbcSessionRepositorySchemaInitializer(DataSource dataSource, JdbcSessionRepositoryProperties properties) {
		// MariaDB uses the MySQL schema script; without this mapping the @@platform@@
		// placeholder resolves to "mariadb" and schema-mariadb.sql does not exist.
		super(dataSource, properties, Map.of(DatabaseDriver.MARIADB, "mysql"));
	}

}
