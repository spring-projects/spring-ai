/*
 * Copyright 2023-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.springframework.ai.chat.evaluation;

import org.jspecify.annotations.Nullable;

/**
 * Reads the verdict of a judge model reply that was asked to answer yes or no. Judge
 * models do not reliably reply with the single word asked for: {@code Yes.}, {@code
 * **Yes**} and a verdict followed by an explanation ({@code Yes\n\nThe claim is
 * supported by ...}) all mean yes, so the verdict is the first word of the reply with
 * the punctuation around it stripped. A reply that repeats the {@code Answer:} label of
 * the prompt is read from the word after the label. Anything else, including an empty
 * reply and a no that mentions yes later ({@code No, the claim does not say yes}), is
 * not a yes.
 *
 * @author Wang Entong
 * @since 2.1.0
 */
final class JudgeVerdict {

	private JudgeVerdict() {
	}

	static boolean isYes(@Nullable String reply) {
		if (reply == null || reply.isBlank()) {
			return false;
		}
		String[] words = reply.strip().split("\\s+");
		String verdict = stripPunctuation(words[0]);
		if ("answer".equalsIgnoreCase(verdict) && words.length > 1) {
			verdict = stripPunctuation(words[1]);
		}
		return "yes".equalsIgnoreCase(verdict);
	}

	private static String stripPunctuation(String word) {
		return word.replaceAll("^\\p{Punct}+|\\p{Punct}+$", "");
	}

}
