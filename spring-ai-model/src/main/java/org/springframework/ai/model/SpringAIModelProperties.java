/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model;

public final class SpringAIModelProperties {

	private SpringAIModelProperties() {
		// Avoids instantiation
	}

	public static final String MODEL_PREFIX = "spring.ai.model";

	public static final String CHAT_MODEL = MODEL_PREFIX + ".chat";

	public static final String EMBEDDING_MODEL = MODEL_PREFIX + ".embedding";

	public static final String TEXT_EMBEDDING_MODEL = MODEL_PREFIX + ".embedding.text";

	public static final String MULTI_MODAL_EMBEDDING_MODEL = MODEL_PREFIX + ".embedding.multimodal";

	public static final String IMAGE_MODEL = MODEL_PREFIX + ".image";

	public static final String AUDIO_TRANSCRIPTION_MODEL = MODEL_PREFIX + ".audio.transcription";

	public static final String AUDIO_SPEECH_MODEL = MODEL_PREFIX + ".audio.speech";

	public static final String MODERATION_MODEL = MODEL_PREFIX + ".moderation";

	public static final String DECISION_MODEL = MODEL_PREFIX + ".decision";

}
