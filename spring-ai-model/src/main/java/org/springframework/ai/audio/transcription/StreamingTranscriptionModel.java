/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.audio.transcription;

import java.util.Optional;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;

import org.springframework.ai.model.StreamingModel;
import org.springframework.core.io.Resource;

/**
 * Interface for the streaming transcription model. This extends {@link StreamingModel} to
 * provide a streaming API for speech-to-text transcription, where audio input is
 * converted to text output incrementally.
 *
 * @author guan xu
 * @since 2.0.1
 */
public interface StreamingTranscriptionModel
		extends StreamingModel<AudioTranscriptionPrompt, AudioTranscriptionResponse> {

	/**
	 * Streams a transcription request to the model, returning the transcription results
	 * incrementally as they become available.
	 * @param transcriptionPrompt the transcription prompt containing the audio input and
	 * options
	 * @return a {@link Flux} of {@link AudioTranscriptionResponse} chunks representing
	 * incremental transcription results
	 */
	default Flux<AudioTranscriptionResponse> stream(AudioTranscriptionPrompt transcriptionPrompt) {
		return Flux.error(new UnsupportedOperationException("Streaming transcription is not supported"));
	}

	/**
	 * A convenience method for streaming the transcription of an audio resource.
	 * @param resource the audio resource to transcribe
	 * @return a {@link Flux} of transcribed text segments
	 */
	default Flux<String> streamTranscribe(Resource resource) {
		return this.streamTranscribe(resource, null);
	}

	/**
	 * A convenience method for streaming the transcription of an audio resource with the
	 * given options.
	 * @param resource the audio resource to transcribe
	 * @param options the transcription options
	 * @return a {@link Flux} of transcribed text segments
	 */
	default Flux<String> streamTranscribe(Resource resource, @Nullable AudioTranscriptionOptions options) {
		AudioTranscriptionPrompt prompt = new AudioTranscriptionPrompt(resource, options);
		return this.stream(prompt)
			.map(response -> Optional.ofNullable(response.getResult()).map(AudioTranscription::getOutput).orElse(""));
	}

}
