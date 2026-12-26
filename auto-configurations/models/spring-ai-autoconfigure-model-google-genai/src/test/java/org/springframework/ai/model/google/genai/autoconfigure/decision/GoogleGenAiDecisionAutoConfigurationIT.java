/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.google.genai.autoconfigure.decision;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.ai.decision.DecisionResponse;
import org.springframework.ai.decision.question.YesNoQuestion;
import org.springframework.ai.google.genai.decision.GoogleGenAiDecisionModel;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Live test of the auto-configured {@link GoogleGenAiDecisionModel} against the Gemini
 * Developer API.
 *
 * @author Christian Tzolov
 */
@EnabledIfEnvironmentVariable(named = "GOOGLE_API_KEY", matches = ".+")
class GoogleGenAiDecisionAutoConfigurationIT {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withPropertyValues("spring.ai.google.genai.decision.api-key=" + System.getenv("GOOGLE_API_KEY"))
		.withConfiguration(AutoConfigurations.of(GoogleGenAiDecisionAutoConfiguration.class,
				GoogleGenAiDecisionConnectionAutoConfiguration.class));

	@Test
	void theAutoConfiguredModelAnswers() {
		this.contextRunner.run(context -> {
			DecisionResponse response = context.getBean(GoogleGenAiDecisionModel.class)
				.call("Help! My payouts have been failing for 3 days.",
						Map.of("urgent", YesNoQuestion.of("Does this convey urgency?")));

			assertThat(response.getYesNo("urgent").isYes()).isTrue();
		});
	}

}
