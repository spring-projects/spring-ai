/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.image;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.model.ModelOptions;

/**
 * ImageOptions represent the common options, portable across different image generation
 * models.
 */
public interface ImageOptions extends ModelOptions {

	@Nullable Integer getN();

	@Nullable String getModel();

	@Nullable Integer getWidth();

	@Nullable Integer getHeight();

	@Nullable String getResponseFormat();

	@Nullable String getStyle();

}
