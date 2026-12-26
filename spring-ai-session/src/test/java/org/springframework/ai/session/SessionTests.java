/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.session;

import java.time.Instant;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Tests for {@link Session}.
 *
 * @author Christian Tzolov
 */
class SessionTests {

	@Test
	void sessionIsItsIdLifetimeAndMetadata() {
		Instant created = Instant.parse("2026-01-01T00:00:00Z");
		Session session = Session.builder()
			.id("s")
			.createdAt(created)
			.expiresAt(null)
			.metadata(Map.of("tenant", "acme"))
			.metadata(SessionAttributes.AGENT_NAME, "support")
			.build();

		assertThat(session.id()).isEqualTo("s");
		assertThat(session.createdAt()).isEqualTo(created);
		assertThat(session.expiresAt()).isNull();
		assertThat(session.metadata()).containsEntry("tenant", "acme")
			.containsEntry(SessionAttributes.AGENT_NAME, "support");
		assertThat(SessionAttributes.agentName(session)).isEqualTo("support");
	}

	@Test
	void builderDefaultsToNoExpiryAndRequiresId() {
		Session session = Session.builder().id("s").build();

		assertThat(session.expiresAt()).isNull();
		assertThat(session.metadata()).isEmpty();
		assertThatIllegalArgumentException().isThrownBy(() -> Session.builder().build());
	}

}
