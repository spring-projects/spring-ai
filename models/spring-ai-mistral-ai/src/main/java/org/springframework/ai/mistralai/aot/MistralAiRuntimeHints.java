/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mistralai.aot;

import org.jspecify.annotations.Nullable;

import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

import static org.springframework.ai.aot.AiRuntimeHints.findJsonAnnotatedClassesInPackage;

/**
 * The MistralAiRuntimeHints class is responsible for registering runtime hints for
 * Mistral AI API classes.
 *
 * @author Christian Tzolov
 * @since 0.8.1
 */
public class MistralAiRuntimeHints implements RuntimeHintsRegistrar {

	@Override
	public void registerHints(RuntimeHints hints, @Nullable ClassLoader classLoader) {
		var mcs = MemberCategory.values();

		for (var tr : findJsonAnnotatedClassesInPackage("org.springframework.ai.mistralai")) {
			hints.reflection().registerType(tr, mcs);
		}
	}

}
