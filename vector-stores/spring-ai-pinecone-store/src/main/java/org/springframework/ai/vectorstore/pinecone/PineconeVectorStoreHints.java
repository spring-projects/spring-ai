/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.pinecone;

import java.util.Set;

import org.jspecify.annotations.Nullable;

import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

/**
 * Registration of AOT hints for Pinecone's vector store.
 *
 * @author Josh Long
 *
 */
class PineconeVectorStoreHints implements RuntimeHintsRegistrar {

	@Override
	public void registerHints(RuntimeHints hints, @Nullable ClassLoader classLoader) {
		for (var t : Set.of(com.google.protobuf.Value.class, com.google.protobuf.Value.Builder.class,
				com.google.protobuf.Struct.class)) {
			hints.reflection().registerType(t, MemberCategory.values());
		}

	}

}
