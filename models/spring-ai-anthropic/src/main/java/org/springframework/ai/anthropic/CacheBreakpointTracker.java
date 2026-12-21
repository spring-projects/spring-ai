/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.anthropic;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

/**
 * Tracks cache breakpoints used (max 4 allowed by Anthropic). Non-static to ensure each
 * request has its own instance.
 *
 * @author Austin Dase
 * @author Soby Chacko
 * @since 1.1.0
 */
class CacheBreakpointTracker {

	private static final Log logger = LogFactory.getLog(CacheBreakpointTracker.class);

	private int count = 0;

	private boolean hasWarned = false;

	public boolean canUse() {
		return this.count < 4;
	}

	public boolean allBreakpointsAreUsed() {
		return !this.canUse();
	}

	public void use() {
		if (this.count < 4) {
			this.count++;
		}
		else if (!this.hasWarned) {
			logger.warn(
					"Anthropic cache breakpoint limit (4) reached. Additional cache_control directives will be ignored. "
							+ "Consider using fewer cache strategies or simpler content structure.");
			this.hasWarned = true;
		}
	}

	public int getCount() {
		return this.count;
	}

}
