/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.moderation;

import org.springframework.ai.model.Model;

/**
 * The ModerationModel interface defines a generic AI model for moderation. It extends the
 * Model interface to handle the interaction with various types of AI models. It provides
 * a single method, call, which takes a ModerationPrompt as input and returns a
 * ModerationResponse.
 *
 * @author Ahmed Yousri
 * @since 1.0.0
 */
@FunctionalInterface
public interface ModerationModel extends Model<ModerationPrompt, ModerationResponse> {

	ModerationResponse call(ModerationPrompt request);

}
