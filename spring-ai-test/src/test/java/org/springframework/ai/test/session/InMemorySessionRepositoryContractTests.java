/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.test.session;

import org.junit.jupiter.api.Test;

import org.springframework.ai.session.EventQuery;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionRepository;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Runs the repository contract against {@link InMemorySessionRepository}.
 */
class InMemorySessionRepositoryContractTests extends AbstractSessionRepositoryContractTests {

	@Override
	protected SessionRepository createRepository() {
		return InMemorySessionRepository.builder().build();
	}

	@Test
	void searchValidatesArgumentsEvenWhenSessionIsMissing() {
		assertThatIllegalArgumentException()
			.isThrownBy(() -> this.repository.searchEvents(" ", EventQuery.keyword("a")))
			.withMessageContaining("sessionId");
		assertThatIllegalArgumentException().isThrownBy(() -> this.repository.searchEvents("missing", null))
			.withMessageContaining("query");
	}

}
