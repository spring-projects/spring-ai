/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.systemone.autoconfigure;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.ai.decision.DecisionResponse;
import org.springframework.ai.decision.question.YesNoQuestion;
import org.springframework.ai.systemone.SystemOneDecisionModel;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Live test of the auto-configured {@link SystemOneDecisionModel} against the server the
 * {@code SYSTEMONE_API_KEY}, {@code SYSTEMONE_BASE_URL} and {@code SYSTEMONE_MODEL}
 * variables point at.
 *
 * @author Christian Tzolov
 */
@EnabledIfEnvironmentVariable(named = "SYSTEMONE_API_KEY", matches = ".+")
class SystemOneDecisionAutoConfigurationIT {

	@Test
	void theAutoConfiguredModelAnswers() {
		ApplicationContextRunner contextRunner = new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(SystemOneDecisionAutoConfiguration.class))
			.withPropertyValues("spring.ai.systemone.api-key=" + System.getenv("SYSTEMONE_API_KEY"),
					"spring.ai.systemone.timeout=2m", "spring.ai.systemone.retry.max-retries=0");
		String baseUrl = System.getenv("SYSTEMONE_BASE_URL");
		if (baseUrl != null) {
			contextRunner = contextRunner.withPropertyValues("spring.ai.systemone.base-url=" + baseUrl);
		}
		String model = System.getenv("SYSTEMONE_MODEL");
		if (model != null) {
			contextRunner = contextRunner.withPropertyValues("spring.ai.systemone.decision.model=" + model);
		}

		contextRunner.run(context -> {
			DecisionResponse response = context.getBean(SystemOneDecisionModel.class)
				.call("Help! My payouts have been failing for 3 days.",
						Map.of("urgent", YesNoQuestion.of("Does this convey urgency?")));

			assertThat(response.getYesNo("urgent").getProbability()).isBetween(0.0, 1.0);
		});
	}

}
