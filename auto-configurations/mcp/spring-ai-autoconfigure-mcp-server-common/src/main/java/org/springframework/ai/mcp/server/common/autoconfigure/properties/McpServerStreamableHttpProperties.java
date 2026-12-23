/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.server.common.autoconfigure.properties;

import java.time.Duration;

import org.jspecify.annotations.Nullable;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.Assert;

/**
 * @author Christian Tzolov
 * @author Dimitar Proynov
 */
@ConfigurationProperties(McpServerStreamableHttpProperties.CONFIG_PREFIX)
public class McpServerStreamableHttpProperties {

	public static final String CONFIG_PREFIX = "spring.ai.mcp.server.streamable-http";

	/**
	 * Idle timeout applied when {@code session-idle-timeout} is not configured.
	 */
	static final Duration DEFAULT_SESSION_IDLE_TIMEOUT = Duration.ofMinutes(30);

	/**
	 */
	private String mcpEndpoint = "/mcp";

	/**
	 * The duration to keep the connection alive.
	 */
	private @Nullable Duration keepAliveInterval;

	private boolean disallowDelete;

	/**
	 * The maximum number of concurrent sessions. Initialization requests beyond this
	 * limit are rejected with HTTP 503.
	 */
	private long maxSessions = 10_000L;

	/**
	 * The duration of inactivity after which a session is evicted. Defaults to 30 minutes
	 * (or twice the keep-alive interval, if that is 30 minutes or more). Set to zero to
	 * disable idle eviction.
	 */
	private @Nullable Duration sessionIdleTimeout;

	public String getMcpEndpoint() {
		return this.mcpEndpoint;
	}

	public void setMcpEndpoint(String mcpEndpoint) {
		Assert.hasText(mcpEndpoint, "MCP endpoint must not be empty");
		this.mcpEndpoint = mcpEndpoint;
	}

	public void setKeepAliveInterval(@Nullable Duration keepAliveInterval) {
		Assert.notNull(keepAliveInterval, "Keep-alive interval must not be null");
		this.keepAliveInterval = keepAliveInterval;
	}

	public @Nullable Duration getKeepAliveInterval() {
		return this.keepAliveInterval;
	}

	public boolean isDisallowDelete() {
		return this.disallowDelete;
	}

	public void setDisallowDelete(boolean disallowDelete) {
		this.disallowDelete = disallowDelete;
	}

	public long getMaxSessions() {
		return this.maxSessions;
	}

	public void setMaxSessions(long maxSessions) {
		Assert.isTrue(maxSessions > 0, "Max sessions must be greater than 0");
		this.maxSessions = maxSessions;
	}

	/**
	 * Returns the effective session idle timeout.
	 * @return the configured timeout, a default derived from the keep-alive interval if
	 * none is configured, or {@code null} if idle eviction is disabled
	 */
	public @Nullable Duration getSessionIdleTimeout() {
		if (this.sessionIdleTimeout != null) {
			return this.sessionIdleTimeout.isZero() ? null : this.sessionIdleTimeout;
		}
		// The transport requires the idle timeout to exceed the keep-alive interval
		if (this.keepAliveInterval != null && this.keepAliveInterval.compareTo(DEFAULT_SESSION_IDLE_TIMEOUT) >= 0) {
			return this.keepAliveInterval.multipliedBy(2);
		}
		return DEFAULT_SESSION_IDLE_TIMEOUT;
	}

	public void setSessionIdleTimeout(Duration sessionIdleTimeout) {
		Assert.isTrue(!sessionIdleTimeout.isNegative(), "Session idle timeout must not be negative");
		this.sessionIdleTimeout = sessionIdleTimeout;
	}

}
