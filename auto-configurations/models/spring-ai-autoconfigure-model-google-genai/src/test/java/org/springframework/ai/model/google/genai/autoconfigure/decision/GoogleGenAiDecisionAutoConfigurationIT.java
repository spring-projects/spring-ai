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
