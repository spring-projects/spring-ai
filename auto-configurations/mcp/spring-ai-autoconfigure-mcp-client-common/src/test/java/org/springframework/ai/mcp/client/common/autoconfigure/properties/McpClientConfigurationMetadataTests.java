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

package org.springframework.ai.mcp.client.common.autoconfigure.properties;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import org.springframework.boot.json.JsonParserFactory;
import org.springframework.util.StreamUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that the {@code enabled} flags of the MCP client auto-configurations are exposed
 * through the configuration metadata only, following the Spring Boot convention.
 */
class McpClientConfigurationMetadataTests {

	@SuppressWarnings("unchecked")
	private static Map<String, Object> property(String name) throws Exception {
		try (InputStream input = McpClientConfigurationMetadataTests.class
			.getResourceAsStream("/META-INF/spring-configuration-metadata.json")) {
			assertThat(input).as("generated configuration metadata").isNotNull();
			String json = StreamUtils.copyToString(input, StandardCharsets.UTF_8);
			Map<String, Object> metadata = JsonParserFactory.getJsonParser().parseMap(json);
			for (Object candidate : (List<Object>) metadata.get("properties")) {
				Map<String, Object> property = (Map<String, Object>) candidate;
				if (name.equals(property.get("name"))) {
					return property;
				}
			}
		}
		return null;
	}

	private static void assertExposed(String name, boolean defaultValue) throws Exception {
		Map<String, Object> property = property(name);
		assertThat(property).as(name + " metadata").isNotNull();
		assertThat(property.get("type")).isEqualTo("java.lang.Boolean");
		assertThat(property.get("defaultValue")).isEqualTo(defaultValue);
	}

	private static void assertNotBoundOn(Class<?> propertiesClass) {
		assertThat(Stream.of(propertiesClass.getDeclaredFields()).map(Field::getName)).doesNotContain("enabled");
	}

	@Test
	void mcpClientEnabledIsExposedThroughMetadataOnly() throws Exception {
		assertExposed("spring.ai.mcp.client.enabled", true);
		assertNotBoundOn(McpClientCommonProperties.class);
	}

	@Test
	void toolcallbackEnabledIsExposedThroughMetadataOnly() throws Exception {
		assertExposed("spring.ai.mcp.client.toolcallback.enabled", true);
	}

}
