/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.audio.tts;

import java.util.Arrays;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.model.ModelResult;
import org.springframework.ai.model.ResultMetadata;

/**
 * Implementation of the {@link ModelResult} interface for the speech model.
 *
 * @author Alexandros Pappas
 */
public class Speech implements ModelResult<byte[]> {

	private final byte[] speech;

	public Speech(byte[] speech) {
		this.speech = speech;
	}

	@Override
	public byte[] getOutput() {
		return this.speech;
	}

	@Override
	public boolean equals(@Nullable Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof Speech speech1)) {
			return false;
		}
		return Arrays.equals(this.speech, speech1.speech);
	}

	@Override
	public int hashCode() {
		return Objects.hash(Arrays.hashCode(this.speech));
	}

	@Override
	public String toString() {
		return "Speech{" + "speech=" + Arrays.toString(this.speech) + '}';
	}

	@Override
	public ResultMetadata getMetadata() {
		return new ResultMetadata() {
		};
	}

}
