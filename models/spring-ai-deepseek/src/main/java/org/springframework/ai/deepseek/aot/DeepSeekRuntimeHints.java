/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.deepseek.aot;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.deepseek.api.DeepSeekApi;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

import static org.springframework.ai.aot.AiRuntimeHints.findJsonAnnotatedClassesInPackage;

/**
 * The DeepSeekRuntimeHints class is responsible for registering runtime hints for
 * DeepSeek API classes.
 *
 * @author Geng Rong
 */
public class DeepSeekRuntimeHints implements RuntimeHintsRegistrar {

	@Override
	public void registerHints(RuntimeHints hints, @Nullable ClassLoader classLoader) {
		var mcs = MemberCategory.values();
		for (var tr : findJsonAnnotatedClassesInPackage(DeepSeekApi.class)) {
			hints.reflection().registerType(tr, mcs);
		}
	}

}
