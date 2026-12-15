/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.audio.transcription;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.model.Model;
import org.springframework.core.io.Resource;

/**
 * A transcription model is a type of AI model that converts audio to text. This is also
 * known as Speech-to-Text.
 *
 * @author Mudabir Hussain
 * @author guan xu
 * @since 1.0.0
 */
public interface TranscriptionModel
		extends Model<AudioTranscriptionPrompt, AudioTranscriptionResponse>, StreamingTranscriptionModel {

	/**
	 * Transcribes the audio from the given prompt.
	 * @param transcriptionPrompt The prompt containing the audio resource and options.
	 * @return The transcription response.
	 */
	AudioTranscriptionResponse call(AudioTranscriptionPrompt transcriptionPrompt);

	/**
	 * A convenience method for transcribing an audio resource.
	 * @param resource The audio resource to transcribe.
	 * @return The transcribed text.
	 */
	default String transcribe(Resource resource) {
		return this.transcribe(resource, null);
	}

	/**
	 * A convenience method for transcribing an audio resource with the given options.
	 * @param resource The audio resource to transcribe.
	 * @param options The transcription options.
	 * @return The transcribed text.
	 */
	default String transcribe(Resource resource, @Nullable AudioTranscriptionOptions options) {
		AudioTranscriptionPrompt prompt = new AudioTranscriptionPrompt(resource, options);
		AudioTranscription result = this.call(prompt).getResult();
		return result != null ? result.getOutput() : "";
	}

}
