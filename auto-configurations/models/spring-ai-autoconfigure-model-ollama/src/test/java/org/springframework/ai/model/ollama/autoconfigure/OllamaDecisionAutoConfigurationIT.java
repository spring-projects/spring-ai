/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.ollama.autoconfigure;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import org.springframework.ai.decision.DecisionPrompt;
import org.springframework.ai.decision.DecisionResponse;
import org.springframework.ai.decision.question.ChoiceQuestion;
import org.springframework.ai.decision.question.YesNoQuestion;
import org.springframework.ai.ollama.OllamaDecisionModel;
import org.springframework.ai.ollama.api.OllamaModel;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link OllamaDecisionAutoConfiguration}.
 *
 * @author Thomas Vitale
 */
class OllamaDecisionAutoConfigurationIT extends BaseOllamaIT {

	private static final String MODEL_NAME = OllamaModel.D1_OMNI_600M.id();

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withPropertyValues("spring.ai.ollama.decision.model=" + MODEL_NAME,
				"spring.ai.ollama.base-url=" + getBaseUrl())
		.withConfiguration(ollamaAutoConfig(OllamaDecisionAutoConfiguration.class));

	@BeforeAll
	static void beforeAll() {
		initializeOllama(MODEL_NAME);
	}

	@Test
	void decision() {
		this.contextRunner.run(context -> {
			OllamaDecisionModel decisionModel = context.getBean(OllamaDecisionModel.class);

			DecisionResponse response = decisionModel.call(DecisionPrompt.builder()
				.text("Where is my order? I ordered it two weeks ago.")
				.question("topic",
						ChoiceQuestion.builder()
							.text("What is the message about?")
							.option("delivery", "Where an order is, or when it will arrive")
							.option("product", "A problem with an item the customer received")
							.build())
				.question("defect", YesNoQuestion.of("Does the customer report a defect?"))
				.build());

			assertThat(response.getChoice("topic").getValue()).isEqualTo("delivery");
			assertThat(response.getYesNo("defect").getProbability()).isBetween(0.0, 1.0);
			assertThat(response.getMetadata().getModel()).isEqualTo(MODEL_NAME);
		});
	}

	@Test
	void decisionWithPull() {
		this.contextRunner.withPropertyValues("spring.ai.ollama.init.pull-model-strategy=when_missing").run(context -> {
			OllamaDecisionModel decisionModel = context.getBean(OllamaDecisionModel.class);

			DecisionResponse response = decisionModel.call(DecisionPrompt.builder()
				.text("My new headphones arrived yesterday, but the left side doesn't work. Can I get my money back?")
				.question("defect", YesNoQuestion.of("Does the customer report a defect?"))
				.build());

			assertThat(response.getYesNo("defect").getProbability()).isBetween(0.0, 1.0);
		});
	}

}
