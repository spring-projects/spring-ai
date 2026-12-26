/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client;

import java.util.function.Consumer;

/**
 * Configuration options for the ChatClient request.
 *
 * Preset advisors parameters that can be passed as configuration options to the Advisor
 * context.
 *
 * @author Christian Tzolov
 */

public final class AdvisorParams {

	private AdvisorParams() {
	}

	/**
	 * Advisor parameter that enables provider-native structured output for all
	 * {@code entity()} calls on a prompt. When set, the JSON schema is delivered to the
	 * AI provider as an API-level constraint rather than appended as prompt text.
	 *
	 * <p>
	 * <b>Not enabled by default</b> because native structured output support varies
	 * across models and providers. Known limitations:
	 * <ul>
	 * <li><b>Ollama</b>: models with a built-in reasoning/thinking mode (e.g.
	 * {@code qwen3:8b}, {@code qwen3.5:9b}) may return plain text instead of JSON,
	 * causing deserialization failures.</li>
	 * <li><b>OpenAI</b>: the Structured Outputs API does not accept a top-level JSON
	 * array schema. Requesting a {@code List<T>} will fail; wrap the list in a container
	 * record or use the default prompt-based approach instead.</li>
	 * </ul>
	 *
	 * <p>
	 * For per-call control prefer
	 * {@link ChatClient.EntityParamSpec#useProviderStructuredOutput()}.
	 */
	public static final Consumer<ChatClient.AdvisorSpec> ENABLE_NATIVE_STRUCTURED_OUTPUT = a -> a
		.param(ChatClientAttributes.STRUCTURED_OUTPUT_NATIVE.getKey(), true);

	/**
	 * Controls whether a
	 * {@link org.springframework.ai.chat.client.advisor.ToolCallingAdvisor} is
	 * automatically added to the chain. Auto-registration is enabled by default so that
	 * tools injected at runtime by another advisor are handled correctly even when no
	 * static tools are configured. No explicit
	 * {@link org.springframework.ai.chat.client.advisor.api.ToolAdvisor} must be present.
	 * Pass {@code false} to opt out:
	 *
	 * <pre>{@code
	 * client.prompt()
	 *     .tools(myTool)
	 *     .advisors(AdvisorParams.toolCallingAdvisorAutoRegister(false))
	 *     .call();
	 * }</pre>
	 */
	public static Consumer<ChatClient.AdvisorSpec> toolCallingAdvisorAutoRegister(boolean enabled) {
		return a -> a.param(ChatClientAttributes.TOOL_CALLING_ADVISOR_AUTO_REGISTER.getKey(), enabled);
	}

	/**
	 * @deprecated since 2.0.0 in favor of
	 * {@link #toolCallingAdvisorAutoRegister(boolean)}.
	 */
	@Deprecated(since = "2.0.0", forRemoval = true)
	public static Consumer<ChatClient.AdvisorSpec> toolCallAdvisorAutoRegister(boolean enabled) {
		return toolCallingAdvisorAutoRegister(enabled);
	}

}
