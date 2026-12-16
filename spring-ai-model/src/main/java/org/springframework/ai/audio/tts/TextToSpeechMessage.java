/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.audio.tts;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * Implementation of the {@link TextToSpeechMessage} interface for the text to speech
 * message.
 *
 * @author Alexandros Pappas
 */
public class TextToSpeechMessage {

	private final String text;

	public TextToSpeechMessage(String text) {
		this.text = text;
	}

	public String getText() {
		return this.text;
	}

	@Override
	public boolean equals(@Nullable Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof TextToSpeechMessage that)) {
			return false;
		}
		return Objects.equals(this.text, that.text);
	}

	@Override
	public int hashCode() {
		return Objects.hash(this.text);
	}

	@Override
	public String toString() {
		return "TextToSpeechMessage{" + "text='" + this.text + '\'' + '}';
	}

}
