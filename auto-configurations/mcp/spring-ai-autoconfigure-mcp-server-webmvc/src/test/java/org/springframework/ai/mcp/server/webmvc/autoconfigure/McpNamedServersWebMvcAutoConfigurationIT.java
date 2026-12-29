/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.server.webmvc.autoconfigure;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import io.modelcontextprotocol.spec.McpSchema.Tool;
import org.apache.catalina.Context;
import org.apache.catalina.startup.Tomcat;
import org.junit.jupiter.api.Test;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.ai.mcp.server.common.autoconfigure.McpNamedServersSupportAutoConfiguration;
import org.springframework.ai.mcp.server.common.autoconfigure.McpServerAutoConfiguration;
import org.springframework.ai.mcp.server.common.autoconfigure.McpServerJsonMapperAutoConfiguration;
import org.springframework.ai.mcp.server.common.autoconfigure.ToolCallbackConverterAutoConfiguration;
import org.springframework.ai.mcp.server.common.autoconfigure.annotations.McpServerAnnotationScannerAutoConfiguration;
import org.springframework.ai.mcp.server.common.autoconfigure.annotations.McpServerSpecificationFactoryAutoConfiguration;
import org.springframework.ai.mcp.server.webmvc.transport.WebMvcStreamableServerTransportProvider;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.source.InvalidConfigurationPropertyValueException;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for named MCP servers. The tests of the endpoints connect MCP clients over HTTP
 * to an embedded Tomcat.
 */
class McpNamedServersWebMvcAutoConfigurationIT {

	private static final String SERVERS = "spring.ai.mcp.server.servers.";

	private final WebApplicationContextRunner contextRunner = new WebApplicationContextRunner()
		.withPropertyValues("spring.ai.mcp.server.protocol=STREAMABLE")
		.withConfiguration(AutoConfigurations.of(McpServerJsonMapperAutoConfiguration.class,
				McpServerAutoConfiguration.class, McpServerStreamableHttpWebMvcAutoConfiguration.class,
				McpNamedServersWebMvcAutoConfiguration.class, McpNamedServersSupportAutoConfiguration.class,
				McpServerAnnotationScannerAutoConfiguration.class, McpServerSpecificationFactoryAutoConfiguration.class,
				ToolCallbackConverterAutoConfiguration.class))
		.withUserConfiguration(ToolsConfiguration.class);

	private final WebApplicationContextRunner namedServersRunner = this.contextRunner.withPropertyValues(
			SERVERS + "database.tools=listTables,runQuery", SERVERS + "devops.endpoint=/ops/mcp",
			SERVERS + "devops.tools=startPipeline");

	@Test
	void eachServerListsOnlyItsOwnTools() {
		this.namedServersRunner.run(context -> withHttpServer(context, baseUrl -> {
			assertThat(toolNames(baseUrl, "/mcp/database")).containsExactlyInAnyOrder("listTables", "runQuery");
			assertThat(toolNames(baseUrl, "/ops/mcp")).containsExactly("startPipeline");
		}));
	}

	@Test
	void selectedToolCanBeCalled() {
		this.namedServersRunner.run(context -> withHttpServer(context, baseUrl -> {
			try (McpSyncClient client = connect(baseUrl, "/mcp/database")) {
				var result = client
					.callTool(CallToolRequest.builder("runQuery").arguments(Map.of("table", "orders")).build());
				assertThat(result.content()).singleElement()
					.isInstanceOfSatisfying(TextContent.class,
							content -> assertThat(content.text()).contains("rows of orders"));
			}
		}));
	}

	@Test
	void toolOfAnotherServerIsRejected() {
		this.namedServersRunner.run(context -> withHttpServer(context, baseUrl -> {
			try (McpSyncClient client = connect(baseUrl, "/mcp/database")) {
				assertThatThrownBy(() -> client
					.callTool(CallToolRequest.builder("startPipeline").arguments(Map.of("name", "x")).build()))
					.isInstanceOf(McpError.class)
					.hasMessageContaining("Unknown tool");
			}
		}));
	}

	@Test
	void defaultServerIsNotCreatedNextToNamedServers() {
		this.namedServersRunner.run(context -> {
			assertThat(context).hasSingleBean(McpNamedWebMvcServers.class);
			assertThat(context).doesNotHaveBean(McpSyncServer.class);
			assertThat(context).doesNotHaveBean(WebMvcStreamableServerTransportProvider.class);
			withHttpServer(context,
					baseUrl -> assertThatThrownBy(() -> connect(baseUrl, "/mcp")).isInstanceOf(RuntimeException.class));
		});
	}

	@Test
	void defaultServerCanBeEnabledNextToNamedServers() {
		this.namedServersRunner.withPropertyValues("spring.ai.mcp.server.default-server-enabled=true")
			.run(context -> withHttpServer(context, baseUrl -> {
				assertThat(toolNames(baseUrl, "/mcp")).containsExactlyInAnyOrder("listTables", "runQuery",
						"startPipeline");
				assertThat(toolNames(baseUrl, "/ops/mcp")).containsExactly("startPipeline");
			}));
	}

	@Test
	void applicationWithoutNamedServersIsUnchanged() {
		this.contextRunner.run(context -> {
			assertThat(context).hasSingleBean(McpSyncServer.class);
			assertThat(context).doesNotHaveBean(McpNamedWebMvcServers.class);
			withHttpServer(context, baseUrl -> assertThat(toolNames(baseUrl, "/mcp"))
				.containsExactlyInAnyOrder("listTables", "runQuery", "startPipeline"));
		});
	}

	@Test
	void serverReportsItsNameAndInstructions() {
		this.namedServersRunner
			.withPropertyValues("spring.ai.mcp.server.instructions=shared", SERVERS + "devops.instructions=own")
			.run(context -> withHttpServer(context, baseUrl -> {
				try (McpSyncClient database = connect(baseUrl, "/mcp/database");
						McpSyncClient devops = connect(baseUrl, "/ops/mcp")) {
					assertThat(database.getServerInfo().name()).isEqualTo("database");
					assertThat(database.getServerInstructions()).isEqualTo("shared");
					assertThat(devops.getServerInstructions()).isEqualTo("own");
				}
			}));
	}

	@Test
	void unknownToolFailsStartup() {
		this.contextRunner.withPropertyValues(SERVERS + "database.tools=dropTables")
			.run(context -> assertThat(context).getFailure()
				.rootCause()
				.isInstanceOf(InvalidConfigurationPropertyValueException.class)
				.hasMessageContaining("dropTables"));
	}

	@Test
	void serverWithoutToolsFailsStartup() {
		this.contextRunner.withPropertyValues(SERVERS + "database.endpoint=/database")
			.run(context -> assertThat(context).getFailure()
				.rootCause()
				.isInstanceOf(InvalidConfigurationPropertyValueException.class));
	}

	@Test
	void duplicateEndpointFailsStartup() {
		this.namedServersRunner.withPropertyValues(SERVERS + "devops.endpoint=/mcp/database")
			.run(context -> assertThat(context).getFailure()
				.rootCause()
				.isInstanceOf(InvalidConfigurationPropertyValueException.class)
				.hasMessageContaining("/mcp/database"));
	}

	@Test
	void unsupportedServerTypeFailsStartup() {
		this.namedServersRunner.withPropertyValues("spring.ai.mcp.server.type=ASYNC")
			.run(context -> assertThat(context).getFailure()
				.rootCause()
				.isInstanceOf(InvalidConfigurationPropertyValueException.class));
	}

	private static List<String> toolNames(String baseUrl, String endpoint) {
		try (McpSyncClient client = connect(baseUrl, endpoint)) {
			return client.listTools().tools().stream().map(Tool::name).toList();
		}
	}

	private static McpSyncClient connect(String baseUrl, String endpoint) {
		McpSyncClient client = McpClient
			.sync(HttpClientStreamableHttpTransport.builder(baseUrl).endpoint(endpoint).build())
			.build();
		try {
			client.initialize();
			return client;
		}
		catch (RuntimeException ex) {
			client.close();
			throw ex;
		}
	}

	private static void withHttpServer(WebApplicationContext applicationContext, Consumer<String> test)
			throws Exception {
		Tomcat tomcat = new Tomcat();
		tomcat.setPort(0);
		String baseDir = System.getProperty("java.io.tmpdir");
		tomcat.setBaseDir(baseDir);
		Context context = tomcat.addContext("", baseDir);
		// The streaming answers of the transport need asynchronous request processing.
		Tomcat.addServlet(context, "dispatcherServlet", new DispatcherServlet(applicationContext))
			.setAsyncSupported(true);
		context.addServletMappingDecoded("/*", "dispatcherServlet");
		tomcat.getConnector();
		try {
			tomcat.start();
			test.accept("http://localhost:" + tomcat.getConnector().getLocalPort());
		}
		finally {
			tomcat.stop();
			tomcat.destroy();
		}
	}

	@Configuration(proxyBeanMethods = false)
	@EnableWebMvc
	static class ToolsConfiguration {

		@Bean
		DatabaseTools databaseTools() {
			return new DatabaseTools();
		}

		@Bean
		ToolCallback startPipeline() {
			return FunctionToolCallback.builder("startPipeline", (Pipeline pipeline) -> "started " + pipeline.name())
				.description("Starts a pipeline")
				.inputType(Pipeline.class)
				.build();
		}

	}

	record Pipeline(String name) {

	}

	static class DatabaseTools {

		@McpTool(name = "listTables", description = "Lists the tables")
		public String listTables() {
			return "orders";
		}

		@McpTool(name = "runQuery", description = "Reads a table")
		public String runQuery(@McpToolParam(description = "Table") String table) {
			return "rows of " + table;
		}

	}

}
