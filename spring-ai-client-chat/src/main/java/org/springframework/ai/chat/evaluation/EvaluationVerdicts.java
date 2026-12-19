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

import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

/**
 * Reads the YES/NO verdict from the reply of an evaluation model.
 *
 * @author Andrei Shakirin
 * @since 2.1.1
 */
final class EvaluationVerdicts {

	private static final Pattern ANSWER_LABEL = Pattern.compile("^answer\\s*:\\s*", Pattern.CASE_INSENSITIVE);

	private static final Pattern SURROUNDING_PUNCTUATION = Pattern.compile("^\\p{Punct}+|\\p{Punct}+$");

	private EvaluationVerdicts() {
	}

	/**
	 * Returns whether the first word of the reply is "yes", ignoring case, surrounding
	 * punctuation, an optional leading {@code Answer:} label and any explanation after
	 * the verdict.
	 * @param reply the reply of the evaluation model
	 * @return {@code true} if the verdict is "yes"
	 */
	static boolean isYes(@Nullable String reply) {
		if (reply == null) {
			return false;
		}
		String text = ANSWER_LABEL.matcher(reply.strip()).replaceFirst("");
		String firstWord = text.split("\\s+", 2)[0];
		return "yes".equalsIgnoreCase(SURROUNDING_PUNCTUATION.matcher(firstWord).replaceAll(""));
	}

}
