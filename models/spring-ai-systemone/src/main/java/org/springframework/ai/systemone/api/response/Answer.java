/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.systemone.api.response;

/**
 * One model answer, keyed in the response by the name the request gave its question.
 *
 * <p>
 * The hierarchy is sealed, so an answer can be handled exhaustively:
 *
 * <pre>{@code
 * Answer answer = response.answer("department");
 * if (answer instanceof ChoiceAnswer choice) {
 *     route(choice.value(), choice.confidence());
 * }
 * }</pre>
 *
 * {@link UnknownAnswer} is the forward-compatibility escape hatch: an answer kind added
 * to the API after this client version is surfaced as raw JSON rather than failing the
 * call.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
public sealed interface Answer permits NoulAnswer, ChoiceAnswer, ScoreAnswer, UnknownAnswer {

	/**
	 * @return the kind of this answer
	 */
	AnswerType type();

}
