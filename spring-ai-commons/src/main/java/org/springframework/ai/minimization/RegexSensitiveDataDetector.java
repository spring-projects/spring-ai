/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.minimization;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.util.Assert;

/**
 * A {@link SensitiveDataDetector} that applies regular expressions in declaration order.
 * This is a starting point for local redaction, not a compliance control and not a named
 * entity recognizer.
 *
 * @author Lordwill Kandiro
 * @since 2.1.2
 */
public final class RegexSensitiveDataDetector implements SensitiveDataDetector {

	private final Map<String, Pattern> patternsByCategory;

	private RegexSensitiveDataDetector(Map<String, Pattern> patternsByCategory) {
		this.patternsByCategory = Collections.unmodifiableMap(new LinkedHashMap<>(patternsByCategory));
	}

	/**
	 * Built-in patterns for common emails, US phone numbers, US SSNs, card-like digit
	 * groups, IPv4 addresses, AWS access key ids, JWTs, bearer tokens, and generic
	 * {@code api_key}/{@code secret}/{@code token} assignments.
	 * @return a detector with the default patterns
	 */
	public static RegexSensitiveDataDetector defaults() {
		return builder().pattern("email", "\\b[A-Za-z0-9._%+-]{1,64}@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\\b")
			.pattern("phone_us",
					"(?<!\\d)(?:\\+?1[-.\\s])?(?:\\(\\d{3}\\)[-.\\s]?|\\d{3}[-.\\s])\\d{3}[-.\\s]\\d{4}(?!\\d)")
			.pattern("ssn_us", "\\b\\d{3}-\\d{2}-\\d{4}\\b")
			.pattern("credit_card", "(?<!\\d\\.)\\b(?:\\d{4}[- ]?){3}\\d{4}\\b")
			.pattern("ipv4", "\\b(?:(?:25[0-5]|2[0-4]\\d|[01]?\\d\\d?)\\.){3}(?:25[0-5]|2[0-4]\\d|[01]?\\d\\d?)\\b")
			.pattern("aws_access_key", "\\b(?:AKIA|ASIA)[0-9A-Z]{16}\\b")
			.pattern("jwt", "\\beyJ[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\b")
			// Prose such as "a bearer token" is not a credential. The value needs a
			// digit, a long run of characters, or an Authorization header before it.
			.pattern("bearer_token",
					"(?i)\\bBearer\\s+(?:(?<=Authorization[\"']?\\s{0,4}[:=]\\s{0,4}[\"']?Bearer\\s{1,4})[A-Za-z0-9\\-._~+/]+"
							+ "|(?=[A-Za-z\\-._~+/]*\\d)[A-Za-z0-9\\-._~+/]{6,}|[A-Za-z0-9\\-._~+/]{32,})=*")
			.pattern("api_key_generic",
					"(?:(?<![A-Za-z0-9])|(?<=[a-z0-9])(?=[A-Z]))(?i:api[_-]?key|secret|token)(?i:[\"']?\\s*[:=]\\s*[\"']?[^\\s\"',;]{16,}[\"']?)")
			.build();
	}

	public static Builder builder() {
		return new Builder();
	}

	Set<String> categories() {
		return this.patternsByCategory.keySet();
	}

	@Override
	public List<SensitiveDataMatch> detect(String text) {
		Assert.notNull(text, "text must not be null");
		List<SensitiveDataMatch> matches = new ArrayList<>();
		for (Map.Entry<String, Pattern> entry : this.patternsByCategory.entrySet()) {
			Matcher matcher = entry.getValue().matcher(text);
			while (matcher.find()) {
				matches.add(new SensitiveDataMatch(matcher.start(), matcher.end(), entry.getKey(), matcher.group()));
			}
		}
		return List.copyOf(matches);
	}

	public static final class Builder {

		private final Map<String, Pattern> patternsByCategory = new LinkedHashMap<>();

		private Builder() {
		}

		public Builder pattern(String category, String regex) {
			Assert.hasText(category, "category must not be blank");
			Assert.hasText(regex, "regex must not be blank");
			this.patternsByCategory.put(category, Pattern.compile(regex));
			return this;
		}

		public Builder pattern(String category, Pattern pattern) {
			Assert.hasText(category, "category must not be blank");
			Assert.notNull(pattern, "pattern must not be null");
			this.patternsByCategory.put(category, pattern);
			return this;
		}

		public RegexSensitiveDataDetector build() {
			Assert.state(!this.patternsByCategory.isEmpty(), "At least one pattern is required");
			return new RegexSensitiveDataDetector(this.patternsByCategory);
		}

	}

}
