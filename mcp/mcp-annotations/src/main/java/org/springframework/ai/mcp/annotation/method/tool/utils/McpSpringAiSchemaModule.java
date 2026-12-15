/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.method.tool.utils;

import com.github.victools.jsonschema.generator.MemberScope;
import org.jspecify.annotations.Nullable;

import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.ai.util.json.schema.AbstractSpringAiSchemaModule;
import org.springframework.util.StringUtils;

/**
 * JSON Schema Generator Module for Spring AI MCP.
 * <p>
 * This module provides a set of customizations to the JSON Schema generator to support
 * the Spring AI MCP framework. It allows extracting descriptions from
 * {@code @McpToolParam(description = ...)} annotations and to determine whether a
 * property is required based on the presence of a series of annotations.
 *
 * @author Thomas Vitale
 * @author Christian Tzolov
 * @since 1.0.0
 */
public final class McpSpringAiSchemaModule extends AbstractSpringAiSchemaModule {

	public McpSpringAiSchemaModule(Option... options) {
		super(options);
	}

	@Override
	protected @Nullable String resolveToolParamDescription(MemberScope<?, ?> member) {
		var annotation = member.getAnnotationConsideringFieldAndGetter(McpToolParam.class);
		if (annotation != null && StringUtils.hasText(annotation.description())) {
			return annotation.description();
		}
		return null;
	}

	@Override
	protected @Nullable Boolean resolveToolParamRequired(MemberScope<?, ?> member) {
		var annotation = member.getAnnotationConsideringFieldAndGetter(McpToolParam.class);
		return annotation != null ? annotation.required() : null;
	}

}
