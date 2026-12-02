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

package org.springframework.ai.util.json.schema;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.ObjectNode;

import org.springframework.ai.util.JacksonUtils;
import org.springframework.ai.util.JsonHelper;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JsonSchemaUtils}.
 *
 * @author Ilayaperumal Gopinathan
 */
class JsonSchemaUtilsTests {

	private static final JsonHelper jsonHelper = new JsonHelper();

	@Test
	void keepRecursiveDefinitionsScopedToTheirParameter() {
		String parameterName = "root/~ #";
		ObjectNode root = JacksonUtils.getDefaultJsonMapper().createObjectNode();
		ObjectNode parameter = jsonHelper.fromJson("""
				{
					"$defs": {
						"Branch": {"properties": {"back": {"$ref": "#/$defs/Back"}}},
						"Back": {"properties": {"parent": {"$ref": "#"}}}
					},
					"properties": {"branch": {"$ref": "#/$defs/Branch"}},
					"examples": [{"$ref": "#"}]
				}
				""", ObjectNode.class);

		ObjectNode properties = root.putObject("properties");
		ObjectNode other = parameter.deepCopy();
		other.withObjectProperty("properties").putObject("code").put("type", "integer");
		JsonSchemaUtils.resolveParameterReferences(root, "other", other, true);
		properties.set("other", other);
		JsonSchemaUtils.resolveParameterReferences(root, parameterName, parameter, true);
		properties.set(parameterName, parameter);

		String branchRef = parameter.at("/properties/branch/$ref").asString();
		String backRef = root.at(URI.create(branchRef).getFragment()).at("/properties/back/$ref").asString();
		String parentRef = root.at(URI.create(backRef).getFragment()).at("/properties/parent/$ref").asString();
		assertThat(root.at(URI.create(parentRef).getFragment())).isEqualTo(parameter);
		assertThat(parameter.at("/examples/0/$ref").asString()).isEqualTo("#");
	}

	/**
	 * Test that a schema with only "type": "object" and no "properties" field is
	 * normalized to include an empty "properties" field.
	 * <p>
	 * This scenario occurs when external MCP servers (like Claude Desktop) provide tool
	 * schemas for parameterless tools that don't include the "properties" field.
	 */
	@Test
	void testEnsureValidInputSchemaAddsPropertiesField() {
		// Simulate a schema from an external MCP server without "properties"
		String inputSchema = "{\"type\":\"object\",\"additionalProperties\":false}";

		String normalizedSchema = JsonSchemaUtils.ensureValidInputSchema(inputSchema);

		Map<String, Object> schemaMap = jsonHelper.fromJsonToMap(normalizedSchema);
		assertThat(schemaMap).isNotNull();
		assertThat(schemaMap).containsKey("type");
		assertThat(schemaMap.get("type")).isEqualTo("object");

		// The key assertion: verify that "properties" field was added
		assertThat(schemaMap).containsKey("properties");
		assertThat(schemaMap.get("properties")).isInstanceOf(Map.class);

		// For a parameterless tool, properties should be empty
		Map<String, Object> properties = (Map<String, Object>) schemaMap.get("properties");
		assertThat(properties).isEmpty();
	}

	/**
	 * Test that a schema without a "type" field is normalized to include both "type" and
	 * "properties" fields.
	 */
	@Test
	void testEnsureValidInputSchemaAddsTypeAndPropertiesFields() {
		// Simulate a minimal schema without "type"
		String inputSchema = "{\"additionalProperties\":false}";

		String normalizedSchema = JsonSchemaUtils.ensureValidInputSchema(inputSchema);

		Map<String, Object> schemaMap = jsonHelper.fromJsonToMap(normalizedSchema);
		assertThat(schemaMap).isNotNull();

		// Verify both "type" and "properties" were added
		assertThat(schemaMap).containsKey("type");
		assertThat(schemaMap.get("type")).isEqualTo("object");
		assertThat(schemaMap).containsKey("properties");
		assertThat(schemaMap.get("properties")).isInstanceOf(Map.class);
	}

	/**
	 * Test that an empty or null schema is normalized to a minimal valid schema.
	 */
	@Test
	void testEnsureValidInputSchemaWithEmptySchema() {
		String inputSchema = "{}";

		String normalizedSchema = JsonSchemaUtils.ensureValidInputSchema(inputSchema);

		Map<String, Object> schemaMap = jsonHelper.fromJsonToMap(normalizedSchema);
		assertThat(schemaMap).isNotNull();
		assertThat(schemaMap).containsKey("type");
		assertThat(schemaMap.get("type")).isEqualTo("object");
		assertThat(schemaMap).containsKey("properties");
		assertThat(schemaMap.get("properties")).isInstanceOf(Map.class);
	}

	/**
	 * Test that a schema with existing "properties" field is not modified.
	 */
	@Test
	void testEnsureValidInputSchemaPreservesExistingProperties() {
		// A properly formed schema with properties
		String inputSchema = "{\"type\":\"object\",\"properties\":{\"cityName\":{\"type\":\"string\"}}}";

		String normalizedSchema = JsonSchemaUtils.ensureValidInputSchema(inputSchema);

		Map<String, Object> schemaMap = jsonHelper.fromJsonToMap(normalizedSchema);
		assertThat(schemaMap).isNotNull();
		assertThat(schemaMap).containsKey("type");
		assertThat(schemaMap).containsKey("properties");

		// Verify existing properties are preserved
		Map<String, Object> properties = (Map<String, Object>) schemaMap.get("properties");
		assertThat(properties).isNotEmpty();
		assertThat(properties).containsKey("cityName");
	}

	/**
	 * Test that a schema with "type": "string" (not "object") is not modified.
	 */
	@Test
	void testEnsureValidInputSchemaWithNonObjectType() {
		String inputSchema = "{\"type\":\"string\"}";

		String normalizedSchema = JsonSchemaUtils.ensureValidInputSchema(inputSchema);

		Map<String, Object> schemaMap = jsonHelper.fromJsonToMap(normalizedSchema);
		assertThat(schemaMap).isNotNull();
		assertThat(schemaMap).containsKey("type");
		assertThat(schemaMap.get("type")).isEqualTo("string");

		// Properties field should not be added for non-object types
		assertThat(schemaMap).doesNotContainKey("properties");
	}

	/**
	 * Test that null or empty input returns a valid minimal schema.
	 */
	@Test
	void testEnsureValidInputSchemaWithNullInput() {
		String normalizedSchema = JsonSchemaUtils.ensureValidInputSchema(null);

		// Null input should be handled gracefully
		assertThat(normalizedSchema).isNull();
	}

	/**
	 * Test that blank input returns the input as-is.
	 */
	@Test
	void testEnsureValidInputSchemaWithBlankInput() {
		String normalizedSchema = JsonSchemaUtils.ensureValidInputSchema("");

		assertThat(normalizedSchema).isEmpty();
	}

	@Test
	void getJsonSchemaCanRunConcurrently() throws Exception {
		List<ObjectNode> schemas = generateConcurrently(() -> JsonSchemaUtils.getJsonSchema(OrderedStatement.class));

		assertThat(schemas).hasSize(240);
		assertThat(schemas).allSatisfy(schema -> assertThat(schema.toString()).contains("\"properties\""));

	}

	private static <T> List<T> generateConcurrently(Callable<T> generator) throws Exception {
		int threadCount = 12;
		int callCount = 240;
		ExecutorService executor = Executors.newFixedThreadPool(threadCount);
		CountDownLatch start = new CountDownLatch(1);
		try {
			List<Future<T>> futures = new ArrayList<>();
			for (int i = 0; i < callCount; i++) {
				futures.add(executor.submit(() -> {
					start.await();
					return generator.call();
				}));
			}
			start.countDown();
			List<T> schemas = new ArrayList<>();
			for (Future<T> future : futures) {
				schemas.add(future.get(30, TimeUnit.SECONDS));
			}
			return schemas;
		}
		finally {
			executor.shutdownNow();
		}
	}

	@JsonPropertyOrder({ "accountId", "accountName", "currency", "totals" })
	record OrderedStatement(@JsonProperty(required = true) String accountId,
			@JsonProperty(required = true) String accountName, String currency, Map<String, Double> totals) {

	}

}
