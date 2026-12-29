/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.anthropic;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.regex.Pattern;

import com.anthropic.core.ObjectMappers;
import com.anthropic.models.messages.ContentBlockParam;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.MessageParam;
import com.anthropic.models.messages.ToolUnion;
import com.fasterxml.jackson.databind.JsonNode;
import org.jspecify.annotations.Nullable;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.part.MessagePart;
import org.springframework.ai.chat.messages.part.ReasoningPart;

/**
 * Keeps thinking blocks out of a request in which Anthropic would reject them. The newer
 * Claude models tie each thinking block to what they read before it: the system prompt,
 * the tools, the earlier messages and the thinking block before it. A block sent back
 * after any of these changed fails the request with a 400 error, "The block is bound to a
 * different conversation".
 * <p>
 * A reply's thinking is therefore stamped with a fingerprint of the request it answered
 * ({@link #ATTRIBUTE}). When the reply is sent back, the fingerprint is computed again
 * over what the new request holds before the thinking, which is left out where the two
 * differ. The fingerprint is taken from the request as Anthropic gets it, so it does not
 * matter what changed it: a chat memory, a compaction, an advisor, the format
 * instructions of a structured output or a tool.
 * <p>
 * The fingerprint follows the documented rules of Anthropic's own check: cache markers
 * and the order of tools and of JSON keys do not count, the oldest thinking blocks may be
 * missing, and one missing in between invalidates the next. What comes before a thinking
 * block in its own reply counts as well, including the citations of a text, which are not
 * sent back. For a file sent by URL Anthropic compares the content. The fingerprint
 * ignores the query of the URL, which changes each time a URL is signed. Thinking without
 * a fingerprint, from an earlier version for example, is sent back unless thinking before
 * it was left out.
 *
 * @author Christian Tzolov
 * @since 2.1.2
 * @see <a href=
 * "https://platform.claude.com/docs/en/build-with-claude/preserved-thinking/prefix-checks">Prefix
 * checks</a>
 */
final class ThinkingPrefix {

	/** Attribute of a {@link ReasoningPart} that holds the fingerprint. */
	static final String ATTRIBUTE = "anthropicThinkingPrefix";

	/** Leads every fingerprint; changes with the way it is computed. */
	private static final String VERSION = "1";

	private static final String NONE = "-";

	private static final String ADJACENT = "+";

	/**
	 * The models released before the check, a closed list, also with the prefix or suffix
	 * of a cloud provider or a gateway. A model that is not on it, or a deployment name
	 * that does not tell the model, is taken to run the check.
	 */
	private static final Pattern MODELS_WITHOUT_CHECK = Pattern
		.compile("(.*[./-])?claude-([34]([-.].*)?|(opus|sonnet|haiku)-4([-@.:].*)?|mythos-preview"
				+ "|(opus|sonnet|fable|mythos)-5([-@]\\d{8}|@default)?(-v\\d+(:\\d+)?)?(:[a-z]+)?)");

	private ThinkingPrefix() {
	}

	/** Whether the model checks what comes before a thinking block. */
	static boolean isCheckedBy(String model) {
		return !MODELS_WITHOUT_CHECK.matcher(model).matches();
	}

	/**
	 * The request without the thinking whose prefix changed.
	 * @param request the request, with all the thinking of the history
	 * @param history the messages the request was created from, for the fingerprints
	 * @return the same request when there is nothing to leave out
	 */
	static MessageCreateParams withoutChanged(MessageCreateParams request, List<Message> history) {
		// The caller of the API that sets block_binding decides what a mismatch does
		if (!isCheckedBy(request.model().asString()) || hasBlockBinding(request)) {
			return request;
		}
		Map<String, Stamp> stamps = stamps(history);
		if (stamps.isEmpty()) {
			return request;
		}
		byte[] prefix = start(request);
		String previous = null;
		boolean changed = false;
		List<MessageParam> messages = new ArrayList<>(request.messages().size());
		for (MessageParam message : request.messages()) {
			if (!message.isAssistant() || !message.content().isContentBlockParams()) {
				messages.add(message);
				prefix = next(prefix, message);
				continue;
			}
			List<ContentBlockParam> blocks = message.content().asContentBlockParams();
			List<ContentBlockParam> kept = new ArrayList<>(blocks.size());
			byte[] current = open(prefix, "assistant");
			for (ContentBlockParam block : blocks) {
				String thinking = thinkingData(block);
				if (thinking == null) {
					current = next(current, tree(block));
					kept.add(block);
					continue;
				}
				Stamp stamp = stamps.get(thinking);
				if ((stamp != null) ? stamp.matches(hex(current), previous) : !changed) {
					previous = thinking;
					kept.add(block);
				}
				else {
					changed = true;
				}
			}
			// A message that held only thinking is gone
			if (!kept.isEmpty()) {
				messages
					.add((kept.size() == blocks.size()) ? message : MessageParam.ofAssistantOfContentBlockParams(kept));
				prefix = current;
			}
		}
		return changed ? request.toBuilder().messages(messages).build() : request;
	}

	private static boolean hasBlockBinding(MessageCreateParams request) {
		return request.thinking()
			.flatMap(thinking -> thinking.adaptive())
			.map(adaptive -> adaptive._additionalProperties().containsKey("block_binding"))
			.orElse(false);
	}

	/** The fingerprints of the history's thinking, by the opaque data of the block. */
	private static Map<String, Stamp> stamps(List<Message> history) {
		Map<String, Stamp> stamps = new HashMap<>();
		for (Message message : history) {
			if (message instanceof AssistantMessage assistant) {
				for (ReasoningPart reasoning : assistant.getReasoning()) {
					Stamp stamp = Stamp.parse(reasoning.attributes().get(ATTRIBUTE));
					if (stamp != null && reasoning.payload() != null) {
						stamps.put(reasoning.payload().data(), stamp);
					}
				}
			}
		}
		return stamps;
	}

	/** The opaque data of a thinking block, {@code null} for any other block. */
	private static @Nullable String thinkingData(ContentBlockParam block) {
		if (block.isThinking()) {
			return block.asThinking().signature();
		}
		return block.isRedactedThinking() ? block.asRedactedThinking().data() : null;
	}

	private static byte[] start(MessageCreateParams request) {
		MessageDigest digest = sha256();
		request.system().ifPresent(system -> blocks(tree(system)).forEach(block -> update(digest, block)));
		update(digest, "tools");
		// The order of the tools does not count
		request.tools()
			.ifPresent(tools -> tools.stream()
				.map(ThinkingPrefix::fingerprint)
				.sorted()
				.forEach(tool -> update(digest, tool)));
		return digest.digest();
	}

	private static String fingerprint(ToolUnion tool) {
		MessageDigest digest = sha256();
		update(digest, tree(tool));
		return hex(digest.digest());
	}

	/** The prefix followed by a message. */
	private static byte[] next(byte[] prefix, MessageParam message) {
		JsonNode json = tree(message);
		byte[] next = open(prefix, json.path("role").asText());
		for (JsonNode block : blocks(json.path("content"))) {
			String type = block.path("type").asText();
			if (!"thinking".equals(type) && !"redacted_thinking".equals(type)) {
				next = next(next, block);
			}
		}
		return next;
	}

	/** The prefix followed by the start of a message. */
	private static byte[] open(byte[] prefix, String role) {
		MessageDigest digest = sha256();
		digest.update(prefix);
		update(digest, role);
		return digest.digest();
	}

	/** The prefix followed by a content block. */
	private static byte[] next(byte[] prefix, JsonNode block) {
		MessageDigest digest = sha256();
		digest.update(prefix);
		update(digest, block);
		return digest.digest();
	}

	private static JsonNode tree(Object value) {
		return ObjectMappers.jsonMapper().valueToTree(value);
	}

	/** The blocks of a content. A text is one text block. */
	private static Iterable<JsonNode> blocks(JsonNode content) {
		return content.isTextual() ? List
			.of(ObjectMappers.jsonMapper().createObjectNode().put("type", "text").put("text", content.textValue()))
				: content;
	}

	/** Adds a JSON value whatever the order of its keys, without its cache markers. */
	private static void update(MessageDigest digest, JsonNode json) {
		if (json.isObject()) {
			TreeSet<String> names = new TreeSet<>();
			json.fieldNames().forEachRemaining(names::add);
			names.remove("cache_control");
			update(digest, "{" + names.size());
			for (String name : names) {
				update(digest, name);
				JsonNode value = json.get(name);
				if ("source".equals(name) && "url".equals(value.path("type").asText())) {
					update(digest, withoutQuery(value.path("url").asText()));
				}
				else {
					update(digest, value);
				}
			}
		}
		else if (json.isArray()) {
			update(digest, "[" + json.size());
			json.forEach(item -> update(digest, item));
		}
		else {
			update(digest, json.getNodeType().name());
			update(digest, json.asText());
		}
	}

	private static String withoutQuery(String url) {
		int query = url.indexOf('?');
		return (query >= 0) ? url.substring(0, query) : url;
	}

	/** Length-prefixed, so that two texts never read as one. */
	private static void update(MessageDigest digest, String text) {
		byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
		digest.update(ByteBuffer.allocate(Integer.BYTES).putInt(bytes.length).array());
		digest.update(bytes);
	}

	private static String id(@Nullable String thinkingData) {
		return (thinkingData != null) ? hex(sha256().digest(thinkingData.getBytes(StandardCharsets.UTF_8))) : NONE;
	}

	/** 128 bits are plenty to notice a change. */
	private static String hex(byte[] digest) {
		return HexFormat.of().formatHex(digest, 0, 16);
	}

	private static MessageDigest sha256() {
		try {
			return MessageDigest.getInstance("SHA-256");
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("SHA-256 is not available", ex);
		}
	}

	/**
	 * A reply while it is received, for the fingerprints of its thinking. Its parts are
	 * added in the order of the content blocks.
	 */
	static final class Reply {

		private final MessageCreateParams request;

		private final Function<MessagePart, List<ContentBlockParam>> converter;

		/** Added since the last thinking; {@code null} for a part that changes. */
		private final List<@Nullable MessagePart> pending = new ArrayList<>();

		private byte @Nullable [] prefix;

		private @Nullable String previous;

		private boolean afterThinking;

		/**
		 * Creates an empty reply.
		 * @param request the request, as sent
		 * @param converter converts a part to what is sent back for it
		 */
		Reply(MessageCreateParams request, Function<MessagePart, List<ContentBlockParam>> converter) {
			this.request = request;
			this.converter = converter;
		}

		/** Adds a part other than thinking. */
		void add(MessagePart part) {
			this.pending.add(part);
		}

		/**
		 * Adds a part that is not sent back as it was received. The thinking after it in
		 * this reply can never be sent back.
		 */
		void addChanged() {
			this.pending.add(null);
		}

		/**
		 * Adds a thinking block.
		 * @param data the signature, or the data of redacted thinking
		 * @return the attributes of its part
		 */
		Map<String, String> addThinking(String data) {
			if (!isCheckedBy(this.request.model().asString())) {
				return Map.of();
			}
			byte[] current = this.prefix;
			if (current == null) {
				current = start(this.request);
				for (MessageParam message : this.request.messages()) {
					current = next(current, message);
					if (message.isAssistant() && message.content().isContentBlockParams()) {
						for (ContentBlockParam block : message.content().asContentBlockParams()) {
							String thinking = thinkingData(block);
							this.previous = (thinking != null) ? thinking : this.previous;
						}
					}
				}
				current = open(current, "assistant");
			}
			for (MessagePart part : this.pending) {
				List<ContentBlockParam> blocks = (part != null) ? this.converter.apply(part) : List.of();
				if (blocks.isEmpty()) {
					// Not sent back: a prefix that no request has
					current = open(current, "changed");
				}
				for (ContentBlockParam block : blocks) {
					current = next(current, tree(block));
				}
			}
			this.afterThinking = this.afterThinking && this.pending.isEmpty();
			Stamp stamp = new Stamp(hex(current), (this.afterThinking ? ADJACENT : "") + id(this.previous));
			this.pending.clear();
			this.prefix = current;
			this.previous = data;
			this.afterThinking = true;
			return Map.of(ATTRIBUTE, stamp.toString());
		}

	}

	/**
	 * A fingerprint.
	 *
	 * @param prefix the digest of the system prompt, the tools, the messages and the
	 * reply up to the thinking
	 * @param previous the thinking block before, or {@link #NONE}, led by
	 * {@link #ADJACENT} when nothing is in between
	 */
	private record Stamp(String prefix, String previous) {

		static @Nullable Stamp parse(@Nullable String value) {
			String[] fields = (value != null) ? value.split(":") : new String[0];
			return (fields.length == 3 && VERSION.equals(fields[0])) ? new Stamp(fields[1], fields[2]) : null;
		}

		/**
		 * The oldest thinking may be missing: then there is no block before. Adjacent
		 * blocks are sent together or not at all.
		 */
		boolean matches(String prefix, @Nullable String previous) {
			if (!this.prefix.equals(prefix)) {
				return false;
			}
			boolean adjacent = this.previous.startsWith(ADJACENT);
			return (previous == null) ? !adjacent
					: this.previous.substring(adjacent ? ADJACENT.length() : 0).equals(id(previous));
		}

		@Override
		public String toString() {
			return VERSION + ":" + this.prefix + ":" + this.previous;
		}

	}

}
