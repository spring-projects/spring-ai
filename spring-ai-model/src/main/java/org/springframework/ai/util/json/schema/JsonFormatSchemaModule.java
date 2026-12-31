/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.util.json.schema;

import com.fasterxml.classmate.ResolvedType;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.github.victools.jsonschema.generator.MemberScope;
import com.github.victools.jsonschema.generator.Module;
import com.github.victools.jsonschema.generator.SchemaGeneratorConfigBuilder;
import org.jspecify.annotations.Nullable;

/**
 * JSON Schema Generator Module that reflects {@link JsonFormat#shape()} on properties.
 * <p>
 * Without it, a property whose value is serialized as a different JSON type than its Java
 * type (for example a {@code BigDecimal} annotated with
 * {@code @JsonFormat(shape = JsonFormat.Shape.STRING)}) is described with the Java type,
 * so the generated schema does not match the serialized payload.
 *
 * @since 2.1.2
 */
public final class JsonFormatSchemaModule implements Module {

	@Override
	public void applyToConfigBuilder(SchemaGeneratorConfigBuilder builder) {
		builder.forFields().withTargetTypeOverrideResolver(this::resolveTargetType);
		builder.forMethods().withTargetTypeOverrideResolver(this::resolveTargetType);
	}

	private @Nullable ResolvedType resolveTargetType(MemberScope<?, ?> member) {
		JsonFormat format = member.getAnnotationConsideringFieldAndGetter(JsonFormat.class);
		if (format == null) {
			return null;
		}
		Class<?> targetType = switch (format.shape()) {
			case STRING -> String.class;
			case NUMBER, NUMBER_FLOAT -> Double.class;
			case NUMBER_INT -> Integer.class;
			case BOOLEAN -> Boolean.class;
			default -> null;
		};
		if (targetType == null) {
			return null;
		}
		return member.getContext().resolve(targetType);
	}

}
