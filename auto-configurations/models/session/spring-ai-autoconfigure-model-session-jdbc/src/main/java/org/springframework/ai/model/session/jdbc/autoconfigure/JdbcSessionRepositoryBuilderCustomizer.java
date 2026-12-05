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
 * not added to them. The repository stays on the auto-configured data source: a
 * {@code JdbcTemplate} or a transaction manager a customizer sets must be on that data
 * source, and a repository on another one is a
 * {@link org.springframework.ai.session.SessionRepository} bean of the application's own.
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
