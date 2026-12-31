/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.util.json.schema;

import java.lang.reflect.AnnotatedArrayType;
import java.lang.reflect.AnnotatedType;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.stream.Stream;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.github.victools.jsonschema.generator.FieldScope;
import com.github.victools.jsonschema.generator.MemberScope;
import com.github.victools.jsonschema.generator.MethodScope;
import com.github.victools.jsonschema.generator.Module;
import com.github.victools.jsonschema.generator.SchemaGeneratorConfigBuilder;
import com.github.victools.jsonschema.generator.SchemaGeneratorConfigPart;
import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import org.springframework.core.KotlinDetector;
import org.springframework.core.Nullness;
import org.springframework.util.ReflectionUtils;

/**
 * Abstract base for JSON Schema Generator Modules in Spring AI.
 * <p>
 * Provides shared logic for description resolution and required-field determination,
 * delegating annotation-specific lookups to subclasses via
 * {@link #resolveToolParamDescription} and {@link #resolveToolParamRequired}.
 *
 * @author Thomas Vitale
 * @author Christian Tzolov
 * @since 1.0.0
 */
public abstract class AbstractSpringAiSchemaModule implements Module {

	private static final Map<Class<?>, Class<?>> OPTIONAL_NUMBERS = Map.of(OptionalInt.class, Integer.class,
			OptionalLong.class, Long.class, OptionalDouble.class, Double.class);

	private final boolean requiredByDefault;

	private final boolean allowNullReferences;

	protected AbstractSpringAiSchemaModule(Option... options) {
		this.requiredByDefault = Stream.of(options)
			.noneMatch(option -> option == Option.PROPERTY_REQUIRED_FALSE_BY_DEFAULT);
		this.allowNullReferences = Stream.of(options)
			.anyMatch(option -> option == Option.ALLOW_NULL_FOR_REFERENCE_PROPERTIES);
	}

	@Override
	public void applyToConfigBuilder(SchemaGeneratorConfigBuilder builder) {
		this.applyToConfigBuilder(builder.forFields());
		if (this.allowNullReferences) {
			builder.forFields().withNullableCheck(this::allowsNull).withTargetTypeOverridesResolver(field -> {
				Class<?> number = OPTIONAL_NUMBERS.get(field.getType().getErasedType());
				return number != null ? List.of(field.getContext().resolve(number)) : null;
			});
			builder.forMethods().withNullableCheck(this::allowsNull);
		}
	}

	private void applyToConfigBuilder(SchemaGeneratorConfigPart<FieldScope> configPart) {
		configPart.withDescriptionResolver(this::resolveDescription);
		configPart.withRequiredCheck(this::checkRequired);
	}

	/**
	 * Extract the description from the tool-param annotation for the given member, or
	 * return {@code null} if the annotation is absent or its description is blank.
	 */
	protected abstract @Nullable String resolveToolParamDescription(MemberScope<?, ?> member);

	/**
	 * Extract the required flag from the tool-param annotation for the given member, or
	 * return {@code null} if the annotation is absent.
	 */
	protected abstract @Nullable Boolean resolveToolParamRequired(MemberScope<?, ?> member);

	private @Nullable String resolveDescription(MemberScope<?, ?> member) {
		return resolveToolParamDescription(member);
	}

	/**
	 * Determines whether a property is required based on the presence of a series of
	 * annotations.
	 * <p>
	 * <ul>
	 * <li>tool-param annotation ({@code required = ...})</li>
	 * <li>{@code @JsonProperty(required = ...)}</li>
	 * <li>{@code @Schema(required = ...)}</li>
	 * <li>{@code @Nullable}</li>
	 * </ul>
	 * <p>
	 * If none of these annotations are present, the default behavior is to consider the
	 * property as required, unless the {@link Option#PROPERTY_REQUIRED_FALSE_BY_DEFAULT}
	 * option is set.
	 */
	@SuppressWarnings("deprecation") // Schema.required() kept for backwards compatibility
										// with pre-requiredMode usages
	private boolean checkRequired(MemberScope<?, ?> member) {
		Boolean toolParamRequired = resolveToolParamRequired(member);
		if (toolParamRequired != null) {
			return toolParamRequired;
		}

		var propertyAnnotation = member.getAnnotationConsideringFieldAndGetter(JsonProperty.class);
		if (propertyAnnotation != null) {
			return propertyAnnotation.required();
		}

		var schemaAnnotation = member.getAnnotationConsideringFieldAndGetter(Schema.class);
		if (schemaAnnotation != null && (!this.allowNullReferences
				|| schemaAnnotation.requiredMode() != Schema.RequiredMode.AUTO || schemaAnnotation.required())) {
			return schemaAnnotation.requiredMode() == Schema.RequiredMode.REQUIRED
					|| schemaAnnotation.requiredMode() == Schema.RequiredMode.AUTO || schemaAnnotation.required();
		}

		if (this.allowNullReferences ? allowsNull(member) : nullness(member) == Nullness.NULLABLE) {
			return false;
		}
		if (KotlinDetector.isKotlinReflectPresent()
				&& KotlinDetector.isKotlinType(member.getDeclaringType().getErasedType())) {
			// Defer to KotlinModule for additional checks like default values
			return false;
		}

		return this.requiredByDefault;
	}

	private boolean allowsNull(MemberScope<?, ?> member) {
		if (member.getType().getErasedType().isPrimitive()) {
			return false;
		}
		if (member.isFakeContainerItemScope()) {
			// A nullable collection need not contain nullable elements.
			if (member.getContainerItemAnnotationConsideringFieldAndGetter(Nullable.class) != null) {
				return true;
			}
			AnnotatedType type = member instanceof FieldScope field ? field.getRawMember().getAnnotatedType()
					: ((MethodScope) member).getRawMember().getAnnotatedReturnType();
			return type instanceof AnnotatedArrayType array
					&& array.getAnnotatedGenericComponentType().isAnnotationPresent(Nullable.class);
		}
		// Optional.empty() is serialized as null even for a non-null Optional.
		Class<?> declaredType = member.getDeclaredType().getErasedType();
		if (declaredType == Optional.class || OPTIONAL_NUMBERS.containsKey(declaredType)) {
			return true;
		}
		Schema schema = member.getAnnotationConsideringFieldAndGetter(Schema.class);
		return (schema != null && schema.nullable()) || nullness(member) != Nullness.NON_NULL;
	}

	private Nullness nullness(MemberScope<?, ?> member) {
		if (member instanceof FieldScope field) {
			Nullness fieldNullness = Nullness.forField(field.getRawMember());
			if (this.allowNullReferences) {
				Method getter = getter(field);
				if (getter != null) {
					Nullness result = Nullness.forMethodReturnType(getter);
					if (result != Nullness.UNSPECIFIED && (fieldNullness != Nullness.NULLABLE
							|| getter.getAnnotatedReturnType().isAnnotationPresent(NonNull.class))) {
						return result;
					}
				}
			}
			return fieldNullness;
		}
		if (member instanceof MethodScope method) {
			return Nullness.forMethodReturnType(method.getRawMember());
		}
		throw new IllegalStateException("Unsupported member type: " + member);
	}

	private static @Nullable Method getter(FieldScope field) {
		Class<?> owner = field.getRawMember().getDeclaringClass();
		if (owner.isRecord()) {
			return ReflectionUtils.findMethod(owner, field.getDeclaredName());
		}
		MethodScope getter = field.findGetter();
		return getter != null ? getter.getRawMember() : null;
	}

	/**
	 * Options for customizing the behavior of the module.
	 */
	public enum Option {

		/**
		 * Properties are only required if marked as such via one of the supported
		 * annotations.
		 */
		PROPERTY_REQUIRED_FALSE_BY_DEFAULT,

		/**
		 * Accept null or omitted reference properties unless their contracts say
		 * otherwise.
		 * @since 2.1.2
		 */
		ALLOW_NULL_FOR_REFERENCE_PROPERTIES

	}

}
