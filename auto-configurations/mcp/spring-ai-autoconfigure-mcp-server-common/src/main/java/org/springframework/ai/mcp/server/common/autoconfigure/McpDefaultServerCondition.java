/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.server.common.autoconfigure;

import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerProperties;
import org.springframework.boot.autoconfigure.condition.ConditionMessage;
import org.springframework.boot.autoconfigure.condition.ConditionOutcome;
import org.springframework.boot.autoconfigure.condition.SpringBootCondition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.env.Environment;
import org.springframework.core.type.AnnotatedTypeMetadata;

/**
 * This class defines a condition met when the application has the single MCP server that
 * exposes all the tools: no named servers are configured, or the default server is
 * enabled next to them.
 *
 * @since 2.1.2
 * @see McpServerProperties#isDefaultServerEnabled()
 */
public class McpDefaultServerCondition extends SpringBootCondition {

	private static final String DEFAULT_SERVER_PROPERTY = McpServerProperties.CONFIG_PREFIX + ".default-server-enabled";

	@Override
	public ConditionOutcome getMatchOutcome(ConditionContext context, AnnotatedTypeMetadata metadata) {
		ConditionMessage.Builder message = ConditionMessage.forCondition("MCP Default Server");
		Environment environment = context.getEnvironment();
		if (!McpNamedServersCondition.hasNamedServers(environment)) {
			return ConditionOutcome.match(message.because("no named servers are configured"));
		}
		if (environment.getProperty(DEFAULT_SERVER_PROPERTY, Boolean.class, false)) {
			return ConditionOutcome.match(message.because(DEFAULT_SERVER_PROPERTY + " is true"));
		}
		return ConditionOutcome.noMatch(message.because("named servers are configured"));
	}

}
