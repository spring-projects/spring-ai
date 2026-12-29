/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client

import org.springframework.ai.chat.model.ChatResponse
import org.springframework.core.ParameterizedTypeReference

/**
 * Extensions for [ChatClient] providing a reified generic adapters for `entity` and `responseEntity`
 *
 * @author Josh Long
 */

/**
 * Deserializes the response into a [T] instance.
 *
 * Returns `null` when the model response is empty or contains no parsable
 * content, matching the `@Nullable` contract of the underlying
 * [ChatClient.CallResponseSpec.entity] method. The previous implementation
 * used an unchecked `as T` cast which caused an eager
 * [NullPointerException] the moment the model returned no content.
 */
inline fun <reified T : Any> ChatClient.CallResponseSpec.entity(): T? =
	entity(object : ParameterizedTypeReference<T>() {})

inline fun <reified T : Any> ChatClient.CallResponseSpec.responseEntity(): ResponseEntity<ChatResponse, T> =
	responseEntity(object : ParameterizedTypeReference<T>() {}) 
