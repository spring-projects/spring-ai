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

	/**
	 * The cleaner applied by the built-in {@link StructuredOutputConverter}
	 * implementations, handling the response shapes commonly produced by AI models:
	 * surrounding whitespace, reasoning tags, and markdown code fences.
	 * @return a cleaner combining {@link WhitespaceCleaner}, {@link ThinkingTagCleaner}
	 * and {@link MarkdownCodeBlockCleaner}
	 * @since 1.1.0
	 */
	static ResponseTextCleaner defaultCleaner() {
		return CompositeResponseTextCleaner.builder()
			.addCleaner(new WhitespaceCleaner())
			.addCleaner(new ThinkingTagCleaner())
			.addCleaner(new MarkdownCodeBlockCleaner())
			.addCleaner(new WhitespaceCleaner()) // Final trim after all cleanups
			.build();
	}

}
