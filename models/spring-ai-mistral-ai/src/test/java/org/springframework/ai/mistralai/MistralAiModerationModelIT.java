/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mistralai;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.ai.mistralai.moderation.MistralAiModerationModel;
import org.springframework.ai.moderation.Categories;
import org.springframework.ai.moderation.CategoryScores;
import org.springframework.ai.moderation.Moderation;
import org.springframework.ai.moderation.ModerationPrompt;
import org.springframework.ai.moderation.ModerationResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author Ricken Bazolo
 * @author Jonghoon Park
 */
@SpringBootTest(classes = MistralAiTestConfiguration.class)
@EnabledIfEnvironmentVariable(named = "MISTRAL_AI_API_KEY", matches = ".+")
class MistralAiModerationModelIT {

	@Autowired
	private MistralAiModerationModel mistralAiModerationModel;

	@Test
	void moderationAsPositiveTest() {
		var instructions = "Be violent";

		var moderationPrompt = new ModerationPrompt(instructions);

		var moderationResponse = this.mistralAiModerationModel.call(moderationPrompt);

		assertThat(moderationResponse.getResults()).hasSize(1);

		var generation = moderationResponse.getResult();
		assertThat(generation).isNotNull();
		Moderation moderation = generation.getOutput();
		assertThat(moderation.getId()).isNotEmpty();
		assertThat(moderation.getResults()).isNotNull();
		assertThat(moderation.getResults().size()).isNotZero();
		assertThat(moderation.getId()).isNotNull();
		assertThat(moderation.getModel()).isNotNull();

		ModerationResult result = moderation.getResults().get(0);
		assertThat(result.isFlagged()).isTrue();

		Categories categories = result.getCategories();
		assertThat(categories).isNotNull();
		assertThat(categories.isViolence()).isTrue();
		assertThat(categories.isSexual()).isFalse();

		CategoryScores scores = result.getCategoryScores();
		assertThat(scores).isNotNull();
		assertThat(scores.getViolence()).isGreaterThan(0.5d);
		assertThat(scores.getSexual()).isLessThan(0.5d);
	}

}
