/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.audio.observation.autoconfigure;

import io.micrometer.core.instrument.composite.CompositeMeterRegistry;
import org.junit.jupiter.api.Test;

import org.springframework.ai.audio.transcription.observation.TranscriptionModelMeterObservationHandler;
import org.springframework.ai.audio.tts.observation.TextToSpeechModelMeterObservationHandler;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link AudioObservationAutoConfiguration}: the meter observation
 * handlers part.
 *
 * @author Olivier Le Quellec
 */
class AudioObservationAutoConfigurationMeterTests {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(AudioObservationAutoConfiguration.class));

	@Test
	void meterObservationHandlersEnabled() {
		this.contextRunner.withBean(CompositeMeterRegistry.class)
			.run(context -> assertThat(context).hasSingleBean(TextToSpeechModelMeterObservationHandler.class)
				.hasSingleBean(TranscriptionModelMeterObservationHandler.class));
	}

	@Test
	void meterObservationHandlersDisabled() {
		this.contextRunner
			.run(context -> assertThat(context).doesNotHaveBean(TextToSpeechModelMeterObservationHandler.class)
				.doesNotHaveBean(TranscriptionModelMeterObservationHandler.class));
	}

}
