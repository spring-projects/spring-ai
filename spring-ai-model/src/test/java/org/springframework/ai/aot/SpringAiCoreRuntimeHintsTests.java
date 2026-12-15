/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.aot;

import org.junit.jupiter.api.Test;

import org.springframework.ai.chat.messages.AbstractMessage;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.TypeReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link SpringAiCoreRuntimeHints}.
 *
 * @author Hyunjoon Park
 */
class SpringAiCoreRuntimeHintsTests {

	@Test
	void registerHints() {
		RuntimeHints runtimeHints = new RuntimeHints();
		SpringAiCoreRuntimeHints springAiCoreRuntimeHints = new SpringAiCoreRuntimeHints();
		springAiCoreRuntimeHints.registerHints(runtimeHints, null);

		// Verify chat message types are registered
		assertThat(runtimeHints.reflection().typeHints())
			.anySatisfy(typeHint -> assertThat(typeHint.getType()).isEqualTo(TypeReference.of(AbstractMessage.class)));
		assertThat(runtimeHints.reflection().typeHints())
			.anySatisfy(typeHint -> assertThat(typeHint.getType()).isEqualTo(TypeReference.of(AssistantMessage.class)));
		assertThat(runtimeHints.reflection().typeHints())
			.anySatisfy(typeHint -> assertThat(typeHint.getType()).isEqualTo(TypeReference.of(Message.class)));
		assertThat(runtimeHints.reflection().typeHints())
			.anySatisfy(typeHint -> assertThat(typeHint.getType()).isEqualTo(TypeReference.of(MessageType.class)));
		assertThat(runtimeHints.reflection().typeHints())
			.anySatisfy(typeHint -> assertThat(typeHint.getType()).isEqualTo(TypeReference.of(SystemMessage.class)));
		assertThat(runtimeHints.reflection().typeHints()).anySatisfy(
				typeHint -> assertThat(typeHint.getType()).isEqualTo(TypeReference.of(ToolResponseMessage.class)));
		assertThat(runtimeHints.reflection().typeHints())
			.anySatisfy(typeHint -> assertThat(typeHint.getType()).isEqualTo(TypeReference.of(UserMessage.class)));

		// Verify tool types are registered
		assertThat(runtimeHints.reflection().typeHints())
			.anySatisfy(typeHint -> assertThat(typeHint.getType()).isEqualTo(TypeReference.of(ToolCallback.class)));
		assertThat(runtimeHints.reflection().typeHints())
			.anySatisfy(typeHint -> assertThat(typeHint.getType()).isEqualTo(TypeReference.of(ToolDefinition.class)));

		// Verify resources are registered
		assertThat(runtimeHints.resources().resourcePatternHints()).anySatisfy(hint -> assertThat(hint.getIncludes())
			.anyMatch(include -> include.getPattern().contains("embedding-model-dimensions.properties")));
	}

}
