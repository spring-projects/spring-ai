/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.openai.moderation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.ai.model.NoopApiKey;
import org.springframework.ai.moderation.ModerationPrompt;
import org.springframework.ai.openai.OpenAiModerationModel;
import org.springframework.ai.openai.OpenAiModerationOptions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;

import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;

/**
 * @author Ilayaperumal Gopinathan
 */
@SpringBootTest(classes = OpenAiModerationModelNoOpApiKeysIT.Config.class)
@EnabledIfEnvironmentVariable(named = "OPENAI_API_KEY", matches = ".+")
public class OpenAiModerationModelNoOpApiKeysIT {

	@Autowired
	private OpenAiModerationModel moderationModel;

	@Test
	void checkNoOpKey() {
		assertThatThrownBy(() -> {
			ModerationPrompt prompt = new ModerationPrompt("I want to kill them..");

			this.moderationModel.call(prompt);
		}).isInstanceOf(RuntimeException.class);
	}

	@SpringBootConfiguration
	static class Config {

		@Bean
		public OpenAiModerationModel openAiModerationClient() {
			return OpenAiModerationModel.builder()
				.options(OpenAiModerationOptions.builder().apiKey(new NoopApiKey()).build())
				.build();
		}

	}

}
