/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.server.common.autoconfigure;

import java.util.Map;

import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerProperties;
import org.springframework.boot.autoconfigure.condition.ConditionMessage;
import org.springframework.boot.autoconfigure.condition.ConditionOutcome;
import org.springframework.boot.autoconfigure.condition.SpringBootCondition;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.env.Environment;
import org.springframework.core.type.AnnotatedTypeMetadata;

/**
 * This class defines a condition met when named MCP servers are configured.
 *
 * @since 2.1.2
 * @see McpServerProperties#getServers()
 */
public class McpNamedServersCondition extends SpringBootCondition {

	static final String SERVERS_PROPERTY = McpServerProperties.CONFIG_PREFIX + ".servers";

	private static final Bindable<Map<String, Object>> SERVERS = Bindable.mapOf(String.class, Object.class);

	@Override
	public ConditionOutcome getMatchOutcome(ConditionContext context, AnnotatedTypeMetadata metadata) {
		ConditionMessage.Builder message = ConditionMessage.forCondition("MCP Named Servers");
		if (hasNamedServers(context.getEnvironment())) {
			return ConditionOutcome.match(message.foundExactly("property " + SERVERS_PROPERTY));
		}
		return ConditionOutcome.noMatch(message.didNotFind("property").items(SERVERS_PROPERTY));
	}

	static boolean hasNamedServers(Environment environment) {
		return Binder.get(environment).bind(SERVERS_PROPERTY, SERVERS).map(servers -> !servers.isEmpty()).orElse(false);
	}

}
