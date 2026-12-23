/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.openai.autoconfigure;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.ai.decision.question.YesNoQuestion;
import org.springframework.ai.openai.OpenAiDecisionModel;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link OpenAiDecisionAutoConfiguration}.
 *
 * @author Thomas Vitale
 */
@EnabledIfEnvironmentVariable(named = "OPENAI_API_KEY", matches = ".+")
class OpenAiDecisionAutoConfigurationIT {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withPropertyValues("spring.ai.openai.api-key=" + System.getenv("OPENAI_API_KEY"))
		.withConfiguration(AutoConfigurations.of(OpenAiDecisionAutoConfiguration.class));

	@Test
	void decide() {
		this.contextRunner.run(context -> {
			OpenAiDecisionModel decisionModel = context.getBean(OpenAiDecisionModel.class);
			var response = decisionModel.call(
					"My new headphones arrived yesterday, but the left side doesn't work. Can I get my money back?",
					Map.of("defect", YesNoQuestion.of("Does the customer report a defect?")));
			assertThat(response.getYesNo("defect").isYes()).isTrue();
		});
	}

}
