/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.systemone.api.question;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.Nullable;

import org.springframework.ai.systemone.api.JsonContent;

/**
 * A typed question evaluated against a {@code state} by a System One model. The server
 * answers every question of a request in parallel against the same state, so questions
 * are meant to be atomic and composed in code rather than bundled into one broad prompt.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 * @see Noul
 * @see Choice
 * @see Score
 */
public sealed interface Question permits Noul, Choice, Score {

	/**
	 * @return the primitive this question uses
	 */
	@JsonIgnore
	QuestionType type();

	/**
	 * @return the wire discriminator, written as the {@code type} property
	 */
	@JsonProperty("type")
	default String typeName() {
		return type().value();
	}

	/**
	 * @return what the model is being asked; text, a JSON object or a JSON array, or
	 * {@code null} when the criteria alone carry the question
	 */
	@Nullable JsonContent instructions();

}
