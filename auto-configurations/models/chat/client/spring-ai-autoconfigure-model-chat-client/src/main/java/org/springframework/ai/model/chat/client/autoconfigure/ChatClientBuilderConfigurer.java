/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.chat.client.autoconfigure;

import java.util.List;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClientBuilderCustomizer;
import org.springframework.ai.chat.client.ChatClientCustomizer;

/**
 * Builder for configuring a {@link ChatClient.Builder}.
 *
 * @author Christian Tzolov
 * @author Mark Pollack
 * @author Josh Long
 * @author Arjen Poutsma
 * @since 1.0.0 M1
 */
public class ChatClientBuilderConfigurer {

	private @Nullable List<ChatClientCustomizer> customizers;

	private @Nullable List<ChatClientBuilderCustomizer> builderCustomizers;

	@Deprecated(since = "2.0.0", forRemoval = true)
	void setChatClientCustomizers(List<ChatClientCustomizer> customizers) {
		this.customizers = customizers;
	}

	void setChatClientBuilderCustomizers(List<ChatClientBuilderCustomizer> builderCustomizers) {
		this.builderCustomizers = builderCustomizers;
	}

	/**
	 * Configure the specified {@link ChatClient.Builder}. The builder can be further
	 * tuned and default settings can be overridden.
	 * @param builder the {@link ChatClient.Builder} instance to configure
	 * @return the configured builder
	 */
	public ChatClient.Builder configure(ChatClient.Builder builder) {
		applyCustomizers(builder);
		return builder;
	}

	@SuppressWarnings("removal")
	private void applyCustomizers(ChatClient.Builder builder) {
		if (this.customizers != null) {
			for (ChatClientCustomizer customizer : this.customizers) {
				customizer.customize(builder);
			}
		}
		if (this.builderCustomizers != null) {
			for (ChatClientBuilderCustomizer customizer : this.builderCustomizers) {
				customizer.customize(builder);
			}
		}
	}

}
