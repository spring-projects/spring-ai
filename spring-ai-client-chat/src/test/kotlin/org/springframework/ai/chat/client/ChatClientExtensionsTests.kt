/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.springframework.ai.chat.model.ChatResponse
import org.springframework.core.ParameterizedTypeReference

class ChatClientExtensionsTests {

	data class Joke(val setup: String, val punchline: String)

	@Test
	fun responseEntity() {
		val crs = mockk<ChatClient.CallResponseSpec>()
		val re = mockk<ResponseEntity<ChatResponse, Joke>>()
		every { crs.responseEntity<Joke>() } returns re
		crs.responseEntity<Joke>()
		verify { crs.responseEntity(object : ParameterizedTypeReference<Joke>() {}) }
	}
	
	@Test
	fun entity() {
		val crs = mockk<ChatClient.CallResponseSpec>()
		val joke = mockk<Joke>()
		every { crs.entity(any<ParameterizedTypeReference<Joke>>()) } returns joke
		crs.entity<Joke>()
		verify { crs.entity(object : ParameterizedTypeReference<Joke>(){}) }
	}

	@Test
	fun entityReturnsNullWhenModelSendsNoContent() {
		val crs = mockk<ChatClient.CallResponseSpec>()
		every { crs.entity(any<ParameterizedTypeReference<Joke>>()) } returns null
		val entity = crs.entity<Joke>()
		assertNull(entity)
		verify { crs.entity(object : ParameterizedTypeReference<Joke>(){}) }
	}
}
