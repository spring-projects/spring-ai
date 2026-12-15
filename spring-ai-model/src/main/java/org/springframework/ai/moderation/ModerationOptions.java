/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.moderation;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.model.ModelOptions;

/**
 * Represents the options for moderation.
 *
 * @author Ahmed Yousri
 * @since 1.0.0
 */
public interface ModerationOptions extends ModelOptions {

	@Nullable String getModel();

}
