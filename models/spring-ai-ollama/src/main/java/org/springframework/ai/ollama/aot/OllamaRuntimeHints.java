/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.ollama.aot;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.ollama.api.ThinkOption;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

import static org.springframework.ai.aot.AiRuntimeHints.findJsonAnnotatedClassesInPackage;

/**
 * The OllamaRuntimeHints class is responsible for registering runtime hints for Ollama AI
 * API classes.
 *
 * @author Josh Long
 * @author Christian Tzolov
 * @author Mark Pollack
 */
public class OllamaRuntimeHints implements RuntimeHintsRegistrar {

	@Override
	public void registerHints(RuntimeHints hints, @Nullable ClassLoader classLoader) {
		var mcs = MemberCategory.values();
		for (var tr : findJsonAnnotatedClassesInPackage("org.springframework.ai.ollama")) {
			hints.reflection().registerType(tr, mcs);
		}
		hints.reflection().registerType(ThinkOption.ThinkOptionDeserializer.class, mcs);
		hints.reflection().registerType(ThinkOption.ThinkOptionSerializer.class, mcs);
	}

}
