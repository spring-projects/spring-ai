/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.converter;

import org.jspecify.annotations.Nullable;

/**
 * Strategy interface for cleaning LLM response text before parsing. Different
 * implementations can handle various response formats and patterns from different AI
 * models.
 *
 * @author liugddx
 * @since 1.1.0
 */
@FunctionalInterface
public interface ResponseTextCleaner {

	/**
	 * Clean the given text by removing unwanted patterns, tags, or formatting.
	 * @param text the raw text from LLM response
	 * @return the cleaned text ready for parsing
	 */
	@Nullable String clean(@Nullable String text);

}
