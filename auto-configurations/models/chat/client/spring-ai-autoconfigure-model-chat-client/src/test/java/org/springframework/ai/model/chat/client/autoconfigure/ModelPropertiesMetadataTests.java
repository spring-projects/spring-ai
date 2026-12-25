/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.chat.client.autoconfigure;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import org.springframework.ai.model.SpringAIModelProperties;
import org.springframework.core.io.ClassPathResource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The configuration metadata declares every {@code spring.ai.model.*} property, so
 * that IDEs recognise the properties the auto-configurations branch on.
 */
class ModelPropertiesMetadataTests {

	@Test
	void metadataDeclaresEveryModelProperty() throws Exception {
		String metadata;
		try (InputStream in = new ClassPathResource("META-INF/additional-spring-configuration-metadata.json")
			.getInputStream()) {
			metadata = new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}

		assertThat(metadata).contains("\"name\": \"" + SpringAIModelProperties.CHAT_MODEL + "\"",
				"\"name\": \"" + SpringAIModelProperties.EMBEDDING_MODEL + "\"",
				"\"name\": \"" + SpringAIModelProperties.TEXT_EMBEDDING_MODEL + "\"",
				"\"name\": \"" + SpringAIModelProperties.MULTI_MODAL_EMBEDDING_MODEL + "\"",
				"\"name\": \"" + SpringAIModelProperties.IMAGE_MODEL + "\"",
				"\"name\": \"" + SpringAIModelProperties.AUDIO_TRANSCRIPTION_MODEL + "\"",
				"\"name\": \"" + SpringAIModelProperties.AUDIO_SPEECH_MODEL + "\"",
				"\"name\": \"" + SpringAIModelProperties.MODERATION_MODEL + "\"",
				"\"name\": \"" + SpringAIModelProperties.DECISION_MODEL + "\"");
	}

}
