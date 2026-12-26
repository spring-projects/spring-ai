/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.decision;

import java.util.Map;

import org.springframework.ai.decision.input.DecisionInput;
import org.springframework.ai.decision.question.DecisionQuestion;
import org.springframework.ai.model.Model;

/**
 * A model that answers typed questions about an input instead of generating text. Each
 * answer carries the probabilities the model assigned, so that the application decides
 * what to do with them.
 *
 * @author Thomas Vitale
 * @since 2.1.0
 */
@FunctionalInterface
public interface DecisionModel extends Model<DecisionPrompt, DecisionResponse> {

	@Override
	DecisionResponse call(DecisionPrompt prompt);

	/**
	 * Ask the given questions about a text, with the model's default options.
	 */
	default DecisionResponse call(String text, Map<String, ? extends DecisionQuestion> questions) {
		return call(DecisionPrompt.builder().text(text).questions(questions).build());
	}

	/**
	 * Ask the given questions about an input, with the model's default options.
	 */
	default DecisionResponse call(DecisionInput input, Map<String, ? extends DecisionQuestion> questions) {
		return call(DecisionPrompt.builder().input(input).questions(questions).build());
	}

}
