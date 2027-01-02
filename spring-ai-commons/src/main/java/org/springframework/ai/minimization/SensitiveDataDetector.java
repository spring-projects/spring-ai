/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.minimization;

import java.util.List;

/**
 * Finds sensitive spans in text without calling a model.
 *
 * @author Lordwill Kandiro
 * @since 2.1.2
 */
@FunctionalInterface
public interface SensitiveDataDetector {

	/**
	 * Detect sensitive spans in {@code text}.
	 * @param text the text to inspect
	 * @return matches; overlapping matches are resolved later by
	 * {@link DataMinimizationPolicy}
	 */
	List<SensitiveDataMatch> detect(String text);

}
