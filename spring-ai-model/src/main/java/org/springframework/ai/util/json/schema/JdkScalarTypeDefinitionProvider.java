/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.util.json.schema;

import java.util.Currency;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;

import com.fasterxml.classmate.ResolvedType;
import com.github.victools.jsonschema.generator.CustomDefinition;
import com.github.victools.jsonschema.generator.CustomDefinitionProviderV2;
import com.github.victools.jsonschema.generator.SchemaGenerationContext;
import com.github.victools.jsonschema.generator.SchemaKeyword;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.node.ObjectNode;

/**
 * Describes JDK types that Jackson writes as a single JSON value the way Jackson writes
 * them. Without it the schema lists the Java fields of these types ({@code Locale},
 * {@code Currency}, {@code OptionalInt}) or an array of strings ({@code byte[]}), and
 * Jackson cannot read a value that follows such a schema.
 *
 * @author Ravi Meena
 */
final class JdkScalarTypeDefinitionProvider implements CustomDefinitionProviderV2 {

	@Override
	public @Nullable CustomDefinition provideCustomSchemaDefinition(ResolvedType javaType,
			SchemaGenerationContext context) {
		Class<?> type = javaType.getErasedType();
		if (type == byte[].class) {
			// Jackson writes byte[] as one Base64 string: OpenAPI format "byte".
			return new CustomDefinition(definition(context, SchemaKeyword.TAG_TYPE_STRING, false)
				.put(context.getKeyword(SchemaKeyword.TAG_FORMAT), "byte"));
		}
		if (type == Locale.class || type == Currency.class) {
			// Jackson writes these as their string form, e.g. "en-US" or "USD".
			return new CustomDefinition(definition(context, SchemaKeyword.TAG_TYPE_STRING, false));
		}
		if (type == OptionalInt.class) {
			return new CustomDefinition(definition(context, SchemaKeyword.TAG_TYPE_INTEGER, true)
				.put(context.getKeyword(SchemaKeyword.TAG_FORMAT), "int32"));
		}
		if (type == OptionalLong.class) {
			return new CustomDefinition(definition(context, SchemaKeyword.TAG_TYPE_INTEGER, true)
				.put(context.getKeyword(SchemaKeyword.TAG_FORMAT), "int64"));
		}
		if (type == OptionalDouble.class) {
			return new CustomDefinition(definition(context, SchemaKeyword.TAG_TYPE_NUMBER, true)
				.put(context.getKeyword(SchemaKeyword.TAG_FORMAT), "double"));
		}
		return null;
	}

	/**
	 * Like {@code Optional<T>}, an empty {@code OptionalInt} is written as {@code null},
	 * so the primitive optionals also accept {@code null}.
	 */
	private static ObjectNode definition(SchemaGenerationContext context, SchemaKeyword type, boolean nullable) {
		ObjectNode definition = context.getGeneratorConfig().createObjectNode();
		String typeKeyword = context.getKeyword(SchemaKeyword.TAG_TYPE);
		if (nullable) {
			definition.putArray(typeKeyword)
				.add(context.getKeyword(type))
				.add(context.getKeyword(SchemaKeyword.TAG_TYPE_NULL));
		}
		else {
			definition.put(typeKeyword, context.getKeyword(type));
		}
		return definition;
	}

}
