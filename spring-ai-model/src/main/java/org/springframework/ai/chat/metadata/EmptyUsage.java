/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.metadata;

import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * A EmptyUsage implementation that returns zero for all property getters. All instances
 * of this class are equal to each other.
 *
 * @author John Blum
 * @author Ilayaperumal Gopinathan
 * @author Christian Tzolov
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

	@Override
	public boolean equals(@Nullable Object o) {
		return o != null && getClass() == o.getClass();
	}

	@Override
	public int hashCode() {
		return EmptyUsage.class.hashCode();
	}

}
