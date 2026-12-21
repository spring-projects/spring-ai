/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.utils

import org.assertj.core.api.Assertions
import org.junit.jupiter.api.Test
import org.springframework.ai.util.JacksonUtils
import tools.jackson.databind.json.JsonMapper

/**
 * Kotlin unit tests for [JacksonUtils].
 *
 * @author Sebastien Deleuze
 */
class JacksonUtilsKotlinTests {

	@Test
	fun `Deserialize to a Kotlin data class with Jackson modules detected by JacksonUtils#instantiateAvailableModules`() {
		val jsonMapper = JsonMapper()
		val output = jsonMapper.readValue("{\"name\":\"Robert\",\"age\":42}", User::class.java)
		Assertions.assertThat(output).isEqualTo(User("Robert", 42))
	}

	@Test
	fun `Serialize a Kotlin data class with Jackson modules detected by JacksonUtils#instantiateAvailableModules`() {
		val jsonMapper = JsonMapper()
		val output = jsonMapper.writeValueAsString(User("Robert", 42))
		Assertions.assertThat(output).isEqualTo("{\"name\":\"Robert\",\"age\":42}")
	}

	data class User(val name: String, val age: Int)

}
