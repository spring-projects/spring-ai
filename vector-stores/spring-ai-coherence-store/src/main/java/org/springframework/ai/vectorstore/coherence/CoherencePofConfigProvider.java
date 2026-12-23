/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.coherence;

import com.tangosol.io.pof.PofConfigProvider;

/**
 * Contributes the POF type registrations required by
 * {@link CoherenceFilterExpressionConverter} so that filters built by this module can be
 * serialized to remote cluster members when Coherence is configured to use POF.
 *
 * @author Dimitar Proynov
 */
public class CoherencePofConfigProvider implements PofConfigProvider {

	@Override
	public String getConfigURI() {
		return "spring-ai-coherence-pof-config.xml";
	}

}
