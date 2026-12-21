/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.moderation;

import org.springframework.ai.model.AbstractResponseMetadata;
import org.springframework.ai.model.ResponseMetadata;

/**
 * Defines the metadata associated with a moderation response, extending a base response
 * interface. This interface is intended to provide additional context or data about the
 * moderation process result.
 *
 * @author Ahmed Yousri
 * @since 1.0.0
 */
public class ModerationResponseMetadata extends AbstractResponseMetadata implements ResponseMetadata {

}
