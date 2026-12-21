/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.server.common.autoconfigure.properties;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Tests for {@link McpServerStreamableHttpProperties}.
 *
 * @author Dimitar Proynov
 */
class McpServerStreamableHttpPropertiesTests {

	@Test
	void sessionLimitsHaveSafeDefaults() {
		McpServerStreamableHttpProperties properties = new McpServerStreamableHttpProperties();

		assertThat(properties.getMaxSessions()).isEqualTo(10_000L);
		assertThat(properties.getSessionIdleTimeout()).isEqualTo(Duration.ofMinutes(30));
	}

	@Test
	void configuredSessionIdleTimeoutIsUsed() {
		McpServerStreamableHttpProperties properties = new McpServerStreamableHttpProperties();
		properties.setSessionIdleTimeout(Duration.ofMinutes(5));

		assertThat(properties.getSessionIdleTimeout()).isEqualTo(Duration.ofMinutes(5));
	}

	@Test
	void zeroSessionIdleTimeoutDisablesEviction() {
		McpServerStreamableHttpProperties properties = new McpServerStreamableHttpProperties();
		properties.setSessionIdleTimeout(Duration.ZERO);

		assertThat(properties.getSessionIdleTimeout()).isNull();
	}

	@Test
	void defaultSessionIdleTimeoutExceedsShortKeepAliveInterval() {
		McpServerStreamableHttpProperties properties = new McpServerStreamableHttpProperties();
		properties.setKeepAliveInterval(Duration.ofSeconds(30));

		assertThat(properties.getSessionIdleTimeout()).isEqualTo(Duration.ofMinutes(30));
	}

	@Test
	void defaultSessionIdleTimeoutExceedsLongKeepAliveInterval() {
		McpServerStreamableHttpProperties properties = new McpServerStreamableHttpProperties();
		properties.setKeepAliveInterval(Duration.ofMinutes(30));

		assertThat(properties.getSessionIdleTimeout()).isEqualTo(Duration.ofHours(1));
	}

	@Test
	void nonPositiveMaxSessionsIsRejected() {
		McpServerStreamableHttpProperties properties = new McpServerStreamableHttpProperties();

		assertThatIllegalArgumentException().isThrownBy(() -> properties.setMaxSessions(0));
		assertThatIllegalArgumentException().isThrownBy(() -> properties.setMaxSessions(-1));
	}

	@Test
	void negativeSessionIdleTimeoutIsRejected() {
		McpServerStreamableHttpProperties properties = new McpServerStreamableHttpProperties();

		assertThatIllegalArgumentException().isThrownBy(() -> properties.setSessionIdleTimeout(Duration.ofSeconds(-1)));
	}

}
