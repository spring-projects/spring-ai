/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.audio.transcription;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.model.ModelRequest;
import org.springframework.core.io.Resource;

/**
 * Represents an audio transcription prompt for an AI model. It implements the
 * {@link ModelRequest} interface and provides the necessary information required to
 * interact with an AI model, including the audio resource and model options.
 *
 * @author Michael Lavelle
 * @author Piotr Olaszewski
 * @since 0.8.1
 */
public class AudioTranscriptionPrompt implements ModelRequest<Resource> {

	private final Resource audioResource;

	private @Nullable AudioTranscriptionOptions modelOptions;

	/**
	 * Construct a new AudioTranscriptionPrompt given the resource representing the audio
	 * file. The following input file types are supported: mp3, mp4, mpeg, mpga, m4a, wav,
	 * and webm.
	 * @param audioResource resource of the audio file.
	 */
	public AudioTranscriptionPrompt(Resource audioResource) {
		this.audioResource = audioResource;
	}

	/**
	 * Construct a new AudioTranscriptionPrompt given the resource representing the audio
	 * file. The following input file types are supported: mp3, mp4, mpeg, mpga, m4a, wav,
	 * and webm.
	 * @param audioResource resource of the audio file.
	 * @param modelOptions
	 */
	public AudioTranscriptionPrompt(Resource audioResource, @Nullable AudioTranscriptionOptions modelOptions) {
		this.audioResource = audioResource;
		this.modelOptions = modelOptions;
	}

	@Override
	public Resource getInstructions() {
		return this.audioResource;
	}

	@Override
	public @Nullable AudioTranscriptionOptions getOptions() {
		return this.modelOptions;
	}

}
