/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.openai.metadata;

import com.openai.core.http.Headers;
import org.jspecify.annotations.Nullable;

import org.springframework.ai.audio.tts.TextToSpeechResponseMetadata;
import org.springframework.ai.chat.metadata.EmptyRateLimit;
import org.springframework.ai.chat.metadata.RateLimit;

/**
 * Audio speech metadata implementation for OpenAI using the OpenAI Java SDK.
 *
 * @author Ahmed Yousri
 * @author Ilayaperumal Gopinathan
 * @author Raphael Vullriede
 */
public class OpenAiAudioSpeechResponseMetadata extends TextToSpeechResponseMetadata {

	public static final OpenAiAudioSpeechResponseMetadata NULL = new OpenAiAudioSpeechResponseMetadata();

	protected static final String AI_METADATA_STRING = "{ @type: %1$s, rateLimit: %2$s }";

	private final @Nullable RateLimit rateLimit;

	public OpenAiAudioSpeechResponseMetadata() {
		this(null);
	}

	public OpenAiAudioSpeechResponseMetadata(@Nullable RateLimit rateLimit) {
		this.rateLimit = rateLimit;
	}

	public static OpenAiAudioSpeechResponseMetadata from(Headers headers) {
		return new OpenAiAudioSpeechResponseMetadata(OpenAiRateLimit.from(headers));
	}

	public @Nullable RateLimit getRateLimit() {
		RateLimit rateLimit = this.rateLimit;
		return rateLimit != null ? rateLimit : new EmptyRateLimit();
	}

	@Override
	public String toString() {
		return AI_METADATA_STRING.formatted(getClass().getName(), getRateLimit());
	}

}
