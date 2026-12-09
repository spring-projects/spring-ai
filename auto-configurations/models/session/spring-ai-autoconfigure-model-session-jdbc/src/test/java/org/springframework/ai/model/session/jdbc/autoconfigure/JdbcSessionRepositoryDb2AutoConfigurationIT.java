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

package org.springframework.ai.model.session.jdbc.autoconfigure;

import java.util.UUID;

import javax.sql.DataSource;

import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.db2.Db2Container;
import org.testcontainers.utility.DockerImageName;

import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.session.EventFilter;
import org.springframework.ai.session.Session;
import org.springframework.ai.session.SessionAttributes;
import org.springframework.ai.session.SessionEvent;
import org.springframework.ai.session.jdbc.Db2JdbcSessionRepositoryDialect;
import org.springframework.ai.session.jdbc.JdbcSessionRepository;
import org.springframework.ai.session.jdbc.JdbcSessionRepositoryDialect;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.JdbcTemplateAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link JdbcSessionRepositoryAutoConfiguration} against IBM Db2:
 * the schema script found for the platform, run by Spring Boot's script initializer on
 * every startup, and the dialect detected from the data source.
 * <p>
 * Uses the database named by {@code DB2_JDBC_URL}, {@code DB2_USER} and
 * {@code DB2_PASSWORD}, or else starts a Testcontainers Db2, which needs Docker and
 * accepts the IBM Db2 license.
 *
 * @author Spring AI contributors
 */
class JdbcSessionRepositoryDb2AutoConfigurationIT {

	private static final String IMAGE = "icr.io/db2_community/db2:12.1.6.0";

	private static final Db2Container container;

	private static final String url;

	private static final String user;

	private static final String password;

	static {
		String externalUrl = System.getenv("DB2_JDBC_URL");
		String externalUser = System.getenv("DB2_USER");
		String externalPassword = System.getenv("DB2_PASSWORD");
		if (externalUrl != null && externalUser != null && externalPassword != null) {
			container = null;
			url = externalUrl;
			user = externalUser;
			password = externalPassword;
		}
		else {
			container = new Db2Container(DockerImageName.parse(IMAGE)).acceptLicense();
			container.start();
			url = container.getJdbcUrl();
			user = container.getUsername();
			password = container.getPassword();
		}
	}

	// continue-on-error is true by default and would hide a statement that fails, on the
	// first run or on a later one; with false such a statement fails the startup.
	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(JdbcSessionRepositoryAutoConfiguration.class,
				JdbcTemplateAutoConfiguration.class, DataSourceAutoConfiguration.class))
		.withPropertyValues("spring.datasource.url=" + url, "spring.datasource.username=" + user,
				"spring.datasource.password=" + password,
				"spring.datasource.driver-class-name=com.ibm.db2.jcc.DB2Driver",
				JdbcSessionRepositoryProperties.CONFIG_PREFIX + ".initialize-schema=always",
				JdbcSessionRepositoryProperties.CONFIG_PREFIX + ".continue-on-error=false");

	@AfterAll
	static void stopContainer() {
		if (container != null) {
			container.stop();
		}
	}

	@Test
	void schemaInitializerResolvesDb2Script() {
		this.contextRunner.run(context -> assertThat(context.getBean(JdbcSessionRepositorySchemaInitializer.class))
			.extracting("settings.schemaLocations")
			.asInstanceOf(InstanceOfAssertFactories.LIST)
			.containsOnly("classpath:org/springframework/ai/session/jdbc/schema-db2.sql"));
	}

	@Test
	void schemaInitializationIsRepeatable() {
		// initialize-schema=always re-runs the script on every startup against an
		// existing database; no statement of a second run may fail (e.g. on an
		// existing table or index).
		this.contextRunner.run(context -> {
			assertThat(context).hasNotFailed();
			var initializer = context.getBean(JdbcSessionRepositorySchemaInitializer.class);
			assertThat(initializer.initializeDatabase()).isTrue();
			assertThat(initializer.initializeDatabase()).isTrue();
			assertThat(context.getBean(JdbcSessionRepository.class).findById("missing")).isNull();
		});
	}

	@Test
	void dialectIsDetectedFromTheDataSource() {
		this.contextRunner.run(context -> {
			assertThat(context).hasNotFailed();
			assertThat(JdbcSessionRepositoryDialect.from(context.getBean(DataSource.class)))
				.isInstanceOf(Db2JdbcSessionRepositoryDialect.class);
		});
	}

	@Test
	void embeddedModeLeavesRealDatabaseAlone() {
		this.contextRunner
			.withPropertyValues(JdbcSessionRepositoryProperties.CONFIG_PREFIX + ".initialize-schema=embedded")
			.run(context -> assertThat(
					context.getBean(JdbcSessionRepositorySchemaInitializer.class).initializeDatabase())
				.isFalse());
	}

	@Test
	void repositoryStoresSessionAndEvents() {
		this.contextRunner.run(context -> {
			JdbcSessionRepository repository = context.getBean(JdbcSessionRepository.class);
			String sessionId = UUID.randomUUID().toString();
			String principal = "user-db2-" + sessionId;
			repository
				.save(Session.builder().id(sessionId).metadata(SessionAttributes.PRINCIPAL_NAME, principal).build());
			repository
				.appendEvent(SessionEvent.builder().sessionId(sessionId).message(new UserMessage("Hello")).build());

			assertThat(repository.findByMetadata(SessionAttributes.PRINCIPAL_NAME, principal)).extracting(Session::id)
				.containsExactly(sessionId);
			assertThat(repository.findEvents(sessionId, EventFilter.all())).singleElement()
				.satisfies(event -> assertThat(event.getMessage().getText()).isEqualTo("Hello"));

			repository.delete(sessionId);

			assertThat(repository.findById(sessionId)).isNull();
			assertThat(repository.findEvents(sessionId, EventFilter.all())).isEmpty();
			new JdbcTemplate(context.getBean(DataSource.class)).update("DELETE FROM AI_SESSION");
		});
	}

}
