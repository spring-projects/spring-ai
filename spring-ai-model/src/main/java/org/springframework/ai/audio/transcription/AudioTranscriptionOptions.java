/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.audio.transcription;

import org.springframework.ai.model.ModelOptions;

/**
 * Options for audio transcription.
 *
 * @author Piotr Olaszewski
 */
public interface AudioTranscriptionOptions extends ModelOptions {

	String getModel();

}
