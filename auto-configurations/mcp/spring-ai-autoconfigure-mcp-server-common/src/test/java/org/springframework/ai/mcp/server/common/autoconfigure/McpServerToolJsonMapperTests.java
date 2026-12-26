/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.server.common.autoconfigure;

import java.util.List;
import java.util.Map;

import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.server.McpStatelessServerFeatures;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.server.common.autoconfigure.annotations.McpServerAnnotationScannerAutoConfiguration;
import org.springframework.ai.mcp.server.common.autoconfigure.annotations.McpServerSpecificationFactoryAutoConfiguration;
import org.springframework.ai.mcp.server.common.autoconfigure.annotations.StatelessServerSpecificationFactoryAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class McpServerToolJsonMapperTests {

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(McpServerJsonMapperAutoConfiguration.class,
				McpServerAnnotationScannerAutoConfiguration.class, McpServerSpecificationFactoryAutoConfiguration.class,
				StatelessServerSpecificationFactoryAutoConfiguration.class))
		.withBean("mcpServerJsonMapper", JsonMapper.class,
				() -> JsonMapper.builder().propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE).build());

	@Test
	void configuredMapperIsUsedForStatefulAndStatelessTools() {
		for (String protocol : List.of("STREAMABLE", "STATELESS")) {
			for (String type : List.of("SYNC", "ASYNC")) {
				ApplicationContextRunner toolRunner = type.equals("SYNC") ? this.runner.withBean(PersonTool.class)
						: this.runner.withBean(AsyncPersonTool.class);
				toolRunner
					.withPropertyValues("spring.ai.mcp.server.protocol=" + protocol,
							"spring.ai.mcp.server.type=" + type)
					.run(context -> {
						assertThat(context).hasNotFailed();
						List<?> tools = context.getBean("toolSpecs", List.class);
						assertThat(tools).hasSize(1);
						CallToolRequest request = new CallToolRequest("person",
								Map.of("people", List.of(Map.of("first_name", "Ada"))));
						Object tool = tools.get(0);
						CallToolResult result;
						if (tool instanceof McpServerFeatures.SyncToolSpecification spec) {
							result = spec.callHandler().apply(null, request);
						}
						else if (tool instanceof McpServerFeatures.AsyncToolSpecification spec) {
							result = spec.callHandler().apply(null, request).block();
						}
						else if (tool instanceof McpStatelessServerFeatures.SyncToolSpecification spec) {
							result = spec.callHandler().apply(null, request);
						}
						else {
							result = ((McpStatelessServerFeatures.AsyncToolSpecification) tool).callHandler()
								.apply(null, request)
								.block();
						}
						assertThat(result.isError()).isNotEqualTo(true);
						assertThat(result.structuredContent()).isEqualTo(Map.of("first_name", "Ada"));
					});
			}
		}
	}

	static class PersonTool {

		@McpTool(name = "person", description = "Returns a person", generateOutputSchema = true)
		Person person(List<Person> people) {
			return people.get(0);
		}

	}

	static class AsyncPersonTool {

		@McpTool(name = "person", description = "Returns a person", generateOutputSchema = true)
		Mono<Person> person(List<Person> people) {
			return Mono.just(people.get(0));
		}

	}

	record Person(String firstName) {
	}

}
