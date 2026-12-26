/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.template;

import java.util.Map;

import org.jspecify.annotations.Nullable;

import org.springframework.util.Assert;

/**
 * No-op implementation of {@link TemplateRenderer} that returns the template unchanged.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 */
public class NoOpTemplateRenderer implements TemplateRenderer {

	@Override
	public String apply(String template, Map<String, ? extends @Nullable Object> variables) {
		Assert.hasText(template, "template cannot be null or empty");
		Assert.notNull(variables, "variables cannot be null");
		Assert.noNullElements(variables.keySet(), "variables keys cannot be null");
		return template;
	}

}
