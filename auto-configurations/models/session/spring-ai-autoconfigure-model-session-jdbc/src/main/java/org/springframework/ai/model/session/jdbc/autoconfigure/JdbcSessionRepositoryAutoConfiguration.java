/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.session.jdbc.autoconfigure;

import javax.sql.DataSource;

import org.springframework.ai.session.SessionRepository;
import org.springframework.ai.session.jdbc.JdbcSessionRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.jdbc.init.DatabaseInitializationProperties;
import org.springframework.boot.sql.autoconfigure.init.ApplicationScriptDatabaseInitializer;
import org.springframework.boot.sql.autoconfigure.init.OnDatabaseInitializationCondition;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.TransactionAwareDataSourceProxy;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.hibernate.HibernateTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.jta.JtaTransactionManager;
import org.springframework.transaction.support.ResourceTransactionManager;
import org.springframework.util.ClassUtils;

/**
 * Auto-configuration of the {@link JdbcSessionRepository} on the single
 * {@link DataSource} bean, and of the schema initialization. Backs off when the
 * application declares a {@link SessionRepository} of its own, of any type.
 * {@link JdbcSessionRepositoryBuilderCustomizer} beans change the builder of the
 * repository without replacing it.
 * <p>
 * Ordered after Boot's data source auto-configuration: a bean condition sees only the
 * definitions registered before it, so the {@code DataSource} must be defined by then.
 * The {@code JdbcTemplate} and the transaction manager are looked up when the repository
 * bean is created, after every definition exists, and need no ordering.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
@AutoConfiguration(afterName = "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration")
// DatabaseInitializationProperties (spring-boot-jdbc, an optional dependency) is the base
// class of JdbcSessionRepositoryProperties and must be present too.
@ConditionalOnClass({ JdbcSessionRepository.class, DataSource.class, JdbcTemplate.class,
		DatabaseInitializationProperties.class })
@ConditionalOnSingleCandidate(DataSource.class)
@EnableConfigurationProperties(JdbcSessionRepositoryProperties.class)
public class JdbcSessionRepositoryAutoConfiguration {

	private static final boolean JPA_PRESENT = ClassUtils.isPresent("org.springframework.orm.jpa.JpaTransactionManager",
			JdbcSessionRepositoryAutoConfiguration.class.getClassLoader())
			&& ClassUtils.isPresent("jakarta.persistence.EntityManagerFactory",
					JdbcSessionRepositoryAutoConfiguration.class.getClassLoader());

	private static final boolean HIBERNATE_PRESENT = ClassUtils.isPresent(
			"org.springframework.orm.jpa.hibernate.HibernateTransactionManager",
			JdbcSessionRepositoryAutoConfiguration.class.getClassLoader())
			&& ClassUtils.isPresent("org.hibernate.SessionFactory",
					JdbcSessionRepositoryAutoConfiguration.class.getClassLoader());

	@Bean
	@ConditionalOnMissingBean(SessionRepository.class)
	@DependsOnDatabaseInitialization
	JdbcSessionRepository jdbcSessionRepository(DataSource dataSource, JdbcSessionRepositoryProperties properties,
			ObjectProvider<JdbcTemplate> jdbcTemplate, ObjectProvider<PlatformTransactionManager> transactionManager,
			ObjectProvider<JdbcSessionRepositoryBuilderCustomizer> customizers) {
		// Boot's JdbcTemplate carries spring.jdbc.template.*, and the application's
		// transaction manager keeps the session writes in its transactions, when they
		// are on this data source. The dialect is left to the builder, which detects
		// it from the data source unless a customizer sets one.
		JdbcSessionRepository.Builder builder = JdbcSessionRepository.builder()
			.dataSource(dataSource)
			.indexedAttributes(properties.getIndexedAttributes());
		JdbcTemplate template = jdbcTemplate.getIfUnique();
		if (template != null && isOnDataSource(template, dataSource)) {
			builder.jdbcTemplate(template);
		}
		PlatformTransactionManager manager = transactionManager.getIfUnique();
		if (manager != null && managesDataSource(manager, dataSource)) {
			builder.transactionManager(manager);
		}
		customizers.orderedStream().forEach(customizer -> customizer.customize(builder));
		checkCustomizedBuilder(builder, dataSource);
		return builder.build();
	}

	/**
	 * Fails when a customizer moved the repository off the auto-configured data source:
	 * the auto-configuration set only a template and a manager on it, so anything else on
	 * the builder comes from a customizer. A template on another data source would run
	 * the statements on a database other than the one the dialect, the schema and the
	 * transactions are on; a manager that does not manage the data source would leave the
	 * multi-statement writes without a transaction.
	 */
	private static void checkCustomizedBuilder(JdbcSessionRepository.Builder builder, DataSource dataSource) {
		if (builder.getDataSource() != dataSource) {
			throw new IllegalStateException("A JdbcSessionRepositoryBuilderCustomizer replaced the auto-configured "
					+ "DataSource of the JdbcSessionRepository; for a repository on another DataSource, declare a "
					+ "SessionRepository bean of your own");
		}
		JdbcTemplate template = builder.getJdbcTemplate();
		if (template != null && !isOnDataSource(template, dataSource)) {
			throw new IllegalStateException("The JdbcTemplate a JdbcSessionRepositoryBuilderCustomizer set is not on "
					+ "the auto-configured DataSource, so the session statements would run on another database; set "
					+ "a JdbcTemplate on that DataSource, or declare a SessionRepository bean of your own");
		}
		PlatformTransactionManager manager = builder.getTransactionManager();
		if (manager != null && !managesDataSource(manager, dataSource)) {
			throw new IllegalStateException("The transaction manager a JdbcSessionRepositoryBuilderCustomizer set, "
					+ manager.getClass().getName() + ", does not manage the auto-configured DataSource, so the "
					+ "session writes would not run in its transactions; set a JDBC, a JPA or a Hibernate "
					+ "transaction manager on that DataSource, or a JTA one, or declare a SessionRepository bean "
					+ "of your own");
		}
	}

	/**
	 * Whether the template's statements run on the data source, and so join the
	 * transactions a manager of the data source binds: a template on it, or on a
	 * {@link TransactionAwareDataSourceProxy} of it. Other wrappers are not unwrapped: a
	 * template on a {@code LazyConnectionDataSourceProxy}, for example, does not join the
	 * transactions bound to its target.
	 */
	static boolean isOnDataSource(JdbcTemplate template, DataSource dataSource) {
		DataSource templateDataSource = template.getDataSource();
		return templateDataSource != null && sameDataSource(templateDataSource, dataSource);
	}

	/**
	 * Whether the manager's transactions carry the connections of the data source, so the
	 * repository's multi-statement writes stay atomic in them: a JDBC, a JPA or a
	 * Hibernate manager on the data source, or JTA. Any other manager, one for a message
	 * broker or a document store for example, or a JDBC one on another data source, opens
	 * transactions the statements never join; the repository then uses a manager of its
	 * own.
	 */
	static boolean managesDataSource(PlatformTransactionManager manager, DataSource dataSource) {
		if (manager instanceof JtaTransactionManager) {
			return true;
		}
		// An ORM manager's resource factory is its EntityManagerFactory or
		// SessionFactory, and reading it fails without one: ask for its data source
		if (JPA_PRESENT && Jpa.isJpaManager(manager)) {
			return Jpa.managesDataSource(manager, dataSource);
		}
		if (HIBERNATE_PRESENT && Hibernate.isHibernateManager(manager)) {
			return Hibernate.managesDataSource(manager, dataSource);
		}
		return manager instanceof ResourceTransactionManager resourceManager
				&& resourceManager.getResourceFactory() instanceof DataSource managed
				&& sameDataSource(managed, dataSource);
	}

	/**
	 * Identity after unwrapping a {@link TransactionAwareDataSourceProxy}, as Spring's
	 * JDBC and JPA transaction managers unwrap it when they are given one.
	 */
	static boolean sameDataSource(DataSource candidate, DataSource dataSource) {
		return unwrap(candidate) == unwrap(dataSource);
	}

	private static DataSource unwrap(DataSource dataSource) {
		DataSource current = dataSource;
		while (current instanceof TransactionAwareDataSourceProxy proxy) {
			DataSource target = proxy.getTargetDataSource();
			if (target == null) {
				break;
			}
			current = target;
		}
		return current;
	}

	@Bean
	@ConditionalOnMissingBean
	@Conditional(OnJdbcSessionRepositoryDatasourceInitializationCondition.class)
	JdbcSessionRepositorySchemaInitializer jdbcSessionRepositorySchemaInitializer(DataSource dataSource,
			JdbcSessionRepositoryProperties properties,
			ObjectProvider<ApplicationScriptDatabaseInitializer> applicationInitializer) {
		// The application's own scripts (spring.sql.init) run first: they may create
		// the schema the session tables go into, which the session script cannot do
		// itself. Both initializers are script database initializers, so database
		// initialization ordering alone does not sequence them, and annotating this
		// bean with @DependsOnDatabaseInitialization would make it depend on itself.
		// Looking the application initializer up here creates it, and runs its
		// scripts, before this bean is created; when there is none, nothing happens.
		applicationInitializer.getIfAvailable();
		return new JdbcSessionRepositorySchemaInitializer(dataSource, properties);
	}

	static class OnJdbcSessionRepositoryDatasourceInitializationCondition extends OnDatabaseInitializationCondition {

		OnJdbcSessionRepositoryDatasourceInitializationCondition() {
			super("Jdbc Session Repository", JdbcSessionRepositoryProperties.CONFIG_PREFIX + ".initialize-schema");
		}

	}

	/** Touched only with spring-orm and the JPA API on the classpath. */
	private static final class Jpa {

		static boolean isJpaManager(PlatformTransactionManager manager) {
			return manager instanceof JpaTransactionManager;
		}

		static boolean managesDataSource(PlatformTransactionManager manager, DataSource dataSource) {
			DataSource managed = ((JpaTransactionManager) manager).getDataSource();
			return managed != null && sameDataSource(managed, dataSource);
		}

	}

	/**
	 * Touched only with Hibernate on the classpath. A Hibernate manager's resource
	 * factory is its {@code SessionFactory}; with a data source, set or detected from the
	 * {@code SessionFactory}, it binds a JDBC connection for it, which the repository's
	 * statements join.
	 */
	private static final class Hibernate {

		static boolean isHibernateManager(PlatformTransactionManager manager) {
			return manager instanceof HibernateTransactionManager;
		}

		static boolean managesDataSource(PlatformTransactionManager manager, DataSource dataSource) {
			DataSource managed = ((HibernateTransactionManager) manager).getDataSource();
			return managed != null && sameDataSource(managed, dataSource);
		}

	}

}
