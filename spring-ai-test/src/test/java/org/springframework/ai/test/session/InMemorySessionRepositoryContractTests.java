/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.test.session;

import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionRepository;

/**
 * Runs the repository contract against {@link InMemorySessionRepository}.
 */
class InMemorySessionRepositoryContractTests extends AbstractSessionRepositoryContractTests {

	@Override
	protected SessionRepository createRepository() {
		return InMemorySessionRepository.builder().build();
	}

}
