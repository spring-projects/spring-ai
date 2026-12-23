/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client;

import java.lang.reflect.Field;
import java.util.Arrays;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ChatClientAttributesTests {

	@Test
	void nonDeprecatedConstantsHaveUniqueKeys() {
		var nonDeprecated = Arrays.stream(ChatClientAttributes.values()).filter(a -> !isDeprecated(a)).toList();

		var distinctKeys = nonDeprecated.stream().map(ChatClientAttributes::getKey).distinct().toList();

		assertThat(distinctKeys).as("non-deprecated ChatClientAttributes constants must have unique keys")
			.hasSameSizeAs(nonDeprecated);
	}

	private static boolean isDeprecated(ChatClientAttributes attribute) {
		try {
			Field field = ChatClientAttributes.class.getField(attribute.name());
			return field.isAnnotationPresent(Deprecated.class);
		}
		catch (NoSuchFieldException e) {
			return false;
		}
	}

}
