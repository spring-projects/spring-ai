/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.session.jdbc.autoconfigure;

import org.springframework.ai.session.jdbc.JdbcSessionRepository;

/**
 * Callback for changing the {@link JdbcSessionRepository.Builder} of the auto-configured
 * {@link JdbcSessionRepository}, without replacing the bean. The customizer beans are
 * applied in their order, after the auto-configuration has set the data source, the
 * indexed attributes, the {@code JdbcTemplate} and the transaction manager, and just
 * before the repository is built.
 * <p>
 * A customizer can set the JSON mapper and the dialect, and replace the
 * {@code JdbcTemplate}, the transaction manager and the indexed attributes. The indexed
 * attributes it sets replace those of the {@code indexed-attributes} property; they are
 * not added to them.
 * <p>
 * A customizer must keep the repository on the auto-configured data source: it must not
 * set another data source, a {@code JdbcTemplate} it sets must be on that data source,
 * directly or through a {@code TransactionAwareDataSourceProxy}, and a transaction
 * manager it sets must manage it, a JDBC, a JPA or a Hibernate manager on it or a JTA
 * one. The auto-configuration checks the builder after the customizers and fails the
 * startup otherwise. For a repository on another data source, declare a
 * {@link org.springframework.ai.session.SessionRepository} bean of your own.
 *
 * @author Christian Tzolov
 * @since 2.1.1
 * @see JdbcSessionRepositoryAutoConfiguration
 */
@FunctionalInterface
public interface JdbcSessionRepositoryBuilderCustomizer {

	/**
	 * Customize the builder of the auto-configured repository.
	 * @param builder the builder to customize
	 */
	void customize(JdbcSessionRepository.Builder builder);

}
