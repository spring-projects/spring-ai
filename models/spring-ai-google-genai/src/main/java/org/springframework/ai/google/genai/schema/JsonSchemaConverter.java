/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.google.genai.schema;

import java.util.Map;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

import org.springframework.ai.util.JacksonUtils;
import org.springframework.util.Assert;

/**
 * Utility class for converting JSON Schema to OpenAPI schema format.
 *
 * @author Christian Tzolov
 * @author Dan Dobrin
 * @author Sebastien Deleuze
 * @since 1.0.0
 */
public final class JsonSchemaConverter {

	private JsonSchemaConverter() {
		// Prevent instantiation
	}

	/**
	 * Parses a JSON string into an ObjectNode.
	 * @param jsonString The JSON string to parse
	 * @return ObjectNode containing the parsed JSON
	 * @throws RuntimeException if the JSON string cannot be parsed
	 */
	public static ObjectNode fromJson(String jsonString) {
		try {
			return (ObjectNode) JacksonUtils.getDefaultJsonMapper().readTree(jsonString);
		}
		catch (Exception e) {
			throw new RuntimeException("Failed to parse JSON: " + jsonString, e);
		}
	}

	/**
	 * Converts a JSON Schema ObjectNode to OpenAPI schema format.
	 * @param jsonSchemaNode The input JSON Schema as ObjectNode
	 * @return ObjectNode containing the OpenAPI schema
	 * @throws IllegalArgumentException if jsonSchemaNode is null
	 */
	public static ObjectNode convertToOpenApiSchema(ObjectNode jsonSchemaNode) {
		Assert.notNull(jsonSchemaNode, "JSON Schema node must not be null");
		Assert.isTrue(!jsonSchemaNode.has("$defs"), "Google's Structured Output schema doesn't support $defs property");

		try {
			// Convert to OpenAPI schema using our custom conversion logic
			ObjectNode openApiSchema = convertSchema(jsonSchemaNode,
					JacksonUtils.getDefaultJsonMapper().getNodeFactory());

			// Add OpenAPI-specific metadata
			if (!openApiSchema.has("openapi")) {
				openApiSchema.put("openapi", "3.0.0");
			}

			return openApiSchema;
		}
		catch (Exception e) {
			throw new IllegalStateException("Failed to convert JSON Schema to OpenAPI format: " + e.getMessage(), e);
		}
	}

	/**
	 * Copies common properties from source to target node.
	 * @param source The source ObjectNode containing JSON Schema properties
	 * @param target The target ObjectNode to copy properties to
	 */
	private static void copyCommonProperties(ObjectNode source, ObjectNode target) {
		Assert.notNull(source, "Source node must not be null");
		Assert.notNull(target, "Target node must not be null");
		String[] commonProperties = {
				// Core schema properties
				"format", "description", "default", "maximum", "minimum", "maxLength", "minLength", "pattern", "enum",
				"multipleOf", "uniqueItems", "minItems", "maxItems", "minProperties", "maxProperties", "title",
				// Gemini specific property
				"propertyOrdering",
				// OpenAPI specific properties
				"example", "deprecated", "readOnly", "writeOnly", "discriminator", "xml", "externalDocs" };

		for (String prop : commonProperties) {
			if (source.has(prop)) {
				target.set(prop, source.get(prop));
			}
		}
	}

	/**
	 * Handles JSON Schema specific attributes and converts them to OpenAPI format.
	 * @param source The source ObjectNode containing JSON Schema
	 * @param target The target ObjectNode to store OpenAPI schema
	 * @param factory The JsonNodeFactory to create new nodes
	 */
	private static void handleJsonSchemaSpecifics(ObjectNode source, ObjectNode target, JsonNodeFactory factory) {
		Assert.notNull(source, "Source node must not be null");
		Assert.notNull(target, "Target node must not be null");
		Assert.notNull(factory, "JsonNodeFactory must not be null");

		// Handle nullable types
		JsonNode typeNode = source.get("type");
		boolean nullable = false;
		if (typeNode != null) {
			if (typeNode.isArray()) {
				ArrayNode nonNullTypes = factory.arrayNode();
				for (JsonNode typeValue : typeNode) {
					if (typeValue.isString() && "null".equals(typeValue.asString())) {
						nullable = true;
					}
					else {
						nonNullTypes.add(typeValue);
					}
				}
				if (nonNullTypes.size() == 1) {
					target.set("type", nonNullTypes.get(0));
				}
				else if (nonNullTypes.size() > 1) {
					target.set("type", nonNullTypes);
				}
			}
			else if (typeNode.isString() && "null".equals(typeNode.asString())) {
				nullable = true;
			}
			else {
				target.set("type", typeNode);
			}
		}
		if (source.has("nullable")) {
			target.set("nullable", source.get("nullable"));
		}
		if (nullable) {
			target.put("nullable", true);
		}

		// Handle properties
		if (source.has("properties")) {
			ObjectNode properties = target.putObject("properties");
			var fields = source.get("properties").properties();
			for (Map.Entry<String, JsonNode> entry : fields) {
				if (entry.getValue() instanceof ObjectNode) {
					properties.set(entry.getKey(), convertSchema((ObjectNode) entry.getValue(),
							JacksonUtils.getDefaultJsonMapper().getNodeFactory()));
				}
			}
		}

		// Handle required array
		if (source.has("required")) {
			target.set("required", source.get("required"));
		}

		// Convert JSON Schema specific attributes to OpenAPI equivalents
		if (source.has("additionalProperties")) {
			JsonNode additionalProps = source.get("additionalProperties");
			if (additionalProps.isBoolean()) {
				target.put("additionalProperties", additionalProps.asBoolean());
			}
			else if (additionalProps.isObject()) {
				target.set("additionalProperties", convertSchema((ObjectNode) additionalProps,
						JacksonUtils.getDefaultJsonMapper().getNodeFactory()));
			}
		}

		// Handle arrays
		if (source.has("items")) {
			JsonNode items = source.get("items");
			if (items.isObject()) {
				target.set("items",
						convertSchema((ObjectNode) items, JacksonUtils.getDefaultJsonMapper().getNodeFactory()));
			}
		}

		// Handle allOf, anyOf, oneOf
		String[] combiners = { "allOf", "anyOf", "oneOf" };
		for (String combiner : combiners) {
			if (source.has(combiner)) {
				JsonNode combinerNode = source.get(combiner);
				if (combinerNode.isArray()) {
					ArrayNode convertedSchemas = target.putArray(combiner);
					for (JsonNode schema : combinerNode) {
						convertedSchemas.add(convertCombinedSchema(schema, factory));
					}
				}
			}
		}
	}

	/**
	 * Converts a schema listed in {@code allOf}, {@code anyOf} or {@code oneOf}. A
	 * {@code null} type is kept as is, since it is one of the alternatives and has no
	 * other type to mark as nullable.
	 */
	private static JsonNode convertCombinedSchema(JsonNode schema, JsonNodeFactory factory) {
		if (!(schema instanceof ObjectNode objectSchema)) {
			return schema;
		}
		JsonNode type = objectSchema.get("type");
		if (type != null && type.isString() && "null".equals(type.asString())) {
			return schema;
		}
		return convertSchema(objectSchema, factory);
	}

	/**
	 * Recursively converts a JSON Schema node to OpenAPI format.
	 * @param source The source ObjectNode containing JSON Schema
	 * @param factory The JsonNodeFactory to create new nodes
	 * @return The converted OpenAPI schema as ObjectNode
	 */
	private static ObjectNode convertSchema(ObjectNode source, JsonNodeFactory factory) {
		Assert.notNull(source, "Source node must not be null");
		Assert.notNull(factory, "JsonNodeFactory must not be null");

		ObjectNode converted = factory.objectNode();
		copyCommonProperties(source, converted);
		handleJsonSchemaSpecifics(source, converted, factory);
		return converted;
	}

}
