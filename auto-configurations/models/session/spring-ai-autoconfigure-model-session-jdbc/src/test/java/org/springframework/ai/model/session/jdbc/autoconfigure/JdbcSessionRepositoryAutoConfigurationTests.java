/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.session.jdbc.autoconfigure;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import javax.sql.DataSource;

import jakarta.persistence.EntityManagerFactory;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.model.session.autoconfigure.SessionServiceAutoConfiguration;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.Session;
import org.springframework.ai.session.SessionEvent;
import org.springframework.ai.session.SessionRepository;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.jdbc.JdbcSessionRepository;
import org.springframework.ai.session.jdbc.PostgresJdbcSessionRepositoryDialect;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceInitializationAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.JdbcTemplateAutoConfiguration;
import org.springframework.boot.jdbc.init.DatabaseInitializationProperties;
import org.springframework.boot.sql.init.DatabaseInitializationMode;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.LazyConnectionDataSourceProxy;
import org.springframework.jdbc.datasource.TransactionAwareDataSourceProxy;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.hibernate.HibernateTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.jta.JtaTransactionManager;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.spy;

/**
 * Tests for {@link JdbcSessionRepositoryAutoConfiguration}.
 *
 * @author Christian Tzolov
 */
class JdbcSessionRepositoryAutoConfigurationTests {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withPropertyValues("spring.datasource.url=jdbc:h2:mem:sessionautoconfig;DB_CLOSE_DELAY=-1")
		.withConfiguration(AutoConfigurations.of(DataSourceAutoConfiguration.class, JdbcTemplateAutoConfiguration.class,
				JdbcSessionRepositoryAutoConfiguration.class, SessionServiceAutoConfiguration.class));

	@Test
	void jdbcSessionRepositoryBeanIsCreated() {
		this.contextRunner.run(context -> assertThat(context).hasSingleBean(JdbcSessionRepository.class));
	}

	@Test
	void orderingPutsTheBeanConditionsAfterTheDefinitionsTheyLookFor() {
		// Listed in the wrong order on purpose: the @AutoConfiguration ordering, not the
		// listing, must put the data source before the repository and the repository
		// before the service, or their bean conditions see nothing
		new ApplicationContextRunner()
			.withPropertyValues("spring.datasource.url=jdbc:h2:mem:sessionordering;DB_CLOSE_DELAY=-1")
			.withConfiguration(AutoConfigurations.of(SessionServiceAutoConfiguration.class,
					JdbcSessionRepositoryAutoConfiguration.class, JdbcTemplateAutoConfiguration.class,
					DataSourceAutoConfiguration.class))
			.run(context -> {
				assertThat(context).hasSingleBean(JdbcSessionRepository.class);
				assertThat(context).hasSingleBean(SessionService.class);
			});
	}

	@Test
	void sessionServiceBeanIsCreated() {
		this.contextRunner.run(context -> assertThat(context).hasSingleBean(SessionService.class));
	}

	@Test
	void schemaInitializerBeanIsCreated() {
		this.contextRunner
			.run(context -> assertThat(context).hasSingleBean(JdbcSessionRepositorySchemaInitializer.class));
	}

	@Test
	void schemaInitializerRunsAfterTheApplicationScripts() {
		// The application script creates the schema the session tables go into, as
		// a PostgreSQL currentSchema created by schema.sql would: if the session
		// script ran first it would fail, and continue-on-error would swallow the
		// failure and leave the tables missing until the next start
		new ApplicationContextRunner().withPropertyValues(
				"spring.datasource.url=jdbc:h2:mem:sessionschemaorder;DB_CLOSE_DELAY=-1", "spring.sql.init.mode=always",
				"spring.sql.init.schema-locations=classpath:org/springframework/ai/model/session/jdbc/autoconfigure/app-schema.sql",
				JdbcSessionRepositoryProperties.CONFIG_PREFIX + ".initialize-schema=always",
				JdbcSessionRepositoryProperties.CONFIG_PREFIX
						+ ".schema=classpath:org/springframework/ai/model/session/jdbc/autoconfigure/session-schema.sql")
			.withConfiguration(AutoConfigurations.of(DataSourceAutoConfiguration.class,
					JdbcTemplateAutoConfiguration.class, JdbcSessionRepositoryAutoConfiguration.class,
					DataSourceInitializationAutoConfiguration.class))
			.run(context -> {
				assertThat(context).hasNotFailed();
				Integer tables = context.getBean(JdbcTemplate.class)
					.queryForObject("SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES "
							+ "WHERE TABLE_SCHEMA = 'DEMO' AND TABLE_NAME = 'AI_SESSION'", Integer.class);
				assertThat(tables).isEqualTo(1);
			});
	}

	@Test
	void schemaInitializerNotCreatedWhenDisabled() {
		this.contextRunner
			.withPropertyValues(JdbcSessionRepositoryProperties.CONFIG_PREFIX + ".initialize-schema=never")
			.run(context -> assertThat(context).doesNotHaveBean(JdbcSessionRepositorySchemaInitializer.class));
	}

	@Test
	void customRepositoryBeanIsRespected() {
		this.contextRunner
			.withBean(JdbcSessionRepository.class,
					() -> JdbcSessionRepository.builder()
						.dataSource(new org.springframework.jdbc.datasource.DriverManagerDataSource(
								"jdbc:h2:mem:custom;DB_CLOSE_DELAY=-1"))
						.build())
			.run(context -> assertThat(context).hasSingleBean(JdbcSessionRepository.class));
	}

	@Test
	void backsOffWhenUserDeclaresSessionRepositoryOfAnyType() {
		// The documented override declares the bean as SessionRepository, not
		// JdbcSessionRepository — the auto-configuration must still back off so the
		// context does not end up with two repositories.
		this.contextRunner.withBean(SessionRepository.class, () -> InMemorySessionRepository.builder().build())
			.run(context -> {
				assertThat(context).doesNotHaveBean(JdbcSessionRepository.class);
				assertThat(context).hasSingleBean(SessionRepository.class);
				assertThat(context).hasSingleBean(SessionService.class);
			});
	}

	@Test
	void usesApplicationsJdbcTemplateAndTransactionManager() {
		this.contextRunner.withUserConfiguration(ApplicationJdbcConfiguration.class).run(context -> {
			SessionRepository repository = context.getBean(SessionRepository.class);
			repository.save(Session.builder().id("s-1").build());

			assertThat(context.getBean(ApplicationJdbcConfiguration.class).transactions).hasPositiveValue();
			assertThat(mockingDetails(context.getBean(JdbcTemplate.class)).getInvocations()).isNotEmpty();
		});
	}

	@Test
	void ignoresTransactionManagerOfAnotherResource() {
		// A manager for a broker or a document store would open transactions the JDBC
		// statements never join; the repository must fall back to its own
		this.contextRunner.withUserConfiguration(ForeignTransactionManagerConfiguration.class).run(context -> {
			SessionRepository repository = context.getBean(SessionRepository.class);
			repository.save(Session.builder().id("s-2").build());
			repository.appendEvent(SessionEvent.builder().sessionId("s-2").message(new UserMessage("hi")).build());

			assertThat(repository.findById("s-2")).isNotNull();
			assertThat(repository.getEventVersion("s-2")).isEqualTo(1L);
			assertThat(context.getBean(ForeignTransactionManagerConfiguration.class).transactions).hasValue(0);
		});
	}

	@Test
	void ignoresJdbcTemplateOfAnotherDataSource() {
		// Its statements would run on another database than the dialect, the schema and
		// the transactions; the repository must fall back to a template of its own
		this.contextRunner.withUserConfiguration(ForeignJdbcTemplateConfiguration.class).run(context -> {
			SessionRepository repository = context.getBean(SessionRepository.class);
			repository.save(Session.builder().id("s-3").build());

			assertThat(repository.findById("s-3")).isNotNull();
			// Only inspected, never used for a statement
			assertThat(mockingDetails(context.getBean(JdbcTemplate.class)).getInvocations())
				.extracting(invocation -> invocation.getMethod().getName())
				.noneMatch(name -> name.startsWith("query") || name.startsWith("update")
						|| name.startsWith("batchUpdate") || name.startsWith("execute"));
		});
	}

	@Test
	void templatesOnTheDataSourceAreAccepted() {
		DataSource dataSource = new DriverManagerDataSource("jdbc:h2:mem:templated;DB_CLOSE_DELAY=-1");
		DataSource another = new DriverManagerDataSource("jdbc:h2:mem:another;DB_CLOSE_DELAY=-1");

		assertThat(JdbcSessionRepositoryAutoConfiguration.isOnDataSource(new JdbcTemplate(dataSource), dataSource))
			.isTrue();
		assertThat(JdbcSessionRepositoryAutoConfiguration
			.isOnDataSource(new JdbcTemplate(new TransactionAwareDataSourceProxy(dataSource)), dataSource)).isTrue();
		// A lazy proxy's connections do not join the transactions bound to its target
		assertThat(JdbcSessionRepositoryAutoConfiguration
			.isOnDataSource(new JdbcTemplate(new LazyConnectionDataSourceProxy(dataSource)), dataSource)).isFalse();
		assertThat(JdbcSessionRepositoryAutoConfiguration.isOnDataSource(new JdbcTemplate(another), dataSource))
			.isFalse();
		assertThat(JdbcSessionRepositoryAutoConfiguration.isOnDataSource(new JdbcTemplate(), dataSource)).isFalse();
	}

	@Test
	void managersOnTheDataSourceAreAccepted() {
		DataSource dataSource = new DriverManagerDataSource("jdbc:h2:mem:managed;DB_CLOSE_DELAY=-1");
		DataSource another = new DriverManagerDataSource("jdbc:h2:mem:another;DB_CLOSE_DELAY=-1");
		JpaTransactionManager jpaOnIt = new JpaTransactionManager(mock(EntityManagerFactory.class));
		jpaOnIt.setDataSource(dataSource);
		JpaTransactionManager jpaOnAnother = new JpaTransactionManager(mock(EntityManagerFactory.class));
		jpaOnAnother.setDataSource(another);

		assertThat(JdbcSessionRepositoryAutoConfiguration
			.managesDataSource(new DataSourceTransactionManager(dataSource), dataSource)).isTrue();
		assertThat(JdbcSessionRepositoryAutoConfiguration.managesDataSource(jpaOnIt, dataSource)).isTrue();
		assertThat(JdbcSessionRepositoryAutoConfiguration.managesDataSource(new JtaTransactionManager(), dataSource))
			.isTrue();
		assertThat(JdbcSessionRepositoryAutoConfiguration.managesDataSource(new DataSourceTransactionManager(another),
				dataSource))
			.isFalse();
		assertThat(JdbcSessionRepositoryAutoConfiguration.managesDataSource(jpaOnAnother, dataSource)).isFalse();
		// A Hibernate manager's resource factory is its SessionFactory, not the data
		// source
		HibernateTransactionManager hibernateOnIt = new HibernateTransactionManager();
		hibernateOnIt.setDataSource(dataSource);
		HibernateTransactionManager hibernateOnAnother = new HibernateTransactionManager();
		hibernateOnAnother.setDataSource(another);
		assertThat(JdbcSessionRepositoryAutoConfiguration.managesDataSource(hibernateOnIt, dataSource)).isTrue();
		assertThat(JdbcSessionRepositoryAutoConfiguration.managesDataSource(hibernateOnAnother, dataSource)).isFalse();
		assertThat(
				JdbcSessionRepositoryAutoConfiguration.managesDataSource(new HibernateTransactionManager(), dataSource))
			.isFalse();
	}

	@Test
	void backsOffWithoutDataSource() {
		new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(JdbcSessionRepositoryAutoConfiguration.class,
					SessionServiceAutoConfiguration.class))
			.run(context -> {
				assertThat(context).hasNotFailed();
				assertThat(context).doesNotHaveBean(JdbcSessionRepository.class);
				assertThat(context).doesNotHaveBean(SessionService.class);
			});
	}

	@Test
	void backsOffWithoutSpringBootJdbc() {
		// spring-boot-jdbc is optional: an application that uses this module without the
		// starter (and supplies its own DataSource) must not fail at startup.
		new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(JdbcSessionRepositoryAutoConfiguration.class))
			.withClassLoader(new FilteredClassLoader(DatabaseInitializationProperties.class))
			.withBean(DataSource.class, () -> new DriverManagerDataSource("jdbc:h2:mem:nobootjdbc;DB_CLOSE_DELAY=-1"))
			.run(context -> {
				assertThat(context).hasNotFailed();
				assertThat(context).doesNotHaveBean(JdbcSessionRepository.class);
			});
	}

	@Test
	void indexedAttributesDefaultToLibrarysKeysAndAreBoundFromProperties() {
		this.contextRunner
			.run(context -> assertThat(context.getBean(JdbcSessionRepository.class).getIndexedAttributes())
				.containsExactlyInAnyOrderElementsOf(JdbcSessionRepository.DEFAULT_INDEXED_ATTRIBUTES));
		this.contextRunner
			.withPropertyValues(JdbcSessionRepositoryProperties.CONFIG_PREFIX + ".indexed-attributes=tenant,team")
			.run(context -> assertThat(context.getBean(JdbcSessionRepository.class).getIndexedAttributes())
				.contains("tenant", "team")
				.containsAll(JdbcSessionRepository.DEFAULT_INDEXED_ATTRIBUTES));
	}

	@Test
	void builderCustomizerSetsJsonMapper() {
		// An indenting mapper shows in the JSON the repository stores
		JsonMapper indenting = JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();
		this.contextRunner
			.withBean(JdbcSessionRepositoryBuilderCustomizer.class, () -> builder -> builder.jsonMapper(indenting))
			.run(context -> {
				context.getBean(SessionRepository.class)
					.save(Session.builder().id("s-json").metadata("tenant", "acme").build());

				assertThat(context.getBean(JdbcTemplate.class)
					.queryForObject("SELECT metadata FROM AI_SESSION WHERE id = 's-json'", String.class))
					.contains("\n");
			});
	}

	@Test
	void builderCustomizersApplyInOrderAfterTheAutoConfiguration() {
		this.contextRunner.withUserConfiguration(ApplicationJdbcConfiguration.class, CustomizersConfiguration.class)
			.run(context -> {
				context.getBean(SessionRepository.class).save(Session.builder().id("s-customized").build());

				CustomizersConfiguration customizers = context.getBean(CustomizersConfiguration.class);
				assertThat(customizers.applied).containsExactly("first", "second");
				// The manager a customizer set replaces the one the auto-configuration
				// took from the application
				assertThat(customizers.transactions).hasPositiveValue();
				assertThat(context.getBean(ApplicationJdbcConfiguration.class).transactions).hasValue(0);
			});
	}

	@Test
	void builderCustomizerSetsDialectOfDatabaseWithoutOne() throws SQLException {
		// The dialect is detected when the repository is built, so a customizer can
		// name one for a database the detection rejects
		DataSource dataSource = dataSourceReporting("Some Database");
		ApplicationContextRunner runner = new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(JdbcSessionRepositoryAutoConfiguration.class))
			.withPropertyValues(JdbcSessionRepositoryProperties.CONFIG_PREFIX + ".initialize-schema=never")
			.withBean(DataSource.class, () -> dataSource);

		runner.run(context -> {
			assertThat(context).hasFailed();
			assertThat(context.getStartupFailure()).rootCause()
				.hasMessageContaining("No JdbcSessionRepositoryDialect for database 'Some Database'")
				.hasMessageContaining("JdbcSessionRepositoryBuilderCustomizer");
		});
		runner
			.withBean(JdbcSessionRepositoryBuilderCustomizer.class,
					() -> builder -> builder.dialect(new PostgresJdbcSessionRepositoryDialect()))
			.run(context -> assertThat(context).hasNotFailed().hasSingleBean(JdbcSessionRepository.class));
	}

	@Test
	void builderCustomizerTransactionManagerOfAnotherDataSourceFailsTheStartup() {
		// Its transactions would not carry the repository's connections, so the
		// multi-statement writes would not be atomic
		DataSource another = new DriverManagerDataSource("jdbc:h2:mem:anotherdatasource;DB_CLOSE_DELAY=-1");
		this.contextRunner
			.withBean(JdbcSessionRepositoryBuilderCustomizer.class,
					() -> builder -> builder.transactionManager(new DataSourceTransactionManager(another)))
			.run(context -> {
				assertThat(context).hasFailed();
				assertThat(context.getStartupFailure()).rootCause()
					.isInstanceOf(IllegalStateException.class)
					.hasMessageContaining("JdbcSessionRepositoryBuilderCustomizer")
					.hasMessageContaining(DataSourceTransactionManager.class.getName())
					.hasMessageContaining("does not manage the auto-configured DataSource");
			});
	}

	@Test
	void builderCustomizerDataSourceOfItsOwnFailsTheStartup() {
		DataSource another = new DriverManagerDataSource("jdbc:h2:mem:anotherdatasource;DB_CLOSE_DELAY=-1");
		this.contextRunner
			.withBean(JdbcSessionRepositoryBuilderCustomizer.class, () -> builder -> builder.dataSource(another))
			.run(context -> {
				assertThat(context).hasFailed();
				assertThat(context.getStartupFailure()).rootCause()
					.isInstanceOf(IllegalStateException.class)
					.hasMessageContaining("JdbcSessionRepositoryBuilderCustomizer")
					.hasMessageContaining("replaced the auto-configured DataSource");
			});
	}

	@Test
	void builderCustomizerJdbcTemplateOfAnotherDataSourceFailsTheStartup() {
		DataSource another = new DriverManagerDataSource("jdbc:h2:mem:anotherdatasource;DB_CLOSE_DELAY=-1");
		this.contextRunner
			.withBean(JdbcSessionRepositoryBuilderCustomizer.class,
					() -> builder -> builder.jdbcTemplate(new JdbcTemplate(another)))
			.run(context -> {
				assertThat(context).hasFailed();
				assertThat(context.getStartupFailure()).rootCause()
					.isInstanceOf(IllegalStateException.class)
					.hasMessageContaining("JdbcSessionRepositoryBuilderCustomizer")
					.hasMessageContaining("JdbcTemplate")
					.hasMessageContaining("is not on the auto-configured DataSource");
			});
	}

	@Test
	void builderCustomizerJdbcTemplateOnTransactionAwareProxyIsAccepted() {
		this.contextRunner.withUserConfiguration(TransactionAwareTemplateCustomizerConfiguration.class).run(context -> {
			assertThat(context).hasNotFailed();
			context.getBean(SessionRepository.class).save(Session.builder().id("s-proxied").build());

			assertThat(context.getBean(SessionRepository.class).findById("s-proxied")).isNotNull();
			assertThat(mockingDetails(context.getBean(TransactionAwareTemplateCustomizerConfiguration.class).template)
				.getInvocations()).isNotEmpty();
		});
	}

	@Test
	void builderCustomizerHibernateTransactionManagerOnTheDataSourceIsAccepted() {
		this.contextRunner.withUserConfiguration(HibernateManagerCustomizerConfiguration.class)
			.run(context -> assertThat(context).hasNotFailed().hasSingleBean(JdbcSessionRepository.class));
	}

	@Test
	void defaultProperties() {
		var props = new JdbcSessionRepositoryProperties();
		assertThat(props.getIndexedAttributes()).isEmpty();
		assertThat(props.getInitializeSchema()).isEqualTo(DatabaseInitializationMode.EMBEDDED);
		assertThat(props.getDefaultSchemaLocation())
			.isEqualTo("classpath:org/springframework/ai/session/jdbc/schema-@@platform@@.sql");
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

	@Configuration(proxyBeanMethods = false)
	static class ForeignTransactionManagerConfiguration {

		final AtomicInteger transactions = new AtomicInteger();

		@Bean
		PlatformTransactionManager transactionManager() {
			return new AbstractPlatformTransactionManager() {
				@Override
				protected Object doGetTransaction() {
					return new Object();
				}

				@Override
				protected void doBegin(Object transaction, TransactionDefinition definition) {
					ForeignTransactionManagerConfiguration.this.transactions.incrementAndGet();
				}

				@Override
				protected void doCommit(DefaultTransactionStatus status) {
				}

				@Override
				protected void doRollback(DefaultTransactionStatus status) {
				}
			};
		}

	}

	@Configuration(proxyBeanMethods = false)
	static class CustomizersConfiguration {

		final List<String> applied = new CopyOnWriteArrayList<>();

		final AtomicInteger transactions = new AtomicInteger();

		// Declared before the first one: the order decides, not the declaration
		@Bean
		@Order(2)
		JdbcSessionRepositoryBuilderCustomizer second(DataSource dataSource) {
			return builder -> {
				this.applied.add("second");
				builder.transactionManager(new DataSourceTransactionManager(dataSource) {
					@Override
					protected void doBegin(Object transaction, TransactionDefinition definition) {
						CustomizersConfiguration.this.transactions.incrementAndGet();
						super.doBegin(transaction, definition);
					}
				});
			};
		}

		@Bean
		@Order(1)
		JdbcSessionRepositoryBuilderCustomizer first() {
			return builder -> this.applied.add("first");
		}

	}

	@Configuration(proxyBeanMethods = false)
	static class ForeignJdbcTemplateConfiguration {

		@Bean
		JdbcTemplate jdbcTemplate() {
			return spy(new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:foreigntemplate;DB_CLOSE_DELAY=-1")));
		}

	}

	@Configuration(proxyBeanMethods = false)
	static class HibernateManagerCustomizerConfiguration {

		@Bean
		JdbcSessionRepositoryBuilderCustomizer hibernateManager(DataSource dataSource) {
			return builder -> {
				HibernateTransactionManager manager = new HibernateTransactionManager();
				manager.setDataSource(dataSource);
				builder.transactionManager(manager);
			};
		}

	}

	@Configuration(proxyBeanMethods = false)
	static class TransactionAwareTemplateCustomizerConfiguration {

		@Nullable JdbcTemplate template;

		@Bean
		JdbcSessionRepositoryBuilderCustomizer transactionAwareTemplate(DataSource dataSource) {
			return builder -> {
				this.template = spy(new JdbcTemplate(new TransactionAwareDataSourceProxy(dataSource)));
				builder.jdbcTemplate(this.template);
			};
		}

	}

	@Configuration(proxyBeanMethods = false)
	static class ApplicationJdbcConfiguration {

		final AtomicInteger transactions = new AtomicInteger();

		@Bean
		JdbcTemplate jdbcTemplate(DataSource dataSource) {
			return spy(new JdbcTemplate(dataSource));
		}

		@Bean
		PlatformTransactionManager transactionManager(DataSource dataSource) {
			return new DataSourceTransactionManager(dataSource) {
				@Override
				protected void doBegin(Object transaction, TransactionDefinition definition) {
					ApplicationJdbcConfiguration.this.transactions.incrementAndGet();
					super.doBegin(transaction, definition);
				}
			};
		}

	}

}
