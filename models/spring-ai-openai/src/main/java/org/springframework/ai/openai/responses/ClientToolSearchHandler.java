/*
 * Copyright 2023-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.springframework.ai.openai.responses;

import java.util.List;

/**
 * Resolves an OpenAI client-executed tool search to registered local tool names. An
 * advisor may install an implementation in the request options, allowing tool discovery
 * to use its own index without changing the Responses model.
 *
 * @since 2.1.0
 */
@FunctionalInterface
public interface ClientToolSearchHandler {

	/**
	 * @param arguments the JSON arguments from the provider's tool search call
	 * @return names of local tools to expose in the matching search output
	 */
	List<String> search(String arguments);

}
