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
