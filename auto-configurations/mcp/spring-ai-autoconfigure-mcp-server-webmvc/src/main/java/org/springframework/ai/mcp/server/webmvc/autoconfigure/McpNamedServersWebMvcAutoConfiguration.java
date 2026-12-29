/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.server.webmvc.autoconfigure;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpServer.SyncSpecification;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpSchema.Implementation;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.ai.mcp.customizer.McpServerCustomizer;
import org.springframework.ai.mcp.server.common.autoconfigure.McpNamedServersCondition;
import org.springframework.ai.mcp.server.common.autoconfigure.McpNamedServersSupportAutoConfiguration;
import org.springframework.ai.mcp.server.common.autoconfigure.McpServerAutoConfiguration;
import org.springframework.ai.mcp.server.common.autoconfigure.McpServerStdioDisabledCondition;
import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerChangeNotificationProperties;
import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerProperties;
import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerProperties.NamedServer;
import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerStreamableHttpProperties;
import org.springframework.ai.mcp.server.webmvc.transport.WebMvcStreamableServerTransportProvider;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.source.InvalidConfigurationPropertyValueException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerResponse;

/**
 * Auto-configuration for several named MCP servers in one application, each with its own
 * Streamable-HTTP endpoint and its own selection of tools.
 *
 * @since 2.1.2
 * @see McpServerProperties#getServers()
 */
@AutoConfiguration
@ConditionalOnClass(McpSchema.class)
@EnableConfigurationProperties({ McpServerProperties.class, McpServerStreamableHttpProperties.class,
		McpServerChangeNotificationProperties.class })
@ConditionalOnProperty(prefix = McpServerProperties.CONFIG_PREFIX, name = "type", havingValue = "SYNC",
		matchIfMissing = true)
@Conditional({ McpServerStdioDisabledCondition.class, McpServerAutoConfiguration.EnabledStreamableServerCondition.class,
		McpNamedServersCondition.class })
public class McpNamedServersWebMvcAutoConfiguration {

	private static final String SERVERS_PREFIX = McpServerProperties.CONFIG_PREFIX + ".servers.";

	@Bean(name = McpNamedServersSupportAutoConfiguration.NAMED_SERVERS_BEAN_NAME)
	@ConditionalOnMissingBean
	public McpNamedWebMvcServers mcpNamedServers(@Qualifier("mcpServerJsonMapper") JsonMapper jsonMapper,
			McpServerProperties serverProperties, McpServerStreamableHttpProperties httpProperties,
			McpServerChangeNotificationProperties changeNotificationProperties,
			ObjectProvider<List<SyncToolSpecification>> tools,
			ObjectProvider<McpServerCustomizer<WebMvcStreamableServerTransportProvider.Builder>> transportCustomizers,
			ObjectProvider<McpServerCustomizer<SyncSpecification<?>>> serverCustomizers) {

		// Validate all the servers before the first one is created
		List<ServerDefinition> definitions = resolveDefinitions(serverProperties, httpProperties,
				tools.stream().flatMap(List::stream).toList());

		Map<String, McpSyncServer> servers = new LinkedHashMap<>();
		List<RouterFunction<ServerResponse>> routerFunctions = new ArrayList<>();
		for (ServerDefinition definition : definitions) {
			WebMvcStreamableServerTransportProvider.Builder transportBuilder = WebMvcStreamableServerTransportProvider
				.builder()
				.jsonMapper(new JacksonMcpJsonMapper(jsonMapper))
				.mcpEndpoint(definition.endpoint())
				.keepAliveInterval(httpProperties.getKeepAliveInterval())
				.disallowDelete(httpProperties.isDisallowDelete())
				.maxSessions(httpProperties.getMaxSessions())
				.sessionIdleTimeout(httpProperties.getSessionIdleTimeout());
			transportCustomizers.orderedStream().forEach(customizer -> customizer.customize(transportBuilder));
			WebMvcStreamableServerTransportProvider transportProvider = transportBuilder.build();

			SyncSpecification<?> serverBuilder = McpServer.sync(transportProvider)
				.serverInfo(Implementation.builder(definition.name(), serverProperties.getVersion()).build())
				.capabilities(McpSchema.ServerCapabilities.builder()
					.tools(changeNotificationProperties.isToolChangeNotification())
					.build())
				.instructions(definition.instructions())
				.requestTimeout(serverProperties.getRequestTimeout())
				.immediateExecution(true)
				.tools(definition.tools());
			serverCustomizers.orderedStream().forEach(customizer -> customizer.customize(serverBuilder));

			servers.put(definition.name(), serverBuilder.build());
			routerFunctions.add(transportProvider.getRouterFunction());
		}
		return new McpNamedWebMvcServers(servers, routerFunctions);
	}

	@Bean
	@ConditionalOnMissingBean(name = "mcpNamedServersRouterFunction")
	public RouterFunction<ServerResponse> mcpNamedServersRouterFunction(McpNamedWebMvcServers mcpNamedServers) {
		return mcpNamedServers.getRouterFunction();
	}

	private static List<ServerDefinition> resolveDefinitions(McpServerProperties serverProperties,
			McpServerStreamableHttpProperties httpProperties, List<SyncToolSpecification> tools) {

		Map<String, SyncToolSpecification> toolsByName = new LinkedHashMap<>();
		for (SyncToolSpecification tool : tools) {
			String toolName = tool.tool().name();
			if (toolsByName.putIfAbsent(toolName, tool) != null) {
				throw new IllegalStateException("Several MCP tools are named '" + toolName + "'");
			}
		}

		String baseEndpoint = httpProperties.getMcpEndpoint();
		Map<String, String> ownersByEndpoint = new HashMap<>();
		if (serverProperties.isDefaultServerEnabled()) {
			ownersByEndpoint.put(baseEndpoint, "the default server");
		}

		List<ServerDefinition> definitions = new ArrayList<>();
		serverProperties.getServers().forEach((name, server) -> {
			String endpoint = server.getEndpoint();
			if (endpoint == null || endpoint.isBlank()) {
				endpoint = StringUtils.trimTrailingCharacter(baseEndpoint, '/') + "/" + name;
			}
			String owner = ownersByEndpoint.putIfAbsent(endpoint, "server '" + name + "'");
			if (owner != null) {
				throw new InvalidConfigurationPropertyValueException(SERVERS_PREFIX + name + ".endpoint", endpoint,
						"The endpoint is already used by " + owner + ".");
			}
			String instructions = server.getInstructions();
			if (instructions == null) {
				instructions = serverProperties.getInstructions();
			}
			definitions.add(new ServerDefinition(name, endpoint, instructions, selectTools(name, server, toolsByName)));
		});
		return definitions;
	}

	private static List<SyncToolSpecification> selectTools(String name, NamedServer server,
			Map<String, SyncToolSpecification> toolsByName) {
		String property = SERVERS_PREFIX + name + ".tools";
		if (server.getTools().isEmpty()) {
			throw new InvalidConfigurationPropertyValueException(property, null, "Select at least one tool.");
		}
		List<SyncToolSpecification> selectedTools = new ArrayList<>();
		for (String toolName : new LinkedHashSet<>(server.getTools())) {
			SyncToolSpecification tool = toolsByName.get(toolName);
			if (tool == null) {
				throw new InvalidConfigurationPropertyValueException(property, toolName,
						"There is no such tool. Available tools: " + String.join(", ", toolsByName.keySet()) + ".");
			}
			selectedTools.add(tool);
		}
		return selectedTools;
	}

	private record ServerDefinition(String name, String endpoint, @Nullable String instructions,
			List<SyncToolSpecification> tools) {

	}

}
