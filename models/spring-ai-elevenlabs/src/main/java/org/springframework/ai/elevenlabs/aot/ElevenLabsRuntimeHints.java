/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.elevenlabs.aot;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.elevenlabs.api.ElevenLabsApi;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

import static org.springframework.ai.aot.AiRuntimeHints.findJsonAnnotatedClassesInPackage;

/**
 * The ElevenLabsRuntimeHints class is responsible for registering runtime hints for
 * ElevenLabs API classes.
 *
 * @author Alexandros Pappas
 */
public class ElevenLabsRuntimeHints implements RuntimeHintsRegistrar {

	@Override
	public void registerHints(RuntimeHints hints, @Nullable ClassLoader classLoader) {
		var mcs = MemberCategory.values();
		for (var tr : findJsonAnnotatedClassesInPackage(ElevenLabsApi.class)) {
			hints.reflection().registerType(tr, mcs);
		}
	}

}
