/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client.advisor.api;

import io.micrometer.observation.ObservationRegistry;

/**
 * Defines the context for executing a chain of advisors as part of processing a chat
 * request.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 */
public interface AdvisorChain {

	default ObservationRegistry getObservationRegistry() {
		return ObservationRegistry.NOOP;
	}

}
