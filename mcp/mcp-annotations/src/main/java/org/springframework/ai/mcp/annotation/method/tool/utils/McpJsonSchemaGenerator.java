/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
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
import com.github.victools.jsonschema.generator.FieldScope;
import com.github.victools.jsonschema.generator.Option;
import com.github.victools.jsonschema.generator.OptionPreset;
import com.github.victools.jsonschema.generator.SchemaGenerator;
import com.github.victools.jsonschema.generator.SchemaGeneratorConfigBuilder;
import com.github.victools.jsonschema.generator.SchemaVersion;
import com.github.victools.jsonschema.module.jackson.JacksonOption;
import com.github.victools.jsonschema.module.jackson.JacksonSchemaModule;
import com.github.victools.jsonschema.module.swagger2.Swagger2Module;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper;
import io.modelcontextprotocol.server.McpAsyncServerExchange;
import io.modelcontextprotocol.server.McpSyncServerExchange;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.util.Assert;
import io.modelcontextprotocol.util.Utils;
import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.introspect.BeanPropertyDefinition;
import tools.jackson.databind.json.JsonMapper;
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
import org.springframework.ai.util.json.schema.SpringAiSchemaModule;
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
	private static final SchemaGenerator SUBTYPE_SCHEMA_GENERATOR = createGenerator(null, false);

	private static final SchemaGenerator OUTPUT_SCHEMA_GENERATOR = createGenerator(null, true);

	private static final Map<Type, String> outputSchemaCache = new ConcurrentReferenceHashMap<>(256);

	private static final Map<Method, String> methodSchemaCache = new ConcurrentReferenceHashMap<>(256);

	private static final Map<Type, String> typeSchemaCache = new ConcurrentReferenceHashMap<>(256);

	private static SchemaGenerator createGenerator(@Nullable JsonMapper mapper, boolean output) {
		SchemaGeneratorConfigBuilder builder = new SchemaGeneratorConfigBuilder(SchemaVersion.DRAFT_2020_12,
				OptionPreset.PLAIN_JSON);
		JacksonOption[] options = output
				? new JacksonOption[] { JacksonOption.RESPECT_JSONPROPERTY_REQUIRED,
						JacksonOption.RESPECT_JSONPROPERTY_ORDER }
				: new JacksonOption[] { JacksonOption.RESPECT_JSONPROPERTY_REQUIRED };
		if (mapper != null) {
			builder.withObjectMapper(mapper).with(new JacksonSchemaModule(options) {
				@Override
				protected @Nullable String getPropertyNameOverrideBasedOnJsonNamingAnnotation(FieldScope field) {
					return getBeanDescriptionForClass(field.getDeclaringType()).findProperties()
						.stream()
						.filter(property -> property.getInternalName().equals(field.getDeclaredName()))
						.map(BeanPropertyDefinition::getName)
						.findFirst()
						.orElse(null);
				}
			});
		}
		else {
			builder.with(new JacksonSchemaModule(options));
		}
		builder.with(new Swagger2Module()).with(Option.EXTRA_OPEN_API_FORMAT_VALUES).with(Option.PLAIN_DEFINITION_KEYS);
		if (output) {
			builder.with(new SpringAiSchemaModule(SpringAiSchemaModule.Option.ALLOW_NULL_FOR_REFERENCE_PROPERTIES))
				.with(Option.NULLABLE_ARRAY_ITEMS_ALLOWED);
		}
		else {
			builder.with(new McpSpringAiSchemaModule())
				.with(Option.STANDARD_FORMATS)
				.without(Option.SCHEMA_VERSION_INDICATOR);
		}
		if (KotlinDetector.isKotlinReflectPresent()) {
			builder.with(new KotlinModule());
		}
		return new SchemaGenerator(builder.build());
	}

	private static @Nullable JsonMapper namingMapper(McpJsonMapper mapper) {
		if (mapper instanceof JacksonMcpJsonMapper jackson
				&& jackson.getJsonMapper().serializationConfig().getPropertyNamingStrategy() != null) {
			return jackson.getJsonMapper();
		}
		return null;
	}

	private McpJsonSchemaGenerator() {
	}

	public static String generateForMethodInput(Method method) {
		Assert.notNull(method, "method cannot be null");
		return methodSchemaCache.computeIfAbsent(method,
				key -> internalGenerateFromMethodArguments(key, SUBTYPE_SCHEMA_GENERATOR));
	}

	/**
	 * Generate the input schema with the server's JSON property names.
	 * @since 2.1.2
	 */
	public static String generateForMethodInput(Method method, McpJsonMapper mapper) {
		JsonMapper custom = namingMapper(mapper);
		// Mapper-specific names cannot be shared in the method-only cache.
		return custom == null ? generateForMethodInput(method)
				: internalGenerateFromMethodArguments(method, createGenerator(custom, false));
	}

	/**
	 * Generate the output schema with the server's JSON property names.
	 * @since 2.1.2
	 */
	public static String generateOutputSchema(Type type, McpJsonMapper mapper) {
		JsonMapper custom = namingMapper(mapper);
		if (custom != null) {
			return createGenerator(custom, true).generateSchema(type).toPrettyString();
		}
		return outputSchemaCache.computeIfAbsent(type, key -> {
			synchronized (OUTPUT_SCHEMA_GENERATOR) {
				return OUTPUT_SCHEMA_GENERATOR.generateSchema(key).toPrettyString();
			}
		});
	}

	private static String internalGenerateFromMethodArguments(Method method, SchemaGenerator generator) {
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
			ObjectNode parameterNode;
			synchronized (generator) {
				parameterNode = generator.generateSchema(parameterType);
			}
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
