/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.google.genai.image;

import org.springframework.ai.model.ModelDescription;

/**
 * Known Google GenAI image generation model names.
 *
 * @author Olivier Le Quellec
 * @since 2.0.1
 */
public enum GoogleGenAiImageModelName implements ModelDescription {

	GEMINI_2_5_FLASH_IMAGE("gemini-2.5-flash-image", "Gemini 2.5 Flash Image Model"),

	GEMINI_3_PRO_IMAGE("gemini-3-pro-image", "Gemini 3 Pro Image Model"),

	GEMINI_3_1_FLASH_IMAGE("gemini-3.1-flash-image", "Gemini 3.1 Flash Image Model");

	private final String modelName;

	private final String description;

	GoogleGenAiImageModelName(String value, String description) {
		this.modelName = value;
		this.description = description;
	}

	@Override
	public String getName() {
		return this.modelName;
	}

	@Override
	public String getDescription() {
		return this.description;
	}

}
