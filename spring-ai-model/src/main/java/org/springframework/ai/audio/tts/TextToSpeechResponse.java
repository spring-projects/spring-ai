/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.audio.tts;

import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.model.ModelResponse;

/**
 * Implementation of the {@link ModelResponse} interface for the text to speech response.
 *
 * @author Alexandros Pappas
 */
public class TextToSpeechResponse implements ModelResponse<Speech> {

	private final List<Speech> results;

	private final TextToSpeechResponseMetadata textToSpeechResponseMetadata;

	public TextToSpeechResponse(List<Speech> results) {
		this(results, new TextToSpeechResponseMetadata());
	}

	public TextToSpeechResponse(List<Speech> results, TextToSpeechResponseMetadata textToSpeechResponseMetadata) {
		this.results = results;
		this.textToSpeechResponseMetadata = textToSpeechResponseMetadata;
	}

	@Override
	public List<Speech> getResults() {
		return this.results;
	}

	public Speech getResult() {
		return this.results.get(0);
	}

	@Override
	public TextToSpeechResponseMetadata getMetadata() {
		return this.textToSpeechResponseMetadata;
	}

	@Override
	public boolean equals(@Nullable Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof TextToSpeechResponse that)) {
			return false;
		}
		return Objects.equals(this.results, that.results);
	}

	@Override
	public int hashCode() {
		return Objects.hash(this.results);
	}

	@Override
	public String toString() {
		return "TextToSpeechResponse{" + "results=" + this.results + '}';
	}

}
