/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.converter;

import org.jspecify.annotations.Nullable;

/**
 * A {@link ResponseTextCleaner} that trims leading and trailing whitespace from text.
 *
 * @author liugddx
 * @since 1.1.0
 */
public class WhitespaceCleaner implements ResponseTextCleaner {

	@Override
	public @Nullable String clean(@Nullable String text) {
		return text != null ? text.trim() : text;
	}

}
