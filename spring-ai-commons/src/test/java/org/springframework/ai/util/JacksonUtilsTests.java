/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.util;

import java.time.Duration;
import java.time.temporal.ChronoUnit;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class JacksonUtilsTests {

	/*
	 * Make sure that JacksonUtils use the correct classloader to load modules. See
	 * https://github.com/spring-projects/spring-ai/issues/2921
	 */
	@Test
	void usesCorrectClassLoader() throws ClassNotFoundException {
		ClassLoader previousLoader = Thread.currentThread().getContextClassLoader();
		try {
			// This parent CL cannot see the clazz class below. But this shouldn't matter.
			Thread.currentThread().setContextClassLoader(getClass().getClassLoader().getParent());
			// Should work whatever the current Thread context CL is
			var jsonMapper = JsonMapper.builder().addModules(JacksonUtils.instantiateAvailableModules()).build();
			Class<?> clazz = getClass().getClassLoader().loadClass(getClass().getName() + "$Cell");
			var output = jsonMapper.readValue("{\"name\":\"Amoeba\",\"lifespan\":\"PT42S\"}", clazz);
			assertThat(output).isEqualTo(new Cell("Amoeba", Duration.of(42L, ChronoUnit.SECONDS)));

		}
		finally {
			Thread.currentThread().setContextClassLoader(previousLoader);
		}

	}

	@Test
	void shouldGetJsonMapper() {
		var jsonMapper = JacksonUtils.getDefaultJsonMapper();
		Assertions.assertThat(jsonMapper).isNotNull();
	}

	@Test
	void shouldDeserializeEmptyStringToNullEnum() throws Exception {
		var jsonMapper = JacksonUtils.getDefaultJsonMapper();
		var output = jsonMapper.readValue("{\"myEnum\":\"\"}", MyRecord.class);
		assertThat(output.myEnum()).isNull();
	}

	record Cell(String name, Duration lifespan) {
	}

	record MyRecord(MyEnum myEnum) {
	}

	enum MyEnum {

		A, B

	}

}
