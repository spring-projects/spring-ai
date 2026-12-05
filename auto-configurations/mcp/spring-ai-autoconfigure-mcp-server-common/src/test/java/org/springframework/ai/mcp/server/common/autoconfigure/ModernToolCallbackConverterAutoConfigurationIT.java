/*
 * Copyright 2023-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.springframework.ai.mcp.server.common.autoconfigure;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.stream.IntStream;

import io.modelcontextprotocol.modern.server.feature.McpAsyncTool;
import io.modelcontextprotocol.modern.server.feature.McpSyncTool;
import org.junit.jupiter.api.Test;

import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that {@link ModernToolCallbackConverterAutoConfiguration} keeps the registration
 * order of tool callbacks while de-duplicating them by name.
 */
class ModernToolCallbackConverterAutoConfigurationIT {

	// Enough names that a HashMap-backed de-duplication is all but certain to reorder
	// them.
	private static final List<String> TOOL_NAMES = IntStream.rangeClosed(1, 40).mapToObj(i -> "tool_" + i).toList();

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(ModernToolCallbackConverterAutoConfiguration.class))
		.withUserConfiguration(OrderedToolsConfiguration.class)
		.withPropertyValues("spring.ai.mcp.server.protocol=MODERN");

	@Test
	void syncToolsKeepRegistrationOrderAndDropDuplicates() {
		this.contextRunner.run(context -> {
			assertThat(context).hasNotFailed();
			@SuppressWarnings("unchecked")
			List<McpSyncTool> tools = (List<McpSyncTool>) context.getBean("modernSyncTools");
			assertThat(tools).extracting(tool -> tool.definition().name()).containsExactlyElementsOf(TOOL_NAMES);
		});
	}

	@Test
	void asyncToolsKeepRegistrationOrderAndDropDuplicates() {
		this.contextRunner.withPropertyValues("spring.ai.mcp.server.type=ASYNC").run(context -> {
			assertThat(context).hasNotFailed();
			@SuppressWarnings("unchecked")
			List<McpAsyncTool> tools = (List<McpAsyncTool>) context.getBean("modernAsyncToolCallbacks");
			assertThat(tools).extracting(tool -> tool.definition().name()).containsExactlyElementsOf(TOOL_NAMES);
		});
	}

	@Configuration(proxyBeanMethods = false)
	static class OrderedToolsConfiguration {

		@Bean
		List<ToolCallback> orderedToolCallbacks() {
			List<ToolCallback> callbacks = new ArrayList<>(
					TOOL_NAMES.stream().map(OrderedToolsConfiguration::tool).toList());
			// A later duplicate of the first tool must be dropped, not move it.
			callbacks.add(tool(TOOL_NAMES.get(0)));
			return callbacks;
		}

		private static ToolCallback tool(String name) {
			return FunctionToolCallback.builder(name, (Function<String, String>) input -> input)
				.description(name)
				.inputType(String.class)
				.build();
		}

	}

}
