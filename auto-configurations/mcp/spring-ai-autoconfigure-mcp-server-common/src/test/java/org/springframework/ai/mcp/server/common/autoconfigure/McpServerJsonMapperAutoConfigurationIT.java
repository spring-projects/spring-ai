/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.server.common.autoconfigure;

import java.util.LinkedHashMap;

import io.modelcontextprotocol.json.TypeRef;
import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.annotation.UserConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.map;

/**
 * Integration tests for {@link McpServerJsonMapperAutoConfiguration}
 *
 * @author guan xu
 */
public class McpServerJsonMapperAutoConfigurationIT {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(McpServerJsonMapperAutoConfiguration.class));

	@Test
	void defaultMcpServerJsonMapper() {
		this.contextRunner.run(context -> {
			assertThat(context).hasSingleBean(JsonMapper.class);
			assertThat(context).hasBean("mcpServerJsonMapper");
		});
	}

	@Test
	void customizeMcpServerJsonMapper() {
		this.contextRunner.withConfiguration(UserConfigurations.of(TestConfig.class)).run(context -> {
			assertThat(context).hasSingleBean(JsonMapper.class);
			assertThat(context).hasBean("mcpServerJsonMapper");

			var mcpServerJsonMapper = context.getBean("mcpServerJsonMapper", JsonMapper.class);
			var customizedMcpServerJsonMapper = context.getBean(TestConfig.class).mcpServerJsonMapper();
			assertThat(customizedMcpServerJsonMapper).isSameAs(mcpServerJsonMapper);
		});
	}

	@Test
	void preservesExplicitToolArgumentNullsAcrossBothSdkConversions() {
		this.contextRunner.run(context -> {
			var mapper = new JacksonMcpJsonMapper(context.getBean("mcpServerJsonMapper", JsonMapper.class));
			var request = (McpSchema.JSONRPCRequest) McpSchema.deserializeJsonRpcMessage(mapper, """
					{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{
						"name":"patch","arguments":{"body":{"has_batteries":false,"battery":null}}}}
					""");
			var call = mapper.convertValue(request.params(), new TypeRef<McpSchema.CallToolRequest>() {
			});
			assertThat(call.arguments().get("body")).asInstanceOf(map(String.class, Object.class))
				.containsEntry("has_batteries", false)
				.containsEntry("battery", null)
				.doesNotContainKey("manufacturer");
		});
	}

	@Test
	void keepsStructuredNullAndOmitsAbsentErrorInResponse() {
		this.contextRunner.run(context -> {
			var mapper = context.getBean("mcpServerJsonMapper", JsonMapper.class);
			var structuredContent = new LinkedHashMap<String, Object>();
			structuredContent.put("responseNull", null);
			var result = McpSchema.CallToolResult.builder().structuredContent(structuredContent).build();
			var response = McpSchema.JSONRPCResponse.result(1, result);
			var json = mapper.readTree(mapper.writeValueAsString(response));

			assertThat(json.has("error")).isFalse();
			assertThat(json.path("result").path("structuredContent").path("responseNull").isNull()).isTrue();
		});
	}

	@Configuration
	static class TestConfig {

		@Bean(name = "mcpServerJsonMapper")
		JsonMapper mcpServerJsonMapper() {
			return new JsonMapper();
		}

	}

}
