/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.util.json.schema;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;

import com.github.victools.jsonschema.generator.MemberScope;
import kotlin.jvm.JvmClassMappingKt;
import kotlin.reflect.KClass;
import kotlin.reflect.KFunction;
import kotlin.reflect.KParameter;
import kotlin.reflect.full.KClasses;
import org.jspecify.annotations.NullUnmarked;
import org.jspecify.annotations.Nullable;

import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.core.KotlinDetector;
import org.springframework.util.StringUtils;

/**
 * JSON Schema Generator Module for Spring AI.
 * <p>
 * This module provides a set of customizations to the JSON Schema generator to support
 * the Spring AI framework. It allows extracting descriptions from
 * {@code @ToolParam(description = ...)} annotations and to determine whether a property
 * is required based on the presence of a series of annotations.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 */
public final class SpringAiSchemaModule extends AbstractSpringAiSchemaModule {

	public SpringAiSchemaModule(Option... options) {
		super(options);
	}

	@Override
	protected @Nullable String resolveToolParamDescription(MemberScope<?, ?> member) {
		var annotation = member.getAnnotationConsideringFieldAndGetter(ToolParam.class);
		if (annotation == null && KotlinDetector.isKotlinReflectPresent()) {
			annotation = findKotlinConstructorParamAnnotation(member);
		}
		if (annotation != null && StringUtils.hasText(annotation.description())) {
			return annotation.description();
		}
		return null;
	}

	@NullUnmarked
	private @Nullable ToolParam findKotlinConstructorParamAnnotation(MemberScope<?, ?> member) {
		if (!(member.getRawMember() instanceof Field field)) {
			return null;
		}
		Class<?> declaringClass = member.getDeclaringType().getErasedType();
		if (!KotlinDetector.isKotlinType(declaringClass)) {
			return null;
		}
		KClass<?> kClass = JvmClassMappingKt.getKotlinClass(declaringClass);
		KFunction<?> ctor = KClasses.getPrimaryConstructor(kClass);
		if (ctor == null) {
			return null;
		}
		String fieldName = field.getName();
		for (KParameter param : ctor.getParameters()) {
			String paramName = param.getName();
			if (fieldName.equals(paramName)) {
				for (Annotation a : param.getAnnotations()) {
					if (a.annotationType() == ToolParam.class) {
						return (ToolParam) a;
					}
				}
				break;
			}
		}
		return null;
	}

	@Override
	protected @Nullable Boolean resolveToolParamRequired(MemberScope<?, ?> member) {
		var annotation = member.getAnnotationConsideringFieldAndGetter(ToolParam.class);
		return annotation != null ? annotation.required() : null;
	}

}
