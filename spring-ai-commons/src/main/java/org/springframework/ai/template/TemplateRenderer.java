/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.template;

import java.util.Map;
import java.util.function.BiFunction;

import org.jspecify.annotations.Nullable;

/**
 * Renders a template using a given strategy.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 */
public interface TemplateRenderer extends BiFunction<String, Map<String, ? extends @Nullable Object>, String> {

	@Override
	String apply(String template, Map<String, ? extends @Nullable Object> variables);

}
