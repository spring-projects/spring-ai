/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.minimization;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Rewrites sensitive values inside JSON without breaking the surrounding syntax.
 * <p>
 * A JSON object or array is rewritten key by key and value by value. A string value that
 * itself holds JSON is rewritten the same way. Text that is one JSON string, such as the
 * result of a tool that returns text, is decoded, rewritten, and encoded again. Anything
 * else is sanitized as plain text, and the result is checked again after JSON escapes are
 * decoded. JSON with duplicate keys is blocked, because a parser keeps only the last
 * value of a repeated key.
 */
final class JsonSanitizer {

	/**
	 * Deepest nesting of JSON held inside JSON strings that is still rewritten. Deeper
	 * input is blocked when it holds a match.
	 */
	private static final int MAX_DEPTH = 8;

	/**
	 * Value used to test whether a key alone marks its value as sensitive.
	 */
	private static final String KEY_PROBE_VALUE = "xxxxxxxxxxxxxxxx";

	private static final JsonMapper MAPPER = JsonMapper.builder()
		.enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
		.enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
		.enable(DeserializationFeature.USE_BIG_INTEGER_FOR_INTS)
		.build();

	private JsonSanitizer() {
	}

	static DataMinimizationPolicy.SanitizeResult sanitize(DataMinimizationPolicy policy, String json) {
		return sanitize(policy, json, 0);
	}

	private static DataMinimizationPolicy.SanitizeResult sanitize(DataMinimizationPolicy policy, String json,
			int depth) {
		JsonNode root = json.trim().startsWith("\"") ? readTree(json) : readContainer(json);
		if (root == null) {
			return sanitizePlain(policy, json);
		}
		if (hasDuplicateKeys(json)) {
			return blockDuplicateKeys(policy, json);
		}
		Walk walk = new Walk(policy, depth);
		JsonNode rewritten = walk.node(root, null);
		if (walk.blocked) {
			return new DataMinimizationPolicy.SanitizeResult(json, walk.matches, true);
		}
		if (!walk.changed) {
			return new DataMinimizationPolicy.SanitizeResult(json, List.of(), false);
		}
		String text;
		try {
			text = MAPPER.writeValueAsString(rewritten);
		}
		catch (JacksonException ex) {
			return new DataMinimizationPolicy.SanitizeResult(json, walk.matches, true);
		}
		// A custom detector can still match a rewritten key beside its new value. Such
		// text is blocked rather than forwarded. A placeholder is not a leftover.
		if (hasLeftover(policy, rewritten, null, 0, walk.recheckTexts)) {
			return new DataMinimizationPolicy.SanitizeResult(json, walk.matches, true);
		}
		return new DataMinimizationPolicy.SanitizeResult(text, walk.matches, false);
	}

	private static boolean hasLeftover(DataMinimizationPolicy policy, JsonNode node, @Nullable String key, int depth,
			Map<JsonNode, String> recheckTexts) {
		if (key != null && node.isContainer() && keyMarksSecret(policy, key)) {
			return true;
		}
		if (node instanceof ObjectNode object) {
			for (var entry : object.properties()) {
				if (hasLeftover(policy, entry.getValue(), entry.getKey(), depth, recheckTexts)) {
					return true;
				}
			}
			return false;
		}
		if (node instanceof ArrayNode array) {
			for (JsonNode element : array) {
				if (hasLeftover(policy, element, key, depth, recheckTexts)) {
					return true;
				}
			}
			return false;
		}
		if (!node.isTextual() && !node.isNumber()) {
			return false;
		}
		String value = recheckTexts.getOrDefault(node, node.asText());
		// Check nested JSON as a tree. A raw scan of the JSON text would treat a
		// placeholder beside api_key as a leftover secret.
		if (node.isTextual() && looksLikeJson(value)) {
			JsonNode nested = readContainer(value);
			if (nested != null) {
				if (depth >= MAX_DEPTH) {
					DataMinimizationPolicy.SanitizeResult plain = sanitizePlain(policy, value);
					return !plain.matches().isEmpty() || plain.blocked();
				}
				return hasLeftover(policy, nested, null, depth + 1, recheckTexts);
			}
		}
		if (!policy.detect(value).isEmpty()) {
			return true;
		}
		String decoded = unescapeJson(value);
		if (!decoded.equals(value) && !policy.detect(decoded).isEmpty()) {
			return true;
		}
		if (key != null && keyAndValueMatch(policy, key, value)) {
			return true;
		}
		return key != null && !decoded.equals(value) && keyAndValueMatch(policy, key, decoded);
	}

	private static boolean holdsSecret(DataMinimizationPolicy policy, String text) {
		if (!policy.detect(text).isEmpty()) {
			return true;
		}
		String decoded = unescapeJson(text);
		return !decoded.equals(text) && !policy.detect(decoded).isEmpty();
	}

	private static boolean keyMarksSecret(DataMinimizationPolicy policy, String key) {
		return keyAndValueMatch(policy, key, KEY_PROBE_VALUE);
	}

	private static boolean keyAndValueMatch(DataMinimizationPolicy policy, String key, String value) {
		String combined = key + "=" + value;
		int valueStart = key.length() + 1;
		return policy.detect(combined)
			.stream()
			.anyMatch(match -> match.start() < valueStart && match.end() > valueStart);
	}

	/**
	 * Parses {@code json} when the whole text is one JSON object or array. A bare number
	 * is left to plain-text sanitizing, so a redacted message does not gain quotes.
	 */
	private static @Nullable JsonNode readContainer(String json) {
		String trimmed = json.trim();
		if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) {
			return null;
		}
		JsonNode root = readTree(json);
		return (root != null && root.isContainer()) ? root : null;
	}

	private static @Nullable JsonNode readTree(String json) {
		try {
			return MAPPER.readTree(json);
		}
		catch (JacksonException ex) {
			return null;
		}
	}

	/**
	 * Reads the token stream, because the parsed tree has already dropped every value but
	 * the last one of a repeated key.
	 */
	private static boolean hasDuplicateKeys(String json) {
		Deque<Set<String>> objects = new ArrayDeque<>();
		try (JsonParser parser = MAPPER.createParser(json)) {
			JsonToken token;
			while ((token = parser.nextToken()) != null) {
				if (token == JsonToken.START_OBJECT) {
					objects.push(new HashSet<>());
				}
				else if (token == JsonToken.END_OBJECT) {
					objects.pop();
				}
				else if (token == JsonToken.PROPERTY_NAME) {
					Set<String> names = objects.peek();
					String name = parser.currentName();
					if (names != null && name != null && !names.add(name)) {
						return true;
					}
				}
			}
			return false;
		}
		catch (JacksonException ex) {
			return true;
		}
	}

	/**
	 * Jackson keeps the last value of a duplicate key, and the values it dropped can hold
	 * a secret, including one written with JSON escapes. Such JSON is blocked.
	 */
	private static DataMinimizationPolicy.SanitizeResult blockDuplicateKeys(DataMinimizationPolicy policy,
			String json) {
		List<SensitiveDataMatch> matches = new ArrayList<>(policy.detect(json));
		String decoded = unescapeJson(json);
		if (!decoded.equals(json)) {
			matches.addAll(policy.detect(decoded));
		}
		return new DataMinimizationPolicy.SanitizeResult(json, matches, true);
	}

	/**
	 * Sanitizes text that is not a JSON object, array, or string. When the plain rewrite
	 * finds nothing, the text is decoded and checked again, so a secret written with JSON
	 * escapes is not forwarded. A decoded match cannot be rewritten in place, so the text
	 * is blocked.
	 */
	private static DataMinimizationPolicy.SanitizeResult sanitizePlain(DataMinimizationPolicy policy, String text) {
		DataMinimizationPolicy.SanitizeResult plain = policy.sanitizeWithResult(text);
		if (plain.blocked()) {
			return plain;
		}
		String recheck = policy.recheckText(text, plain.matches());
		String decoded = unescapeJson(recheck);
		if (decoded.equals(recheck)) {
			return plain;
		}
		List<SensitiveDataMatch> decodedMatches = policy.detect(decoded);
		if (decodedMatches.isEmpty()) {
			return plain;
		}
		List<SensitiveDataMatch> matches = new ArrayList<>(plain.matches());
		matches.addAll(decodedMatches);
		return new DataMinimizationPolicy.SanitizeResult(text, matches, true);
	}

	private static String unescapeJson(String text) {
		StringBuilder out = new StringBuilder(text.length());
		for (int i = 0; i < text.length(); i++) {
			char current = text.charAt(i);
			if (current != '\\' || i + 1 >= text.length()) {
				out.append(current);
				continue;
			}
			char next = text.charAt(++i);
			if (next == 'u' && i + 4 < text.length()) {
				try {
					out.append((char) Integer.parseInt(text.substring(i + 1, i + 5), 16));
					i += 4;
					continue;
				}
				catch (NumberFormatException ex) {
					out.append('\\').append(next);
					continue;
				}
			}
			out.append(unescape(next));
		}
		return out.toString();
	}

	private static char unescape(char next) {
		return switch (next) {
			case '"', '\\', '/' -> next;
			case 'b' -> '\b';
			case 'f' -> '\f';
			case 'n' -> '\n';
			case 'r' -> '\r';
			case 't' -> '\t';
			default -> next;
		};
	}

	private static boolean looksLikeJson(String text) {
		String trimmed = text.trim();
		return trimmed.startsWith("{") || trimmed.startsWith("[");
	}

	private static final class Walk {

		private final DataMinimizationPolicy policy;

		private final int depth;

		private final List<SensitiveDataMatch> matches = new ArrayList<>();

		/**
		 * The text to scan again for each rewritten value, without the masks. Keyed by
		 * identity, because equal values can come from different originals.
		 */
		private final Map<JsonNode, String> recheckTexts = new IdentityHashMap<>();

		private boolean blocked;

		private boolean changed;

		private Walk(DataMinimizationPolicy policy, int depth) {
			this.policy = policy;
			this.depth = depth;
		}

		private JsonNode node(JsonNode node, @Nullable String key) {
			// A simple value is redacted only when the key and value together match, so a
			// short value such as a page token is left alone. An object or array under
			// such a key is redacted as a whole.
			if (key != null && node.isContainer() && marksSecret(key)) {
				return redactMarkedValue(key, node);
			}
			if (node instanceof ObjectNode object) {
				return object(object);
			}
			if (node instanceof ArrayNode array) {
				ArrayNode copy = MAPPER.createArrayNode();
				for (JsonNode element : array) {
					copy.add(node(element, key));
				}
				return copy;
			}
			if (node.isTextual() || node.isNumber()) {
				return scalar(key, node);
			}
			return node;
		}

		private JsonNode object(ObjectNode object) {
			ObjectNode copy = MAPPER.createObjectNode();
			Set<String> usedNames = new LinkedHashSet<>();
			for (var entry : object.properties()) {
				String name = entry.getKey();
				String rewrittenName = key(name);
				if (!usedNames.add(rewrittenName)) {
					int suffix = 2;
					String candidate = rewrittenName + "#" + suffix;
					while (!usedNames.add(candidate)) {
						suffix++;
						candidate = rewrittenName + "#" + suffix;
					}
					rewrittenName = candidate;
					this.changed = true;
				}
				copy.set(rewrittenName, node(entry.getValue(), name));
			}
			return copy;
		}

		private String key(String name) {
			DataMinimizationPolicy.SanitizeResult result = this.policy.sanitizeWithResult(name);
			this.matches.addAll(result.matches());
			if (result.blocked()) {
				this.blocked = true;
				return name;
			}
			if (!result.matches().isEmpty()) {
				if (holdsSecret(this.policy, this.policy.recheckText(name, result.matches()))) {
					this.blocked = true;
					return name;
				}
				this.changed = true;
				return result.text();
			}
			String decoded = unescapeJson(name);
			if (decoded.equals(name)) {
				return name;
			}
			List<SensitiveDataMatch> decodedMatches = this.policy.detect(decoded);
			if (decodedMatches.isEmpty()) {
				return name;
			}
			this.matches.addAll(decodedMatches);
			if (this.policy.isFailClosed()) {
				this.blocked = true;
				return name;
			}
			this.changed = true;
			return this.policy.replacementText(decodedMatches.get(0).category());
		}

		/**
		 * Whether the key alone marks its value as sensitive, as {@code api_key} or
		 * {@code clientSecret} does for the default detector.
		 */
		private boolean marksSecret(String key) {
			return !keyMatches(key).isEmpty();
		}

		private List<SensitiveDataMatch> keyMatches(String key) {
			String probe = key + "=" + KEY_PROBE_VALUE;
			int valueStart = key.length() + 1;
			return this.policy.detect(probe)
				.stream()
				.filter(match -> match.start() < valueStart && match.end() > valueStart)
				.toList();
		}

		/**
		 * Replaces a JSON string whose key marks it as sensitive. The nested rewrite
		 * would otherwise drop the parent key and leave the inner secret in place.
		 */
		private JsonNode redactMarkedText(String key, JsonNode node, String value) {
			return redactMarkedValue(key, node, value);
		}

		/**
		 * Replaces an object or array whose key marks it as sensitive.
		 */
		private JsonNode redactMarkedValue(String key, JsonNode node) {
			return redactMarkedValue(key, node, node.toString());
		}

		private JsonNode redactMarkedValue(String key, JsonNode node, String value) {
			String combined = key + "=" + value;
			int valueStart = key.length() + 1;
			List<SensitiveDataMatch> found = this.policy.detect(combined)
				.stream()
				.filter(match -> match.end() > valueStart)
				.toList();
			if (found.isEmpty()) {
				found = this.keyMatches(key);
			}
			this.matches.addAll(found);
			if (this.policy.isFailClosed()) {
				this.blocked = true;
				return node;
			}
			this.changed = true;
			return replaced(this.policy.replacementText(found.get(0).category()), "");
		}

		private JsonNode scalar(@Nullable String key, JsonNode node) {
			String value = node.asText();
			if (key != null) {
				JsonNode keyed = keyedValue(key, node, value);
				if (keyed != null) {
					return keyed;
				}
			}
			if (node.isTextual() && looksLikeJson(value) && !this.policy.isMask(value)) {
				if (key != null && marksSecret(key)) {
					return redactMarkedText(key, node, value);
				}
				// Text that only starts like JSON, such as a log line, is plain text.
				if (readContainer(value) != null) {
					return nested(node, value);
				}
			}
			DataMinimizationPolicy.SanitizeResult valueResult = this.policy.sanitizeWithResult(value);
			this.matches.addAll(valueResult.matches());
			if (valueResult.blocked()) {
				this.blocked = true;
				return node;
			}
			if (!valueResult.matches().isEmpty()) {
				this.changed = true;
				if (node.isNumber() && this.policy.getReplacementStyle() == ReplacementStyle.REMOVE) {
					return replaced("", "");
				}
				return replaced(valueResult.text(), this.policy.recheckText(value, valueResult.matches()));
			}
			if (node.isTextual()) {
				JsonNode escaped = redactEscapedValue(key, value);
				if (escaped != null) {
					return escaped;
				}
			}
			return node.isNumber() ? node : MAPPER.getNodeFactory().textNode(value);
		}

		/**
		 * Redacts a string whose secret appears only after JSON escapes are decoded. The
		 * decoded offsets do not map back onto the original text, so the whole value is
		 * replaced.
		 */
		private @Nullable JsonNode redactEscapedValue(@Nullable String key, String value) {
			String decoded = unescapeJson(value);
			if (decoded.equals(value)) {
				return null;
			}
			List<SensitiveDataMatch> decodedMatches = this.policy.detect(decoded);
			if (decodedMatches.isEmpty() && key != null && keyAndValueMatch(this.policy, key, decoded)) {
				decodedMatches = this.policy.detect(key + "=" + decoded)
					.stream()
					.filter(match -> match.end() > key.length() + 1)
					.toList();
			}
			if (decodedMatches.isEmpty()) {
				return null;
			}
			this.matches.addAll(decodedMatches);
			if (this.policy.isFailClosed()) {
				this.blocked = true;
				return MAPPER.getNodeFactory().textNode(value);
			}
			this.changed = true;
			return replaced(this.policy.replacementText(decodedMatches.get(0).category()), "");
		}

		/**
		 * Rewrites JSON held in a string value. The nested rewrite runs before the plain
		 * one, so a match does not replace part of the inner JSON and break it.
		 */
		private JsonNode nested(JsonNode node, String value) {
			if (this.depth >= MAX_DEPTH) {
				DataMinimizationPolicy.SanitizeResult plain = sanitizePlain(this.policy, value);
				if (!plain.matches().isEmpty()) {
					this.matches.addAll(plain.matches());
					this.blocked = true;
				}
				return node;
			}
			DataMinimizationPolicy.SanitizeResult nested = sanitize(this.policy, value, this.depth + 1);
			if (nested.matches().isEmpty() && !nested.blocked()) {
				return MAPPER.getNodeFactory().textNode(value);
			}
			this.matches.addAll(nested.matches());
			if (nested.blocked()) {
				this.blocked = true;
				return node;
			}
			this.changed = true;
			// The nested rewrite has already been checked, with its own masks left out.
			return replaced(nested.text(), "");
		}

		/**
		 * Creates a rewritten value and records what is left of the original to check.
		 */
		private JsonNode replaced(String text, String recheckText) {
			JsonNode node = MAPPER.getNodeFactory().textNode(text);
			this.recheckTexts.put(node, recheckText);
			return node;
		}

		private @Nullable JsonNode keyedValue(String key, JsonNode node, String value) {
			String combined = key + "=" + value;
			DataMinimizationPolicy.SanitizeResult keyed = this.policy.sanitizeWithResult(combined);
			int valueStart = key.length() + 1;
			List<SensitiveDataMatch> valueMatches = keyed.matches()
				.stream()
				.filter(match -> match.end() > valueStart)
				.toList();
			boolean keyDriven = valueMatches.stream().anyMatch(match -> match.start() < valueStart);
			if (valueMatches.isEmpty() || (!keyDriven && !this.policy.detect(value).isEmpty())) {
				return null;
			}
			this.matches.addAll(valueMatches);
			if (keyed.blocked()) {
				this.blocked = true;
				return node;
			}
			this.changed = true;
			return replaced(this.policy.replacementText(valueMatches.get(0).category()), "");
		}

	}

}
