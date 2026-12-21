/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.metadata;

import java.util.Map;

/**
 * A EmptyUsage implementation that returns zero for all property getters
 *
 * @author John Blum
 * @author Ilayaperumal Gopinathan
 * @since 0.7.0
 */
public class EmptyUsage implements Usage {

	@Override
	public Integer getPromptTokens() {
		return 0;
	}

	@Override
	public Integer getCompletionTokens() {
		return 0;
	}

	@Override
	public Object getNativeUsage() {
		return Map.of();
	}

}
