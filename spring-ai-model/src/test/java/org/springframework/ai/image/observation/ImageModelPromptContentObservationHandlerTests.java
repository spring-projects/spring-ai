/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.image.observation;

import java.util.List;

import io.micrometer.observation.Observation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.springframework.ai.image.ImageMessage;
import org.springframework.ai.image.ImageOptionsBuilder;
import org.springframework.ai.image.ImagePrompt;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ImageModelPromptContentObservationHandler}.
 *
 * @author Thomas Vitale
 * @author Jonatan Ivanov
 */
@ExtendWith(OutputCaptureExtension.class)
class ImageModelPromptContentObservationHandlerTests {

	private final ImageModelPromptContentObservationHandler observationHandler = new ImageModelPromptContentObservationHandler();

	@Test
	void whenNotSupportedObservationContextThenReturnFalse() {
		var context = new Observation.Context();
		assertThat(this.observationHandler.supportsContext(context)).isFalse();
	}

	@Test
	void whenSupportedObservationContextThenReturnTrue() {
		var context = ImageModelObservationContext.builder()
			.imagePrompt(new ImagePrompt("", ImageOptionsBuilder.builder().model("mistral").build()))
			.provider("superprovider")
			.build();
		assertThat(this.observationHandler.supportsContext(context)).isTrue();
	}

	@Test
	void whenEmptyPromptThenOutputNothing(CapturedOutput output) {
		var context = ImageModelObservationContext.builder()
			.imagePrompt(new ImagePrompt("", ImageOptionsBuilder.builder().model("mistral").build()))
			.provider("superprovider")
			.build();
		this.observationHandler.onStop(context);
		assertThat(output).containsIgnoringNewLines("""
				INFO  o.s.a.i.o.ImageModelPromptContentObservationHandler -- Image Model Prompt Content:
				[""]
				""");
	}

	@Test
	void whenPromptWithTextThenOutputIt(CapturedOutput output) {
		var context = ImageModelObservationContext.builder()
			.imagePrompt(new ImagePrompt("supercalifragilisticexpialidocious",
					ImageOptionsBuilder.builder().model("mistral").build()))
			.provider("superprovider")
			.build();
		this.observationHandler.onStop(context);
		assertThat(output).containsIgnoringNewLines("""
				INFO  o.s.a.i.o.ImageModelPromptContentObservationHandler -- Image Model Prompt Content:
				["supercalifragilisticexpialidocious"]
				""");
	}

	@Test
	void whenPromptWithMessagesThenOutputIt(CapturedOutput output) {
		var context = ImageModelObservationContext.builder()
			.imagePrompt(new ImagePrompt(
					List.of(new ImageMessage("you're a chimney sweep"),
							new ImageMessage("supercalifragilisticexpialidocious")),
					ImageOptionsBuilder.builder().model("mistral").build()))
			.provider("superprovider")
			.build();
		this.observationHandler.onStop(context);
		assertThat(output).containsIgnoringNewLines("""
				INFO  o.s.a.i.o.ImageModelPromptContentObservationHandler -- Image Model Prompt Content:
				["you're a chimney sweep", "supercalifragilisticexpialidocious"]
				""");
	}

}
