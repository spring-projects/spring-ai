/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.session.autoconfigure;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The properties of the auto-configured
 * {@link org.springframework.ai.session.SessionService}, under {@code spring.ai.session}.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
@ConfigurationProperties(SessionServiceProperties.CONFIG_PREFIX)
public class SessionServiceProperties {

	public static final String CONFIG_PREFIX = "spring.ai.session";

	/** The time to live of a session created without one. */
	private Duration timeToLive = Duration.ofDays(60);

	/**
	 * Whether a system message may be stored in a session; disabled by default, as a
	 * system prompt is configuration, best supplied on every request.
	 */
	private boolean allowSystemMessages = false;

	public Duration getTimeToLive() {
		return this.timeToLive;
	}

	public void setTimeToLive(Duration timeToLive) {
		this.timeToLive = timeToLive;
	}

	public boolean isAllowSystemMessages() {
		return this.allowSystemMessages;
	}

	public void setAllowSystemMessages(boolean allowSystemMessages) {
		this.allowSystemMessages = allowSystemMessages;
	}

}
