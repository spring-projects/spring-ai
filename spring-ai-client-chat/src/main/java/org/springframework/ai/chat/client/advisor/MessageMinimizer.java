/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client.advisor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.messages.part.MediaPart;
import org.springframework.ai.chat.messages.part.MessagePart;
import org.springframework.ai.chat.messages.part.OpaquePayload;
import org.springframework.ai.chat.messages.part.ReasoningPart;
import org.springframework.ai.chat.messages.part.TextPart;
import org.springframework.ai.chat.messages.part.ToolCallPart;
import org.springframework.ai.chat.messages.part.ToolResultPart;
import org.springframework.ai.chat.messages.part.UnknownPart;
import org.springframework.ai.minimization.DataMinimizationPolicy;
import org.springframework.ai.minimization.SensitiveDataMatch;
import org.springframework.util.Assert;

/**
 * Rewrites sensitive text in a {@link Message} and its parts. Signed reasoning, signed
 * text, signed tool calls, signed tool results, unknown parts, and part payloads cannot
 * be rewritten, so a match there blocks the message.
 *
 * @author Lordwill Kandiro
 * @since 2.1.2
 */
public final class MessageMinimizer {

	/**
	 * Metadata key that OpenAI replays when an assistant message has no reasoning parts.
	 */
	static final String REASONING_CONTENT = "reasoningContent";

	static final String THINKING = "thinking";

	static final String THINKING_CONTENT = "thinking_content";

	static final String OPENAI_TOOL_CALL_ADDITIONAL_PROPERTIES = "openai.tool_calls.additional_properties";

	private final DataMinimizationPolicy policy;

	public MessageMinimizer(DataMinimizationPolicy policy) {
		Assert.notNull(policy, "policy must not be null");
		this.policy = policy;
	}

	/**
	 * Sanitize one message.
	 * @param message the message to inspect
	 * @return the rewrite result
	 */
	public Result sanitize(Message message) {
		Assert.notNull(message, "message must not be null");
		if (message instanceof UserMessage userMessage) {
			return sanitizeUser(userMessage);
		}
		if (message instanceof AssistantMessage assistantMessage) {
			return sanitizeAssistant(assistantMessage);
		}
		if (message instanceof ToolResponseMessage toolResponseMessage) {
			return sanitizeToolResponse(toolResponseMessage);
		}
		if (message instanceof SystemMessage systemMessage) {
			return sanitizeTextMessage(systemMessage, systemMessage.getText(),
					text -> systemMessage.mutate().text(text).build());
		}
		return new Result(message, List.of(), false, false);
	}

	private Result sanitizeUser(UserMessage userMessage) {
		PartsResult result = sanitizeParts(userMessage.getParts());
		if (result.blocked() || !result.changed()) {
			return new Result(userMessage, result.matches(), result.blocked(), false);
		}
		UserMessage sanitized = UserMessage.builder()
			.parts(result.parts())
			.metadata(copyMetadata(userMessage.getMetadata()))
			.build();
		return new Result(sanitized, result.matches(), false, true);
	}

	private Result sanitizeAssistant(AssistantMessage assistantMessage) {
		// mutate() turns a DeepSeek reasoning override into parts, so the scan sees the
		// text that would be replayed.
		AssistantMessage materialized = assistantMessage.mutate().build();
		PartsResult originalParts = assistantMessage.getParts().equals(materialized.getParts())
				? new PartsResult(assistantMessage.getParts(), List.of(), false, false)
				: sanitizeParts(assistantMessage.getParts());
		PartsResult parts = sanitizeParts(materialized.getParts());
		MetadataResult metadata = sanitizeReasoningMetadata(materialized.getMetadata());
		List<SensitiveDataMatch> matches = new ArrayList<>(originalParts.matches());
		matches.addAll(parts.matches());
		matches.addAll(metadata.matches());
		if (originalParts.blocked() || parts.blocked() || metadata.blocked()) {
			return new Result(assistantMessage, matches, true, false);
		}
		if (!originalParts.changed() && originalParts.matches().isEmpty() && !parts.changed() && !metadata.changed()) {
			return new Result(assistantMessage, matches, false, false);
		}
		AssistantMessage sanitized;
		try {
			sanitized = materialized.mutate().replaceParts(parts.parts()).properties(metadata.metadata()).build();
		}
		catch (UnsupportedOperationException ex) {
			// A legacy subclass builder rejects explicit parts. Keep the sanitized
			// content even if the runtime type cannot be preserved.
			sanitized = AssistantMessage.builder().parts(parts.parts()).properties(metadata.metadata()).build();
		}
		return new Result(sanitized, matches, false, true);
	}

	private Result sanitizeToolResponse(ToolResponseMessage toolResponseMessage) {
		PartsResult result = sanitizeParts(toolResponseMessage.getParts());
		if (result.blocked() || !result.changed()) {
			return new Result(toolResponseMessage, result.matches(), result.blocked(), false);
		}
		ToolResponseMessage sanitized = ToolResponseMessage.builder()
			.parts(result.parts())
			.metadata(copyMetadata(toolResponseMessage.getMetadata()))
			.build();
		return new Result(sanitized, result.matches(), false, true);
	}

	private MetadataResult sanitizeReasoningMetadata(Map<String, Object> metadata) {
		Map<String, Object> rewritten = new LinkedHashMap<>(metadata);
		List<SensitiveDataMatch> matches = new ArrayList<>();
		boolean blocked = false;
		boolean changed = false;
		for (String key : List.of(REASONING_CONTENT, THINKING, THINKING_CONTENT)) {
			Object value = rewritten.get(key);
			if (!(value instanceof String text)) {
				continue;
			}
			DataMinimizationPolicy.SanitizeResult result = this.policy.sanitizeJsonWithResult(text);
			matches.addAll(result.matches());
			if (result.blocked()) {
				blocked = true;
			}
			else if (!result.matches().isEmpty()) {
				rewritten.put(key, result.text());
				changed = true;
			}
		}
		MetadataResult toolCalls = sanitizeToolCallMetadata(rewritten.get(OPENAI_TOOL_CALL_ADDITIONAL_PROPERTIES));
		matches.addAll(toolCalls.matches());
		blocked |= toolCalls.blocked();
		if (toolCalls.changed()) {
			rewritten.put(OPENAI_TOOL_CALL_ADDITIONAL_PROPERTIES, toolCalls.metadata());
			changed = true;
		}
		if (blocked) {
			return new MetadataResult(copyMetadata(metadata), matches, true, false);
		}
		return new MetadataResult(changed ? rewritten : copyMetadata(metadata), matches, false, changed);
	}

	private MetadataResult sanitizeToolCallMetadata(@Nullable Object value) {
		if (!(value instanceof Map<?, ?> rawMap)) {
			return new MetadataResult(Map.of(), List.of(), false, false);
		}
		Map<String, Object> rewritten = new LinkedHashMap<>();
		List<SensitiveDataMatch> matches = new ArrayList<>();
		boolean blocked = false;
		boolean changed = false;
		for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
			Object mapValue = entry.getValue();
			if (entry.getKey() instanceof String id && mapValue instanceof String json) {
				DataMinimizationPolicy.SanitizeResult result = this.policy.sanitizeJsonWithResult(json);
				matches.addAll(result.matches());
				if (result.blocked()) {
					blocked = true;
					rewritten.put(id, json);
				}
				else if (!result.matches().isEmpty()) {
					rewritten.put(id, result.text());
					changed = true;
				}
				else {
					rewritten.put(id, json);
				}
			}
			else if (entry.getKey() instanceof String id) {
				rewritten.put(id, mapValue);
			}
		}
		return new MetadataResult(rewritten, matches, blocked, changed);
	}

	/**
	 * Rewrites the text in a list of parts, keeping every part in place and preserving
	 * media, payloads, and attributes. {@link TextPart}s are redacted directly,
	 * {@link ToolCallPart} arguments are redacted, and {@link ToolResultPart} content is
	 * rewritten recursively. A match in an {@link UnknownPart}, in a part payload, or in
	 * content that carries a payload blocks the message, because that data is replayed
	 * verbatim.
	 */
	private PartsResult sanitizeParts(List<MessagePart> parts) {
		List<MessagePart> out = new ArrayList<>(parts.size());
		List<SensitiveDataMatch> matches = new ArrayList<>();
		boolean blocked = false;
		boolean changed = false;
		for (MessagePart part : parts) {
			if (part instanceof TextPart textPart) {
				PartsResult payload = sanitizeVerbatimPayload(textPart.payload());
				matches.addAll(payload.matches());
				if (payload.blocked()) {
					blocked = true;
				}
				DataMinimizationPolicy.SanitizeResult result = this.policy.sanitizeJsonWithResult(textPart.text());
				matches.addAll(result.matches());
				if (result.blocked() || (textPart.payload() != null && !result.matches().isEmpty())) {
					// A payload has to be replayed unchanged. Rewriting signed text would
					// leave a signature that no longer matches.
					blocked = true;
					out.add(textPart);
				}
				else if (!result.matches().isEmpty()) {
					changed = true;
					out.add(new TextPart(result.text(), textPart.payload(), textPart.attributes()));
				}
				else {
					out.add(textPart);
				}
			}
			else if (part instanceof ToolCallPart toolCallPart) {
				PartsResult payload = sanitizeVerbatimPayload(toolCallPart.payload());
				matches.addAll(payload.matches());
				if (payload.blocked()) {
					blocked = true;
				}
				AssistantMessage.ToolCall call = toolCallPart.toolCall();
				if (call.arguments() == null) {
					out.add(toolCallPart);
					continue;
				}
				DataMinimizationPolicy.SanitizeResult result = this.policy.sanitizeJsonWithResult(call.arguments());
				matches.addAll(result.matches());
				if (result.blocked() || (toolCallPart.payload() != null && !result.matches().isEmpty())) {
					// Same rule as signed text: rewriting arguments would invalidate the
					// payload that has to be replayed with the call.
					blocked = true;
					out.add(toolCallPart);
				}
				else if (!result.matches().isEmpty()) {
					changed = true;
					AssistantMessage.ToolCall sanitizedCall = new AssistantMessage.ToolCall(call.id(), call.type(),
							call.name(), result.text());
					out.add(new ToolCallPart(sanitizedCall, toolCallPart.payload(), toolCallPart.attributes()));
				}
				else {
					out.add(toolCallPart);
				}
			}
			else if (part instanceof ReasoningPart reasoningPart) {
				PartsResult reasoning = sanitizeReasoning(reasoningPart);
				matches.addAll(reasoning.matches());
				if (reasoning.blocked()) {
					blocked = true;
					out.add(reasoningPart);
				}
				else if (reasoning.changed()) {
					changed = true;
					out.add(reasoning.parts().get(0));
				}
				else {
					out.add(reasoningPart);
				}
			}
			else if (part instanceof ToolResultPart resultPart) {
				PartsResult payload = sanitizeVerbatimPayload(resultPart.payload());
				matches.addAll(payload.matches());
				PartsResult inner = sanitizeParts(resultPart.content());
				matches.addAll(inner.matches());
				if (payload.blocked() || inner.blocked() || (resultPart.payload() != null && inner.changed())) {
					// Same rule as signed text: rewriting the content would invalidate
					// the payload that has to be replayed with the result.
					blocked = true;
					out.add(resultPart);
				}
				else if (inner.changed()) {
					changed = true;
					out.add(new ToolResultPart(resultPart.id(), resultPart.name(), inner.parts(), resultPart.isError(),
							resultPart.payload(), resultPart.attributes()));
				}
				else {
					out.add(resultPart);
				}
			}
			else if (part instanceof UnknownPart unknownPart) {
				PartsResult unknown = sanitizeUnknown(unknownPart);
				matches.addAll(unknown.matches());
				if (unknown.blocked()) {
					blocked = true;
				}
				out.add(unknownPart);
			}
			else if (part instanceof MediaPart mediaPart) {
				PartsResult payload = sanitizeVerbatimPayload(mediaPart.payload());
				matches.addAll(payload.matches());
				if (payload.blocked()) {
					blocked = true;
				}
				out.add(mediaPart);
			}
			else {
				out.add(part);
			}
		}
		return new PartsResult(List.copyOf(out), List.copyOf(matches), blocked, changed);
	}

	private PartsResult sanitizeVerbatimPayload(@Nullable OpaquePayload payload) {
		if (payload == null) {
			return new PartsResult(List.of(), List.of(), false, false);
		}
		DataMinimizationPolicy.SanitizeResult result = this.policy.sanitizeJsonWithResult(payload.data());
		boolean blocked = result.blocked() || !result.matches().isEmpty();
		return new PartsResult(List.of(), result.matches(), blocked, false);
	}

	private PartsResult sanitizeUnknown(UnknownPart unknownPart) {
		List<SensitiveDataMatch> matches = new ArrayList<>();
		DataMinimizationPolicy.SanitizeResult raw = this.policy.sanitizeJsonWithResult(unknownPart.rawJson());
		matches.addAll(raw.matches());
		boolean blocked = raw.blocked() || !raw.matches().isEmpty();
		OpaquePayload payload = unknownPart.payload();
		if (payload != null) {
			DataMinimizationPolicy.SanitizeResult payloadResult = this.policy.sanitizeJsonWithResult(payload.data());
			matches.addAll(payloadResult.matches());
			blocked |= payloadResult.blocked() || !payloadResult.matches().isEmpty();
		}
		return new PartsResult(List.of(unknownPart), List.copyOf(matches), blocked, false);
	}

	private PartsResult sanitizeReasoning(ReasoningPart reasoningPart) {
		String text = reasoningPart.text();
		String summary = reasoningPart.summary();
		DataMinimizationPolicy.SanitizeResult textResult = (text != null) ? this.policy.sanitizeJsonWithResult(text)
				: new DataMinimizationPolicy.SanitizeResult("", List.of(), false);
		DataMinimizationPolicy.SanitizeResult summaryResult = (summary != null)
				? this.policy.sanitizeJsonWithResult(summary)
				: new DataMinimizationPolicy.SanitizeResult("", List.of(), false);
		List<SensitiveDataMatch> matches = new ArrayList<>(textResult.matches());
		matches.addAll(summaryResult.matches());
		PartsResult payload = sanitizeVerbatimPayload(reasoningPart.payload());
		matches.addAll(payload.matches());
		if (payload.blocked()) {
			return new PartsResult(List.of(reasoningPart), List.copyOf(matches), true, false);
		}
		if (matches.isEmpty()) {
			return new PartsResult(List.of(reasoningPart), List.of(), false, false);
		}
		// A payload has to be replayed unchanged. Rewriting the visible reasoning would
		// leave a signature that no longer matches, so a match blocks the call.
		if (reasoningPart.payload() != null || textResult.blocked() || summaryResult.blocked()) {
			return new PartsResult(List.of(reasoningPart), List.copyOf(matches), true, false);
		}
		ReasoningPart rewritten = new ReasoningPart(text != null ? textResult.text() : null,
				summary != null ? summaryResult.text() : null, null, reasoningPart.attributes());
		return new PartsResult(List.of(rewritten), List.copyOf(matches), false, true);
	}

	private static Map<String, Object> copyMetadata(Map<String, Object> metadata) {
		return Collections.unmodifiableMap(new LinkedHashMap<>(metadata));
	}

	private Result sanitizeTextMessage(Message originalMessage, @Nullable String text,
			Function<String, Message> rebuild) {
		if (text == null) {
			return new Result(originalMessage, List.of(), false, false);
		}
		DataMinimizationPolicy.SanitizeResult result = this.policy.sanitizeJsonWithResult(text);
		if (result.blocked()) {
			return new Result(originalMessage, result.matches(), true, false);
		}
		if (result.matches().isEmpty()) {
			return new Result(originalMessage, List.of(), false, false);
		}
		return new Result(rebuild.apply(result.text()), result.matches(), false, true);
	}

	/**
	 * Outcome of {@link #sanitize(Message)}.
	 *
	 * @param message the original or rewritten message
	 * @param matches the matches that were found
	 * @param blocked {@code true} when the message cannot be rewritten safely
	 * @param changed {@code true} when {@code message} is a rewritten copy
	 */
	public record Result(Message message, List<SensitiveDataMatch> matches, boolean blocked, boolean changed) {

		public Result {
			Assert.notNull(message, "message must not be null");
			Assert.notNull(matches, "matches must not be null");
			matches = List.copyOf(matches);
		}

		/**
		 * The number of matches found in the message.
		 * @return the match count
		 */
		public int matchCount() {
			return this.matches.size();
		}

	}

	private record PartsResult(List<MessagePart> parts, List<SensitiveDataMatch> matches, boolean blocked,
			boolean changed) {
	}

	private record MetadataResult(Map<String, Object> metadata, List<SensitiveDataMatch> matches, boolean blocked,
			boolean changed) {
	}

}
