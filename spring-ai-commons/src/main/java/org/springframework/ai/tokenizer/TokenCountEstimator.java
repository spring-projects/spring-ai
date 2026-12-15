/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.tokenizer;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.content.MediaContent;

/**
 * Estimates the number of tokens in a given text or message.
 *
 * @author Christian Tzolov
 * @since 1.0.0
 */
public interface TokenCountEstimator {

	/**
	 * Estimates the number of tokens in the given text.
	 * @param text the text to estimate the number of tokens for.
	 * @return the estimated number of tokens.
	 */
	int estimate(@Nullable String text);

	/**
	 * Estimates the number of tokens in the given message.
	 * @param content the content (Message or Document) to estimate the number of tokens
	 * for.
	 * @return the estimated number of tokens.
	 */
	int estimate(MediaContent content);

	/**
	 * Estimates the number of tokens in the given messages.
	 * @param messages the messages to estimate the number of tokens for.
	 * @return the estimated number of tokens.
	 */
	int estimate(Iterable<MediaContent> messages);

}
