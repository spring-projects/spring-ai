/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.minimization;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

import org.springframework.util.Assert;

/**
 * Applies one or more {@link SensitiveDataDetector}s and a {@link ReplacementStyle} to
 * text. Detection and replacement do not call a model.
 *
 * @author Lordwill Kandiro
 * @since 2.1.2
 */
public final class DataMinimizationPolicy {

	private final List<SensitiveDataDetector> detectors;

	private final ReplacementStyle replacementStyle;

	private final boolean failClosed;

	private final String maskTemplate;

	private final @Nullable Pattern maskAssignment;

	private DataMinimizationPolicy(List<SensitiveDataDetector> detectors, ReplacementStyle replacementStyle,
			boolean failClosed, String maskTemplate) {
		this.detectors = List.copyOf(detectors);
		this.replacementStyle = replacementStyle;
		this.failClosed = failClosed;
		this.maskTemplate = maskTemplate;
		this.maskAssignment = (replacementStyle == ReplacementStyle.MASK) ? maskAssignment(detectors, maskTemplate)
				: null;
	}

	public static Builder builder() {
		return new Builder();
	}

	public ReplacementStyle getReplacementStyle() {
		return this.replacementStyle;
	}

	public boolean isFailClosed() {
		return this.failClosed;
	}

	/**
	 * Detect sensitive spans with every configured detector. Overlapping matches are
	 * merged into one span so a later match cannot leave a tail of the secret in place.
	 * When two matches start together, the merged span keeps the category of the longer
	 * match. An assignment whose value is already a mask of this policy is not a match.
	 * @param text the text to inspect
	 * @return non-overlapping matches ordered by start index
	 */
	public List<SensitiveDataMatch> detect(String text) {
		Assert.notNull(text, "text must not be null");
		List<SensitiveDataMatch> matches = new ArrayList<>();
		for (SensitiveDataDetector detector : this.detectors) {
			matches.addAll(detector.detect(text));
		}
		Pattern masked = this.maskAssignment;
		if (masked != null) {
			matches.removeIf(match -> masked.matcher(text.substring(match.start(), match.end())).matches());
		}
		matches.sort((left, right) -> {
			int byStart = Integer.compare(left.start(), right.start());
			if (byStart != 0) {
				return byStart;
			}
			return Integer.compare(right.end(), left.end());
		});
		return mergeOverlaps(text, matches);
	}

	/**
	 * Redact sensitive spans according to {@link #getReplacementStyle()}.
	 * @param text the text to sanitize
	 * @return the original text when nothing matched, otherwise the rewritten text
	 * @throws SensitiveDataPresentException when {@link #isFailClosed()} and matches
	 * exist
	 */
	public String sanitize(String text) {
		Assert.notNull(text, "text must not be null");
		List<SensitiveDataMatch> matches = detect(text);
		if (matches.isEmpty()) {
			return text;
		}
		if (this.failClosed) {
			throw new SensitiveDataPresentException(matches);
		}
		return apply(text, matches);
	}

	/**
	 * Sanitize JSON by rewriting object keys, string values, and sensitive numbers, and
	 * leave the surrounding syntax intact. A number that matches is replaced with a JSON
	 * string. A simple value is also redacted when its key and value together match, as
	 * with {@code api_key}. An object or array is redacted as a whole when its key marks
	 * it, as with {@code api_key} or {@code clientSecret}. JSON held in a string value is
	 * rewritten the same way. Text that is not a JSON object, array, or string is
	 * sanitized as plain text, and the result is checked again after JSON escapes are
	 * decoded. JSON with duplicate keys is blocked, because a parser keeps only the last
	 * value.
	 * @param json the JSON or plain text to sanitize
	 * @return the rewrite result
	 */
	public SanitizeResult sanitizeJsonWithResult(String json) {
		Assert.notNull(json, "json must not be null");
		return JsonSanitizer.sanitize(this, json);
	}

	String replacementText(String category) {
		if (this.replacementStyle == ReplacementStyle.REMOVE) {
			return "";
		}
		return this.maskTemplate.replace("{category}", category);
	}

	/**
	 * Matches an assignment whose value is a mask of this policy and nothing else, as in
	 * {@code token: [REDACTED:bearer_token]}. Only the masks of known categories are
	 * accepted, so a secret written in the shape of a mask is still detected.
	 */
	private static @Nullable Pattern maskAssignment(List<SensitiveDataDetector> detectors, String maskTemplate) {
		Set<String> masks = new LinkedHashSet<>();
		for (SensitiveDataDetector detector : detectors) {
			if (detector instanceof RegexSensitiveDataDetector regexDetector) {
				for (String category : regexDetector.categories()) {
					masks.add(Pattern.quote(maskTemplate.replace("{category}", category)));
				}
			}
		}
		if (masks.isEmpty()) {
			return null;
		}
		return Pattern.compile("[^:=]*[:=]\\s*[\"']?(?:" + String.join("|", masks) + ")\\p{Punct}*");
	}

	/**
	 * Whether {@code text} is a single mask of this policy and nothing else.
	 */
	boolean isMask(String text) {
		return this.maskAssignment != null && this.maskAssignment.matcher("=" + text).matches();
	}

	/**
	 * Like {@link #sanitize(String)}, but fail-closed mode reports a block instead of
	 * throwing.
	 * @param text the text to sanitize
	 * @return the rewrite result
	 */
	public SanitizeResult sanitizeWithResult(String text) {
		Assert.notNull(text, "text must not be null");
		List<SensitiveDataMatch> matches = detect(text);
		if (matches.isEmpty()) {
			return new SanitizeResult(text, List.of(), false);
		}
		if (this.failClosed) {
			return new SanitizeResult(text, matches, true);
		}
		return new SanitizeResult(apply(text, matches), matches, false);
	}

	/**
	 * The text to scan when a rewrite is checked again. Each mask is replaced with a
	 * comma, because a detector can match the mask itself, as in
	 * {@code token: [REDACTED:bearer_token]}. Removed matches leave no mask, so the
	 * rewritten text is returned as it is.
	 * @param text the text before it was rewritten
	 * @param matches the matches that were rewritten
	 * @return the text to scan
	 */
	String recheckText(String text, List<SensitiveDataMatch> matches) {
		if (this.replacementStyle == ReplacementStyle.REMOVE) {
			return apply(text, matches);
		}
		StringBuilder out = new StringBuilder(text.length());
		int cursor = 0;
		for (SensitiveDataMatch match : matches) {
			out.append(text, cursor, match.start()).append(',');
			cursor = match.end();
		}
		out.append(text, cursor, text.length());
		return out.toString();
	}

	private String apply(String text, List<SensitiveDataMatch> matches) {
		StringBuilder out = new StringBuilder(text.length());
		int cursor = 0;
		for (SensitiveDataMatch match : matches) {
			out.append(text, cursor, match.start());
			if (this.replacementStyle == ReplacementStyle.MASK) {
				out.append(this.maskTemplate.replace("{category}", match.category()));
			}
			cursor = match.end();
		}
		out.append(text, cursor, text.length());
		return out.toString();
	}

	private static List<SensitiveDataMatch> mergeOverlaps(String text, List<SensitiveDataMatch> matches) {
		List<SensitiveDataMatch> merged = new ArrayList<>();
		for (SensitiveDataMatch match : matches) {
			if (merged.isEmpty()) {
				merged.add(match);
				continue;
			}
			SensitiveDataMatch last = merged.get(merged.size() - 1);
			if (match.start() >= last.end()) {
				merged.add(match);
				continue;
			}
			int end = Math.max(last.end(), match.end());
			merged.set(merged.size() - 1,
					new SensitiveDataMatch(last.start(), end, last.category(), text.substring(last.start(), end)));
		}
		return List.copyOf(merged);
	}

	/**
	 * Outcome of {@link #sanitizeWithResult(String)}.
	 *
	 * @param text the original or rewritten text
	 * @param matches the matches that were found
	 * @param blocked {@code true} when fail-closed mode refused to rewrite
	 */
	public record SanitizeResult(String text, List<SensitiveDataMatch> matches, boolean blocked) {

		public SanitizeResult {
			Assert.notNull(text, "text must not be null");
			Assert.notNull(matches, "matches must not be null");
			matches = List.copyOf(matches);
		}

	}

	public static final class Builder {

		private final List<SensitiveDataDetector> detectors = new ArrayList<>();

		private ReplacementStyle replacementStyle = ReplacementStyle.MASK;

		private boolean failClosed;

		private String maskTemplate = "[REDACTED:{category}]";

		private Builder() {
		}

		public Builder detector(SensitiveDataDetector detector) {
			Assert.notNull(detector, "detector must not be null");
			this.detectors.add(detector);
			return this;
		}

		public Builder detectors(List<SensitiveDataDetector> detectors) {
			Assert.notNull(detectors, "detectors must not be null");
			Assert.noNullElements(detectors, "detectors must not contain null elements");
			this.detectors.addAll(detectors);
			return this;
		}

		public Builder replacement(ReplacementStyle replacementStyle) {
			Assert.notNull(replacementStyle, "replacementStyle must not be null");
			this.replacementStyle = replacementStyle;
			return this;
		}

		/**
		 * When {@code true}, {@link #sanitize(String)} throws if any match is found
		 * instead of rewriting the text.
		 */
		public Builder failClosed(boolean failClosed) {
			this.failClosed = failClosed;
			return this;
		}

		/**
		 * Template for {@link ReplacementStyle#MASK}. {@code {category}} is replaced with
		 * the match category.
		 */
		public Builder maskTemplate(String maskTemplate) {
			Assert.hasText(maskTemplate, "maskTemplate must not be blank");
			this.maskTemplate = maskTemplate;
			return this;
		}

		public DataMinimizationPolicy build() {
			Assert.state(!this.detectors.isEmpty(), "At least one detector is required");
			return new DataMinimizationPolicy(this.detectors, this.replacementStyle, this.failClosed,
					this.maskTemplate);
		}

	}

}
