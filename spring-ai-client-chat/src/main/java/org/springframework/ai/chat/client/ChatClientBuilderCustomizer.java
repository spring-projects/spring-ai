/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client;

/**
 * Callback interface that can be used to customize a {@link ChatClient.Builder
 * ChatClient.Builder}.
 *
 * @author Christian Tzolov
 * @author Mark Pollack
 * @author Josh Long
 * @author Arjen Poutsma
 * @since 2.0.0
 */
@FunctionalInterface
public interface ChatClientBuilderCustomizer {

	/**
	 * Callback to customize a {@link ChatClient.Builder ChatClient.Builder} instance.
	 * @param chatClientBuilder the client builder to customize
	 */
	void customize(ChatClient.Builder chatClientBuilder);

}
