/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.observation.conventions;

/**
 * Collection of systems providing AI functionality. Inspired by the OpenTelemetry
 * Semantic Conventions for Generative AI.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 * @see <a href="https://opentelemetry.io/docs/specs/semconv/gen-ai">OpenTelemetry
 * Semantic Conventions for Generative AI</a>.
 */
public enum AiProvider {

	// @formatter:off

	/**
	 * AI system provided by Anthropic.
	 */
	ANTHROPIC("anthropic"),

	/**
	 * AI system provided by Bedrock Converse.
	 */
	BEDROCK_CONVERSE("bedrock_converse"),

	/**
	 * AI system provided by DeepSeek.
	 */
	DEEPSEEK("deepseek"),

	/**
	 * AI system provided by ElevenLabs.
	 */
	ELEVENLABS("elevenlabs"),

	/**
	 * AI system provided by Google Gen AI.
	 */
	GOOGLE_GENAI_AI("google_genai"),

	/**
	 * AI system provided by Mistral.
	 */
	MISTRAL_AI("mistral_ai"),

	/**
	 * AI system provided by Ollama.
	 */
	OLLAMA("ollama"),

	/**
	 * AI system provided by ONNX.
	 */
	ONNX("onnx"),

	/**
	 * AI system provided by OpenAI.
	 */
	OPENAI("openai"),

	/**
	 * AI system provided by Spring AI.
	 */
	SPRING_AI("spring_ai"),

	/**
	 * AI system provided by Stability AI.
	 */
	STABILITY_AI("stability_ai"),

	/**
	 * AI system serving the System One protocol: TypeSafe Jev, Laya or Ollama.
	 */
	SYSTEMONE("systemone"),

	/**
	 * AI system provided by Vertex AI.
	 */
	VERTEX_AI("vertex_ai"),

	/**
	 * AI system provided by Voyage AI.
	 */
	VOYAGE_AI("voyage_ai");

	private final String value;

	AiProvider(String value) {
		this.value = value;
	}

	/**
	 * Return the value of the provider.
	 * @return the value of the provider
	 */
	public String value() {
		return this.value;
	}

	// @formatter:on

}
