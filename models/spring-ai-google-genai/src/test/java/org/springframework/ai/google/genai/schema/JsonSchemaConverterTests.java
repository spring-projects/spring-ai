/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.google.genai.schema;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for {@link JsonSchemaConverter}.
 *
 * @author Dan Dobrin
 * @author Christian Tzolov
 */
class JsonSchemaConverterTests {

	@Test
	void fromJsonShouldParseValidJson() {
		String json = "{\"type\":\"object\",\"properties\":{\"name\":{\"type\":\"string\"}}}";
		ObjectNode result = JsonSchemaConverter.fromJson(json);

		assertThat(result.get("type").asString()).isEqualTo("object");
		assertThat(result.get("properties").get("name").get("type").asString()).isEqualTo("string");
	}

	@Test
	void fromJsonShouldThrowOnInvalidJson() {
		String invalidJson = "{invalid:json}";
		assertThatThrownBy(() -> JsonSchemaConverter.fromJson(invalidJson)).isInstanceOf(RuntimeException.class)
			.hasMessageContaining("Failed to parse JSON");
	}

	@Test
	void convertToOpenApiSchemaShouldThrowOnNullInput() {
		assertThatThrownBy(() -> JsonSchemaConverter.convertToOpenApiSchema(null))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessage("JSON Schema node must not be null");
	}

	@Test
	void convertToOpenApiSchemaShouldRejectDefs() {
		String json = """
				{
					"$defs": {
						"myDef": {
							"type": "string"
						}
					},
					"type": "object"
				}
				""";
		ObjectNode schema = JsonSchemaConverter.fromJson(json);

		assertThatThrownBy(() -> JsonSchemaConverter.convertToOpenApiSchema(schema))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessage("Google's Structured Output schema doesn't support $defs property");
	}

	@Test
	void fromJsonShouldHandleEmptyObject() {
		String json = "{}";
		ObjectNode result = JsonSchemaConverter.fromJson(json);

		assertThat(result).isNotNull();
		assertThat(result.size()).isEqualTo(0);
	}

	@Test
	void fromJsonShouldHandleEmptyString() {
		assertThatThrownBy(() -> JsonSchemaConverter.fromJson("")).isInstanceOf(RuntimeException.class)
			.hasMessageContaining("Failed to parse JSON");
	}

	@Test
	void fromJsonShouldHandleNullInput() {
		assertThatThrownBy(() -> JsonSchemaConverter.fromJson(null)).isInstanceOf(RuntimeException.class);
	}

	@Test
	void shouldHandleBooleanAdditionalProperties() {
		String json = """
				{
					"type": "object",
					"additionalProperties": true
				}
				""";
		ObjectNode result = JsonSchemaConverter.convertToOpenApiSchema(JsonSchemaConverter.fromJson(json));
		assertThat(result.get("additionalProperties").asBoolean()).isTrue();
	}

	@Test
	void shouldHandleEnumProperty() {
		String json = """
				{
					"type": "string",
					"enum": ["a", "b", "c"]
				}
				""";
		ObjectNode result = JsonSchemaConverter.convertToOpenApiSchema(JsonSchemaConverter.fromJson(json));
		assertThat(result.get("enum")).isNotNull();
		assertThat(result.get("enum").get(0).asString()).isEqualTo("a");
		assertThat(result.get("enum").get(1).asString()).isEqualTo("b");
		assertThat(result.get("enum").get(2).asString()).isEqualTo("c");
	}

	@Test
	void shouldHandleOpenApiSpecificProperties() {
		String json = """
				{
					"type": "string",
					"nullable": true,
					"readOnly": true,
					"writeOnly": false,
					"description": {"propertyName": "type"}
				}
				""";
		ObjectNode result = JsonSchemaConverter.convertToOpenApiSchema(JsonSchemaConverter.fromJson(json));
		assertThat(result.get("nullable").asBoolean()).isTrue();
		assertThat(result.get("readOnly").asBoolean()).isTrue();
		assertThat(result.get("writeOnly").asBoolean()).isFalse();
		assertThat(result.get("description").get("propertyName").asString()).isEqualTo("type");
	}

	@Nested
	class SchemaConversionTests {

		@Test
		void shouldConvertBasicSchema() {
			String json = """
					{
						"type": "object",
						"properties": {
							"name": {
								"type": "string",
								"description": "The name property"
							}
						},
						"required": ["name"]
					}
					""";

			ObjectNode result = JsonSchemaConverter.convertToOpenApiSchema(JsonSchemaConverter.fromJson(json));

			assertThat(result.get("openapi").asString()).isEqualTo("3.0.0");
			assertThat(result.get("type").asString()).isEqualTo("object");
			assertThat(result.get("properties").get("name").get("type").asString()).isEqualTo("string");
			assertThat(result.get("properties").get("name").get("description").asString())
				.isEqualTo("The name property");
			assertThat(result.get("required").get(0).asString()).isEqualTo("name");
		}

		@Test
		void shouldHandleArrayTypes() {
			String json = """
					{
						"type": "object",
						"properties": {
							"tags": {
								"type": "array",
								"items": {
									"type": "string"
								}
							}
						}
					}
					""";

			ObjectNode result = JsonSchemaConverter.convertToOpenApiSchema(JsonSchemaConverter.fromJson(json));

			assertThat(result.get("properties").get("tags").get("type").asString()).isEqualTo("array");
			assertThat(result.get("properties").get("tags").get("items").get("type").asString()).isEqualTo("string");
		}

		@Test
		void shouldHandleNullableTypes() {
			String json = """
					{
						"type": "object",
						"properties": {
							"nickname": {
								"type": ["string", "null"]
							}
						}
					}
					""";

			ObjectNode result = JsonSchemaConverter.convertToOpenApiSchema(JsonSchemaConverter.fromJson(json));

			assertThat(result.get("properties").get("nickname").get("type").asString()).isEqualTo("string");
			assertThat(result.get("properties").get("nickname").get("nullable").asBoolean()).isTrue();
		}

		@Test
		void shouldHandleAdditionalProperties() {
			String json = """
					{
						"type": "object",
						"additionalProperties": {
							"type": "string"
						}
					}
					""";

			ObjectNode result = JsonSchemaConverter.convertToOpenApiSchema(JsonSchemaConverter.fromJson(json));

			assertThat(result.get("additionalProperties").get("type").asString()).isEqualTo("string");
		}

		@Test
		void shouldHandleCombiningSchemas() {
			String json = """
					{
						"type": "object",
						"allOf": [
							{"type": "object", "properties": {"name": {"type": "string"}}},
							{"type": "object", "properties": {"age": {"type": "integer"}}}
						]
					}
					""";

			ObjectNode result = JsonSchemaConverter.convertToOpenApiSchema(JsonSchemaConverter.fromJson(json));

			assertThat(result.get("allOf")).isNotNull();
			assertThat(result.get("allOf").isArray()).isTrue();
			assertThat(result.get("allOf").size()).isEqualTo(2);
		}

		@ParameterizedTest
		@ValueSource(strings = { "allOf", "anyOf", "oneOf" })
		void shouldConvertSchemasInsideCombiners(String combiner) {
			String json = """
					{
						"%s": [
							{"type": "object", "properties": {"id": {"type": ["string", "null"]}}},
							{"type": ["integer", "null"]}
						]
					}
					""".formatted(combiner);

			ObjectNode result = JsonSchemaConverter.convertToOpenApiSchema(JsonSchemaConverter.fromJson(json));

			JsonNode id = result.get(combiner).get(0).get("properties").get("id");
			assertThat(id.get("type").asString()).isEqualTo("string");
			assertThat(id.get("nullable").asBoolean()).isTrue();
			assertThat(result.get(combiner).get(1).get("type").asString()).isEqualTo("integer");
			assertThat(result.get(combiner).get(1).get("nullable").asBoolean()).isTrue();
		}

		@Test
		void shouldKeepNullTypeInsideCombiners() {
			String json = """
					{
						"anyOf": [
							{"type": "string"},
							{"type": "null"}
						]
					}
					""";

			ObjectNode result = JsonSchemaConverter.convertToOpenApiSchema(JsonSchemaConverter.fromJson(json));

			assertThat(result.get("anyOf").size()).isEqualTo(2);
			assertThat(result.get("anyOf").get(0).get("type").asString()).isEqualTo("string");
			assertThat(result.get("anyOf").get(1).get("type").asString()).isEqualTo("null");
		}

		@Test
		void shouldCopySizeLimitsTitleAndPropertyOrdering() {
			String json = """
					{
						"type": "object",
						"title": "Order",
						"minProperties": 1,
						"maxProperties": 2,
						"propertyOrdering": ["ids", "note"],
						"properties": {
							"ids": {"type": "array", "minItems": 1, "maxItems": 10, "items": {"type": "string"}},
							"note": {"type": "string"}
						}
					}
					""";

			ObjectNode result = JsonSchemaConverter.convertToOpenApiSchema(JsonSchemaConverter.fromJson(json));

			assertThat(result.get("title").asString()).isEqualTo("Order");
			assertThat(result.get("minProperties").asInt()).isEqualTo(1);
			assertThat(result.get("maxProperties").asInt()).isEqualTo(2);
			assertThat(result.get("propertyOrdering").size()).isEqualTo(2);
			assertThat(result.get("properties").get("ids").get("minItems").asInt()).isEqualTo(1);
			assertThat(result.get("properties").get("ids").get("maxItems").asInt()).isEqualTo(10);
		}

		@Test
		void shouldCopyCommonProperties() {
			String json = """
					{
						"type": "string",
						"format": "email",
						"description": "Email address",
						"minLength": 5,
						"maxLength": 100,
						"pattern": "^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\\\.[a-zA-Z]{2,}$",
						"example": "user@example.com",
						"deprecated": false
					}
					""";

			ObjectNode result = JsonSchemaConverter.convertToOpenApiSchema(JsonSchemaConverter.fromJson(json));

			assertThat(result.get("type").asString()).isEqualTo("string");
			assertThat(result.get("format").asString()).isEqualTo("email");
			assertThat(result.get("description").asString()).isEqualTo("Email address");
			assertThat(result.get("minLength").asInt()).isEqualTo(5);
			assertThat(result.get("maxLength").asInt()).isEqualTo(100);
			assertThat(result.get("pattern").asString()).isEqualTo("^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$");
			assertThat(result.get("example").asString()).isEqualTo("user@example.com");
			assertThat(result.get("deprecated").asBoolean()).isFalse();
		}

		@Test
		void shouldHandleNestedObjects() {
			String json = """
					{
						"type": "object",
						"properties": {
							"user": {
								"type": "object",
								"properties": {
									"address": {
										"type": "object",
										"properties": {
											"street": {"type": "string"},
											"city": {"type": "string"}
										}
									}
								}
							}
						}
					}
					""";

			ObjectNode result = JsonSchemaConverter.convertToOpenApiSchema(JsonSchemaConverter.fromJson(json));

			assertThat(result.get("properties")
				.get("user")
				.get("properties")
				.get("address")
				.get("properties")
				.get("street")
				.get("type")
				.asString()).isEqualTo("string");
			assertThat(result.get("properties")
				.get("user")
				.get("properties")
				.get("address")
				.get("properties")
				.get("city")
				.get("type")
				.asString()).isEqualTo("string");
		}

	}

}
