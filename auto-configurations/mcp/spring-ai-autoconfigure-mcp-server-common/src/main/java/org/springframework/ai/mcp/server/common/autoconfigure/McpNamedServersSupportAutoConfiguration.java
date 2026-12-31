/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.server.common.autoconfigure;

import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerProperties;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.source.InvalidConfigurationPropertyValueException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;

/**
 * Auto-configuration that fails the startup when named MCP servers are configured for a
 * server that does not support them. Otherwise, the property would be ignored and the
 * tools exposed differently than configured.
 *
 * @since 2.1.2
 */
@AutoConfiguration(
		afterName = "org.springframework.ai.mcp.server.webmvc.autoconfigure.McpNamedServersWebMvcAutoConfiguration")
@ConditionalOnProperty(prefix = McpServerProperties.CONFIG_PREFIX, name = "enabled", havingValue = "true",
		matchIfMissing = true)
@Conditional(McpNamedServersCondition.class)
public class McpNamedServersSupportAutoConfiguration {

	/**
	 * Name of the bean that holds the named servers.
	 */
	public static final String NAMED_SERVERS_BEAN_NAME = "mcpNamedServers";

	@Bean
	@ConditionalOnMissingBean(name = NAMED_SERVERS_BEAN_NAME)
	InitializingBean mcpNamedServersSupportValidator() {
		return () -> {
			throw new InvalidConfigurationPropertyValueException(McpNamedServersCondition.SERVERS_PROPERTY, null,
					"Named servers need the WebMVC server starter with "
							+ "'spring.ai.mcp.server.protocol=STREAMABLE' and 'spring.ai.mcp.server.type=SYNC'.");
		};
	}

}
