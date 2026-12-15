/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.decision.answer;

import org.springframework.ai.decision.DecisionModel;
import org.springframework.ai.decision.question.DecisionQuestion;

/**
 * The answer a {@link DecisionModel} gives to a {@link DecisionQuestion}: a
 * {@link YesNoAnswer}, a {@link ChoiceAnswer} or a {@link ScoreAnswer} matching the kind
 * of the question, or a {@link RefusalAnswer} when the provider declined to answer it.
 * The interface is sealed, like {@link DecisionQuestion}, so that applications can handle
 * every kind of answer exhaustively.
 *
 * @author Thomas Vitale
 * @author Christian Tzolov
 * @since 2.1.0
 */
public sealed interface DecisionAnswer permits YesNoAnswer, ChoiceAnswer, ScoreAnswer, RefusalAnswer {

}
