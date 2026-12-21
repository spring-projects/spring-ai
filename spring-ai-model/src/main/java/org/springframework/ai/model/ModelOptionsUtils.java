/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model;

import org.jspecify.annotations.Nullable;

import org.springframework.lang.Contract;

/**
 * Utility class for manipulating {@link ModelOptions} objects.
 *
 * @author Christian Tzolov
 * @author Thomas Vitale
 * @author chabinhwang
 * @author Sebastien Deleuze
 * @since 0.8.0
 */
public abstract class ModelOptionsUtils {

	/**
	 * Return the runtime value if not null, or else the default value.
	 */
	@Contract("_, !null -> !null")
	public static <T> @Nullable T mergeOption(@Nullable T runtimeValue, @Nullable T defaultValue) {
		return runtimeValue == null ? defaultValue : runtimeValue;
	}

}
