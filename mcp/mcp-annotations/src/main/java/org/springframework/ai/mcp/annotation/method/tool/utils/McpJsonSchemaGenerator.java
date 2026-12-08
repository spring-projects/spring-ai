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

package org.springframework.ai.mcp.annotation.method.tool.utils;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.github.victools.jsonschema.generator.Module;
import com.github.victools.jsonschema.generator.Option;
import com.github.victools.jsonschema.generator.OptionPreset;
import com.github.victools.jsonschema.generator.SchemaGenerator;
import com.github.victools.jsonschema.generator.SchemaGeneratorConfig;
import com.github.victools.jsonschema.generator.SchemaGeneratorConfigBuilder;
import com.github.victools.jsonschema.generator.SchemaVersion;
import com.github.victools.jsonschema.module.jackson.JacksonOption;
import com.github.victools.jsonschema.module.jackson.JacksonSchemaModule;
import com.github.victools.jsonschema.module.swagger2.Swagger2Module;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.server.McpAsyncServerExchange;
import io.modelcontextprotocol.server.McpSyncServerExchange;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.util.Assert;
import io.modelcontextprotocol.util.Utils;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import org.springframework.ai.mcp.annotation.McpMeta;
import org.springframework.ai.mcp.annotation.McpProgressToken;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.ai.mcp.annotation.common.ModernMethodSupport;
import org.springframework.ai.mcp.annotation.context.McpAsyncRequestContext;
import org.springframework.ai.mcp.annotation.context.McpSyncRequestContext;
import org.springframework.ai.model.KotlinModule;
import org.springframework.ai.util.JacksonUtils;
import org.springframework.ai.util.json.schema.JsonSchemaGenerator.SchemaOption;
import org.springframework.ai.util.json.schema.JsonSchemaUtils;
import org.springframework.core.KotlinDetector;
import org.springframework.core.Nullness;
import org.springframework.util.ClassUtils;
import org.springframework.util.ConcurrentReferenceHashMap;

public final class McpJsonSchemaGenerator {

	private static final boolean PROPERTY_REQUIRED_BY_DEFAULT = true;

	/**
	 * Schema generator for method parameter types. Used by
	 * {@link #generateForMethodInput} to produce per-parameter schema nodes. Configured
	 * with {@link McpSpringAiSchemaModule} so that {@code @McpToolParam} annotations on
	 * method parameters are honoured, and without the schema-version indicator so that
	 * each node does not carry a redundant {@code $schema} field.
	 */
	private static final SchemaGenerator SUBTYPE_SCHEMA_GENERATOR;

	private static final Map<Method, String> methodSchemaCache = new ConcurrentReferenceHashMap<>(256);

	private static final Map<Type, String> typeSchemaCache = new ConcurrentReferenceHashMap<>(256);

	/*
	 * Initialize the subtype schema generator used for per-parameter schema nodes.
	 * Type-level schema generation (generateFromType / generateFromClass) is delegated to
	 * spring-ai-model's JsonSchemaGenerator.
	 */
	static {
		Module jacksonModule = new JacksonSchemaModule(JacksonOption.RESPECT_JSONPROPERTY_REQUIRED);
		Module openApiModule = new Swagger2Module();
		Module springAiSchemaModule = PROPERTY_REQUIRED_BY_DEFAULT ? new McpSpringAiSchemaModule()
				: new McpSpringAiSchemaModule(McpSpringAiSchemaModule.Option.PROPERTY_REQUIRED_FALSE_BY_DEFAULT);

		SchemaGeneratorConfigBuilder subtypeConfigBuilder = new SchemaGeneratorConfigBuilder(
				SchemaVersion.DRAFT_2020_12, OptionPreset.PLAIN_JSON)
			.with(jacksonModule)
			.with(openApiModule)
			.with(springAiSchemaModule)
			.with(Option.EXTRA_OPEN_API_FORMAT_VALUES)
			.with(Option.STANDARD_FORMATS)
			.with(Option.PLAIN_DEFINITION_KEYS)
			.without(Option.SCHEMA_VERSION_INDICATOR);

		if (KotlinDetector.isKotlinReflectPresent()) {
			subtypeConfigBuilder.with(new KotlinModule());
		}

		SchemaGeneratorConfig subtypeConfig = subtypeConfigBuilder.build();

		SUBTYPE_SCHEMA_GENERATOR = new SchemaGenerator(subtypeConfig);
	}

	private McpJsonSchemaGenerator() {
	}

	public static String generateForMethodInput(Method method) {
		Assert.notNull(method, "method cannot be null");
		return methodSchemaCache.computeIfAbsent(method, McpJsonSchemaGenerator::internalGenerateFromMethodArguments);
	}

	private static String internalGenerateFromMethodArguments(Method method) {
		// Check if method has CallToolRequest parameter
		boolean hasCallToolRequestParam = Arrays.stream(method.getParameterTypes())
			.anyMatch(type -> CallToolRequest.class.isAssignableFrom(type)
					|| io.modelcontextprotocol.modern.McpSchema.CallToolRequest.class.isAssignableFrom(type));

		// If method has CallToolRequest, return minimal schema unless there are other
		// non-infrastructure parameters alongside it.
		if (hasCallToolRequestParam) {
			boolean hasOtherParams = Arrays.stream(method.getParameters()).anyMatch(param -> {
				Class<?> type = param.getType();
				return !McpSyncRequestContext.class.isAssignableFrom(type)
						&& !McpAsyncRequestContext.class.isAssignableFrom(type)
						&& !CallToolRequest.class.isAssignableFrom(type)
						&& !McpSyncServerExchange.class.isAssignableFrom(type)
						&& !McpAsyncServerExchange.class.isAssignableFrom(type)
						&& !McpTransportContext.class.isAssignableFrom(type) && !isModernInfrastructureType(type)
						&& !param.isAnnotationPresent(McpProgressToken.class) && !McpMeta.class.isAssignableFrom(type);
			});

			if (!hasOtherParams) {
				ObjectNode schema = JacksonUtils.getDefaultJsonMapper().createObjectNode();
				schema.put("type", "object");
				schema.putObject("properties");
				schema.putArray("required");
				return schema.toPrettyString();
			}
		}

		ObjectNode schema = JacksonUtils.getDefaultJsonMapper().createObjectNode();
		schema.put("$schema", SchemaVersion.DRAFT_2020_12.getIdentifier());
		schema.put("type", "object");
		ObjectNode defs = schema.putObject("$defs");

		ObjectNode properties = schema.putObject("properties");
		List<String> required = new ArrayList<>();

		for (int i = 0; i < method.getParameterCount(); i++) {
			Parameter parameter = method.getParameters()[i];
			String parameterName = parameter.getName();
			Type parameterType = method.getGenericParameterTypes()[i];

			// Skip parameters annotated with @McpProgressToken
			if (parameter.isAnnotationPresent(McpProgressToken.class)) {
				continue;
			}

			// Skip McpMeta parameters
			if (parameterType instanceof Class<?> parameterClass && McpMeta.class.isAssignableFrom(parameterClass)) {
				continue;
			}

			// Skip MCP infrastructure parameter types
			if (parameterType instanceof Class<?> parameterClass
					&& (ClassUtils.isAssignable(McpSyncRequestContext.class, parameterClass)
							|| ClassUtils.isAssignable(McpAsyncRequestContext.class, parameterClass)
							|| ClassUtils.isAssignable(McpSyncServerExchange.class, parameterClass)
							|| ClassUtils.isAssignable(McpAsyncServerExchange.class, parameterClass)
							|| ClassUtils.isAssignable(McpTransportContext.class, parameterClass)
							|| ClassUtils.isAssignable(CallToolRequest.class, parameterClass)
							|| isModernInfrastructureType(parameterClass))) {
				continue;
			}

			// A Kotlin suspend function carries a synthetic trailing Continuation
			// parameter that is not part of the tool contract and must not appear in
			// the generated schema.
			if (KotlinDetector.isSuspendingFunction(method) && i == method.getParameterCount() - 1) {
				continue;
			}

			if (isMethodParameterRequired(method, i)) {
				required.add(parameterName);
			}
			ObjectNode parameterNode = SUBTYPE_SCHEMA_GENERATOR.generateSchema(parameterType);
			// victools generates self-contained schemas where $defs and the $ref
			// pointers into them are rooted at the sub-schema. Inlining the
			// sub-schema under properties.<paramName> re-parents existing
			// "#/$defs/<Name>" refs to the outer root, leaving them unresolvable.
			// Hoist $defs to the outer root so those refs resolve again.
			JsonSchemaUtils.hoistDefsToRoot(schema, parameterNode);
			String parameterDescription = getMethodParameterDescription(method, i);
			if (Utils.hasText(parameterDescription)) {
				parameterNode.put("description", parameterDescription);
			}
			McpToolParam toolParam = parameter.getAnnotation(McpToolParam.class);
			if (toolParam != null && toolParam.header()) {
				if (!isHeaderMirrorable(parameterNode.get("type"))) {
					throw new IllegalArgumentException(
							"@McpToolParam(header = true) is only allowed on parameters whose schema type is "
									+ "string, integer or boolean: " + parameterName + " of " + method.getName()
									+ " is " + parameter.getType().getName());
				}
				parameterNode.put(X_MCP_HEADER, parameterName);
			}
			applyParameterSchemaConstraints(parameter, parameterNode);
			properties.set(parameterName, parameterNode);
		}

		if (defs.isEmpty()) {
			schema.remove("$defs");
		}

		var requiredArray = schema.putArray("required");
		required.forEach(requiredArray::add);

		return schema.toPrettyString();
	}

	/**
	 * Generate a JSON Schema for a class type. Delegates to
	 * {@link org.springframework.ai.util.json.schema.JsonSchemaGenerator#generateForType}.
	 * @param clazz the class to generate a schema for
	 * @return the JSON Schema as a string
	 */
	public static String generateFromClass(Class<?> clazz) {
		Assert.notNull(clazz, "clazz cannot be null");
		return typeSchemaCache.computeIfAbsent(clazz, McpJsonSchemaGenerator::internalGenerateFromType);
	}

	/**
	 * Generate a JSON Schema for a generic type. Delegates to
	 * {@link org.springframework.ai.util.json.schema.JsonSchemaGenerator#generateForType}.
	 * @param type the type to generate a schema for
	 * @return the JSON Schema as a string
	 */
	public static String generateFromType(Type type) {
		Assert.notNull(type, "type cannot be null");
		return typeSchemaCache.computeIfAbsent(type, McpJsonSchemaGenerator::internalGenerateFromType);
	}

	private static String internalGenerateFromType(Type type) {
		return org.springframework.ai.util.json.schema.JsonSchemaGenerator.generateForType(type,
				SchemaOption.ALLOW_ADDITIONAL_PROPERTIES_BY_DEFAULT);
	}

	/**
	 * Check if a method has a CallToolRequest parameter.
	 * @param method The method to check
	 * @return true if the method has a CallToolRequest parameter, false otherwise
	 */
	public static boolean hasCallToolRequestParameter(Method method) {
		return Arrays.stream(method.getParameterTypes())
			.anyMatch(type -> CallToolRequest.class.isAssignableFrom(type)
					|| io.modelcontextprotocol.modern.McpSchema.CallToolRequest.class.isAssignableFrom(type));
	}

	/**
	 * Parameter types injected by the 2026-07-28 ("modern") server callbacks rather than
	 * bound from the tool arguments.
	 */
	private static boolean isModernInfrastructureType(Class<?> type) {
		return ModernMethodSupport.isInfrastructureParameter(type,
				io.modelcontextprotocol.modern.McpSchema.CallToolRequest.class);
	}

	/**
	 * Schema keyword of the 2026-07-28 revision that asks Streamable HTTP clients to
	 * mirror a parameter into an HTTP header.
	 */
	private static final String X_MCP_HEADER = "x-mcp-header";

	// Decided on the generated schema rather than the Java type, so that enums and other
	// types that map to a plain string or integer qualify. A nullable type is an array.
	private static boolean isHeaderMirrorable(@Nullable JsonNode type) {
		if (type == null) {
			return false;
		}
		if (type.isArray()) {
			for (JsonNode candidate : type) {
				if (isHeaderMirrorable(candidate)) {
					return true;
				}
			}
			return false;
		}
		String name = type.asString();
		return "string".equals(name) || "integer".equals(name) || "boolean".equals(name);
	}

	/**
	 * Applies value constraints from a parameter-level {@code @Schema} or
	 * {@code @ArraySchema}. victools only sees those annotations on types and fields, so
	 * the same rules on a method parameter are otherwise dropped. Description and
	 * requiredness are applied separately.
	 */
	private static void applyParameterSchemaConstraints(Parameter parameter, ObjectNode parameterNode) {
		Schema schemaAnnotation = parameter.getAnnotation(Schema.class);
		if (schemaAnnotation != null) {
			applySchemaConstraints(schemaAnnotation, parameterNode);
		}
		ArraySchema arraySchema = parameter.getAnnotation(ArraySchema.class);
		if (arraySchema == null) {
			return;
		}
		if (arraySchema.minItems() != Integer.MAX_VALUE) {
			parameterNode.put("minItems", arraySchema.minItems());
		}
		if (arraySchema.maxItems() != Integer.MIN_VALUE) {
			parameterNode.put("maxItems", arraySchema.maxItems());
		}
		if (arraySchema.uniqueItems()) {
			parameterNode.put("uniqueItems", true);
		}
		JsonNode itemsNode = parameterNode.get("items");
		if (itemsNode instanceof ObjectNode itemsObject) {
			applySchemaConstraints(arraySchema.schema(), itemsObject);
			applySchemaConstraints(arraySchema.items(), itemsObject);
		}
	}

	private static void applySchemaConstraints(Schema schemaAnnotation, ObjectNode node) {
		if (schemaAnnotation == null) {
			return;
		}
		if (Utils.hasText(schemaAnnotation.minimum())) {
			putNumericConstraint(node, "minimum", schemaAnnotation.minimum(), schemaAnnotation.exclusiveMinimum(),
					"exclusiveMinimum");
		}
		if (Utils.hasText(schemaAnnotation.maximum())) {
			putNumericConstraint(node, "maximum", schemaAnnotation.maximum(), schemaAnnotation.exclusiveMaximum(),
					"exclusiveMaximum");
		}
		if (schemaAnnotation.minLength() > 0) {
			node.put("minLength", schemaAnnotation.minLength());
		}
		if (schemaAnnotation.maxLength() < Integer.MAX_VALUE) {
			node.put("maxLength", schemaAnnotation.maxLength());
		}
		if (Utils.hasText(schemaAnnotation.pattern())) {
			node.put("pattern", schemaAnnotation.pattern());
		}
		if (Utils.hasText(schemaAnnotation.format())) {
			node.put("format", schemaAnnotation.format());
		}
		if (schemaAnnotation.allowableValues().length > 0) {
			var enumArray = node.putArray("enum");
			for (String value : schemaAnnotation.allowableValues()) {
				enumArray.add(value);
			}
		}
		if (Utils.hasText(schemaAnnotation.defaultValue())) {
			node.put("default", schemaAnnotation.defaultValue());
		}
		if (schemaAnnotation.multipleOf() > 0) {
			node.put("multipleOf", schemaAnnotation.multipleOf());
		}
		if (schemaAnnotation.nullable()) {
			makeNullable(node);
		}
	}

	private static void putNumericConstraint(ObjectNode node, String inclusiveKeyword, String value, boolean exclusive,
			String exclusiveKeyword) {
		try {
			double parsed = Double.parseDouble(value);
			if (exclusive) {
				node.put(exclusiveKeyword, parsed);
			}
			else {
				node.put(inclusiveKeyword, parsed);
			}
		}
		catch (NumberFormatException ignored) {
			// Ignore a non-numeric bound rather than emitting an invalid schema keyword.
		}
	}

	private static void makeNullable(ObjectNode node) {
		JsonNode typeNode = node.get("type");
		if (typeNode == null || typeNode.isNull()) {
			return;
		}
		if (typeNode.isArray()) {
			for (JsonNode candidate : typeNode) {
				if ("null".equals(candidate.asString())) {
					return;
				}
			}
			((ArrayNode) typeNode).add("null");
			return;
		}
		var types = node.putArray("type");
		types.add(typeNode.asString());
		types.add("null");
	}

	private static boolean isMethodParameterRequired(Method method, int index) {
		Parameter parameter = method.getParameters()[index];

		var toolParamAnnotation = parameter.getAnnotation(McpToolParam.class);
		if (toolParamAnnotation != null) {
			return toolParamAnnotation.required();
		}

		var propertyAnnotation = parameter.getAnnotation(JsonProperty.class);
		if (propertyAnnotation != null) {
			return propertyAnnotation.required();
		}

		var schemaAnnotation = parameter.getAnnotation(Schema.class);
		if (schemaAnnotation != null) {
			return schemaAnnotation.requiredMode() == Schema.RequiredMode.REQUIRED
					|| schemaAnnotation.requiredMode() == Schema.RequiredMode.AUTO || schemaAnnotation.required();
		}

		if (Nullness.forParameter(parameter) == Nullness.NULLABLE) {
			return false;
		}

		return PROPERTY_REQUIRED_BY_DEFAULT;
	}

	private static @Nullable String getMethodParameterDescription(Method method, int index) {
		Parameter parameter = method.getParameters()[index];

		var toolParamAnnotation = parameter.getAnnotation(McpToolParam.class);
		if (toolParamAnnotation != null && Utils.hasText(toolParamAnnotation.description())) {
			return toolParamAnnotation.description();
		}

		var jacksonAnnotation = parameter.getAnnotation(JsonPropertyDescription.class);
		if (jacksonAnnotation != null && Utils.hasText(jacksonAnnotation.value())) {
			return jacksonAnnotation.value();
		}

		var schemaAnnotation = parameter.getAnnotation(Schema.class);
		if (schemaAnnotation != null && Utils.hasText(schemaAnnotation.description())) {
			return schemaAnnotation.description();
		}

		return null;
	}

}
