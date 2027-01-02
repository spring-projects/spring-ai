/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.minimization;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for {@link DataMinimizationPolicy}.
 *
 * @author Lordwill Kandiro
 */
class DataMinimizationPolicyTests {

	@Test
	void masksMatchesByCategory() {
		DataMinimizationPolicy policy = maskingPolicy();

		String sanitized = policy.sanitize("Email ada@example.com and SSN 123-45-6789");

		assertThat(sanitized).isEqualTo("Email [REDACTED:email] and SSN [REDACTED:ssn_us]");
	}

	@Test
	void removesMatches() {
		DataMinimizationPolicy policy = DataMinimizationPolicy.builder()
			.detector(RegexSensitiveDataDetector.defaults())
			.replacement(ReplacementStyle.REMOVE)
			.build();

		assertThat(policy.sanitize("Email ada@example.com please")).isEqualTo("Email  please");
	}

	@Test
	void failClosedThrowsInsteadOfRedacting() {
		DataMinimizationPolicy policy = DataMinimizationPolicy.builder()
			.detector(RegexSensitiveDataDetector.defaults())
			.failClosed(true)
			.build();

		assertThatThrownBy(() -> policy.sanitize("ada@example.com")).isInstanceOf(SensitiveDataPresentException.class);
	}

	@Test
	void failClosedSanitizeWithResultReportsBlock() {
		DataMinimizationPolicy policy = DataMinimizationPolicy.builder()
			.detector(RegexSensitiveDataDetector.defaults())
			.failClosed(true)
			.build();

		DataMinimizationPolicy.SanitizeResult result = policy.sanitizeWithResult("ada@example.com");

		assertThat(result.blocked()).isTrue();
		assertThat(result.text()).isEqualTo("ada@example.com");
		assertThat(result.matches()).hasSize(1);
	}

	@Test
	void unchangedWhenNoMatches() {
		assertThat(maskingPolicy().sanitize("hello world")).isEqualTo("hello world");
	}

	@Test
	void keepsLongerMatchWhenTwoMatchesStartTogether() {
		DataMinimizationPolicy policy = DataMinimizationPolicy.builder()
			.detector(RegexSensitiveDataDetector.builder().pattern("short", "abc").pattern("long", "abcdef").build())
			.build();

		assertThat(policy.sanitize("abcdef")).isEqualTo("[REDACTED:long]");
	}

	@Test
	void appliesCustomMaskTemplate() {
		DataMinimizationPolicy policy = DataMinimizationPolicy.builder()
			.detector(RegexSensitiveDataDetector.defaults())
			.maskTemplate("***{category}***")
			.build();

		assertThat(policy.sanitize("ada@example.com")).isEqualTo("***email***");
	}

	@Test
	void mergesALaterOverlappingMatch() {
		DataMinimizationPolicy policy = DataMinimizationPolicy.builder()
			.detector(RegexSensitiveDataDetector.builder().pattern("first", "abcd").pattern("second", "cdef").build())
			.build();

		assertThat(policy.detect("abcdef")).extracting(SensitiveDataMatch::category).containsExactly("first");
		assertThat(policy.sanitize("abcdef")).isEqualTo("[REDACTED:first]");
	}

	@Test
	void doesNotLeaveTheTailOfAnOverlappingSecret() {
		assertThat(maskingPolicy().sanitize("token=ada.lovelace.private@example.com"))
			.isEqualTo("[REDACTED:api_key_generic]");
	}

	@Test
	void sanitizesJsonValuesWithoutBreakingSyntax() {
		DataMinimizationPolicy.SanitizeResult result = maskingPolicy()
			.sanitizeJsonWithResult("{\"card\":4111111111111111,\"q\":\"token=abcdefghijklmnop1234\"}");

		assertThat(result.blocked()).isFalse();
		assertThat(result.text()).contains("\"card\":\"[REDACTED:credit_card]\"")
			.contains("\"q\":\"[REDACTED:api_key_generic]\"")
			.doesNotContain("4111111111111111")
			.doesNotContain("abcdefghijklmnop1234");
	}

	@Test
	void sanitizesJsonObjectKeys() {
		DataMinimizationPolicy.SanitizeResult result = maskingPolicy()
			.sanitizeJsonWithResult("{\"ada@example.com\":\"ok\"}");

		assertThat(result.text()).isEqualTo("{\"[REDACTED:email]\":\"ok\"}");
	}

	@Test
	void keepsCollidingRedactedJsonKeysDistinct() {
		DataMinimizationPolicy.SanitizeResult result = maskingPolicy()
			.sanitizeJsonWithResult("{\"ada@example.com\":\"a\",\"bob@example.com\":\"b\"}");

		assertThat(result.text()).contains("\"[REDACTED:email]\":\"a\"")
			.contains("\"[REDACTED:email]#2\":\"b\"")
			.doesNotContain("ada@example.com")
			.doesNotContain("bob@example.com");
	}

	@Test
	void redactsJsonValueWhenTheKeyMarksAnApiSecret() {
		DataMinimizationPolicy.SanitizeResult result = maskingPolicy()
			.sanitizeJsonWithResult("{\"api_key\":\"abcdefghijklmnop1234\"}");

		assertThat(result.text()).isEqualTo("{\"api_key\":\"[REDACTED:api_key_generic]\"}");
	}

	@Test
	void blocksSecretHiddenByADuplicateJsonKey() {
		DataMinimizationPolicy.SanitizeResult result = maskingPolicy()
			.sanitizeJsonWithResult("{\"q\":\"ada@example.com\",\"q\":\"ok\"}");

		assertThat(result.blocked()).isTrue();
		assertThat(result.text()).contains("ada@example.com");
	}

	@Test
	void blocksEscapedSecretHiddenByADuplicateJsonKey() {
		DataMinimizationPolicy.SanitizeResult result = maskingPolicy()
			.sanitizeJsonWithResult("{\"q\":\"ada\\u0040example.com\",\"q\":\"ok\"}");

		assertThat(result.blocked()).isTrue();
	}

	@Test
	void blocksDuplicateApiKeyJson() {
		DataMinimizationPolicy.SanitizeResult result = maskingPolicy()
			.sanitizeJsonWithResult("{\"api_key\":\"abcdefghijklmnop1234\",\"api_key\":\"ok\"}");

		assertThat(result.blocked()).isTrue();
	}

	@Test
	void blocksDuplicateKeyWhoseEarlierValueIsAnArray() {
		DataMinimizationPolicy.SanitizeResult result = maskingPolicy().sanitizeJsonWithResult(
				"{\"token\":[{\"id\":\"x\"},{\"access\":\"abcdefghijklmnop1234\"}],\"token\":\"ok\"}");

		assertThat(result.blocked()).isTrue();
	}

	@Test
	void redactsTheWholeJsonSecretWhenTheKeyMarksIt() {
		DataMinimizationPolicy.SanitizeResult result = maskingPolicy()
			.sanitizeJsonWithResult("{\"api_key\":\"AKIAIOSFODNN7EXAMPLE/wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY\"}");

		assertThat(result.text()).isEqualTo("{\"api_key\":\"[REDACTED:api_key_generic]\"}")
			.doesNotContain("wJalrXUtnFEMI");
	}

	@Test
	void redactsTheWholeValueOfASensitiveKey() {
		DataMinimizationPolicy.SanitizeResult result = maskingPolicy()
			.sanitizeJsonWithResult("{\"token\":{\"access\":\"abcdefghijklmnop1234\"}}");

		assertThat(result.text()).isEqualTo("{\"token\":\"[REDACTED:api_key_generic]\"}");
	}

	@Test
	void redactsJsonValueNestedUnderALaterSensitiveKey() {
		DataMinimizationPolicy.SanitizeResult result = maskingPolicy()
			.sanitizeJsonWithResult("{\"data\":{\"token\":{\"access\":\"abcdefghijklmnop1234\"}}}");

		assertThat(result.text()).isEqualTo("{\"data\":{\"token\":\"[REDACTED:api_key_generic]\"}}");
	}

	@Test
	void leavesAShortValueUnderASecretKey() {
		DataMinimizationPolicy.SanitizeResult result = maskingPolicy()
			.sanitizeJsonWithResult("{\"token\":\"ok\",\"nextPageToken\":\"2\"}");

		assertThat(result.blocked()).isFalse();
		assertThat(result.text()).isEqualTo("{\"token\":\"ok\",\"nextPageToken\":\"2\"}");
	}

	@Test
	void leavesOrdinaryKeysUnchanged() {
		DataMinimizationPolicy.SanitizeResult result = maskingPolicy()
			.sanitizeJsonWithResult("{\"created\":\"2027-01-02T07:58:33Z\",\"note\":\"internationalization\"}");

		assertThat(result.blocked()).isFalse();
		assertThat(result.text()).contains("2027-01-02T07:58:33Z").contains("internationalization");
	}

	@Test
	void doesNotTreatADecimalFractionAsACreditCard() {
		DataMinimizationPolicy.SanitizeResult result = maskingPolicy()
			.sanitizeJsonWithResult("{\"score\":0.8234567890123456}");

		assertThat(result.blocked()).isFalse();
		assertThat(result.text()).contains("0.8234567890123456").doesNotContain("REDACTED");
	}

	@Test
	void keepsNumberPrecisionWhenJsonIsRewritten() {
		DataMinimizationPolicy.SanitizeResult result = maskingPolicy().sanitizeJsonWithResult(
				"{\"email\":\"bob@example.com\",\"n\":1.10,\"big\":12345678901234567890.123456789012345678}");

		assertThat(result.text()).contains("\"n\":1.10")
			.contains("12345678901234567890.123456789012345678")
			.doesNotContain("bob@example.com");
	}

	@Test
	void redactsCamelCaseSecretKeys() {
		DataMinimizationPolicy.SanitizeResult result = maskingPolicy().sanitizeJsonWithResult(
				"{\"clientSecret\":\"abcdefghijklmnop1234\",\"accessToken\":\"abcdefghijklmnop5678\"}");

		assertThat(result.text()).doesNotContain("abcdefghijklmnop1234").doesNotContain("abcdefghijklmnop5678");
	}

	@Test
	void keepsNestedJsonValidWhenTheInnerValueIsASecret() {
		DataMinimizationPolicy.SanitizeResult result = maskingPolicy()
			.sanitizeJsonWithResult("{\"text\":\"{\\\"api_key\\\":\\\"abcdefghijklmnop1234\\\"}\"}");

		assertThat(result.blocked()).isFalse();
		assertThat(result.text()).contains("\\\"api_key\\\":\\\"[REDACTED:api_key_generic]\\\"")
			.doesNotContain("abcdefghijklmnop1234");
	}

	@Test
	void redactsAnEscapedSecretBesideAPlainOneInNestedJson() {
		DataMinimizationPolicy.SanitizeResult result = maskingPolicy().sanitizeJsonWithResult(
				"{\"text\":\"{\\\"a\\\":\\\"bob@example.com\\\",\\\"b\\\":\\\"ada\\\\u0040example.com\\\"}\"}");

		assertThat(result.blocked()).isFalse();
		assertThat(result.text()).doesNotContain("bob@example.com").doesNotContain("example.com");
	}

	@Test
	void redactsJsonStoredUnderASecretKey() {
		DataMinimizationPolicy.SanitizeResult result = maskingPolicy()
			.sanitizeJsonWithResult("{\"api_key\":\"{\\\"value\\\":\\\"abcdefghijklmnop1234\\\"}\"}");

		assertThat(result.blocked()).isFalse();
		assertThat(result.text()).isEqualTo("{\"api_key\":\"[REDACTED:api_key_generic]\"}")
			.doesNotContain("abcdefghijklmnop1234");
	}

	@Test
	void redactsASecretWrittenWithALiteralUnicodeEscapeInAJsonKey() {
		DataMinimizationPolicy.SanitizeResult result = maskingPolicy()
			.sanitizeJsonWithResult("{\"ada\\\\u0040example.com\":\"ok\"}");

		assertThat(result.blocked()).isFalse();
		assertThat(result.text()).doesNotContain("example.com").contains("\"ok\"");
	}

	@Test
	void redactsAKeyDependentSecretThatAppearsOnlyAfterDecoding() {
		DataMinimizationPolicy policy = DataMinimizationPolicy.builder()
			.detector(RegexSensitiveDataDetector.builder().pattern("employee_id", "employee_id=\\d{4}").build())
			.build();

		DataMinimizationPolicy.SanitizeResult result = policy
			.sanitizeJsonWithResult("{\"employee_id\":\"10\\\\u00342\"}");

		assertThat(result.blocked()).isFalse();
		assertThat(result.text()).isEqualTo("{\"employee_id\":\"[REDACTED:employee_id]\"}");
	}

	@Test
	void redactsASecretWrittenWithALiteralUnicodeEscapeInJson() {
		DataMinimizationPolicy.SanitizeResult alone = maskingPolicy()
			.sanitizeJsonWithResult("{\"email\":\"ada\\\\u0040example.com\"}");
		DataMinimizationPolicy.SanitizeResult beside = maskingPolicy()
			.sanitizeJsonWithResult("{\"a\":\"bob@example.com\",\"b\":\"ada\\\\u0040example.com\"}");

		assertThat(alone.blocked()).isFalse();
		assertThat(alone.text()).doesNotContain("example.com");
		assertThat(beside.blocked()).isFalse();
		assertThat(beside.text()).doesNotContain("bob@example.com").doesNotContain("example.com");
	}

	@Test
	void doesNotTreatAMaskInsideLongerTextAsALeftoverSecret() {
		DataMinimizationPolicy policy = maskingPolicy();

		assertRewritten(policy.sanitizeJsonWithResult("{\"log\":\"token: Bearer abc123def456\"}"),
				"{\"log\":\"token: [REDACTED:bearer_token]\"}");
		assertRewritten(policy.sanitizeJsonWithResult("{\"log\":\"[INFO] token: Bearer abc123def456\"}"),
				"{\"log\":\"[INFO] token: [REDACTED:bearer_token]\"}");
		assertRewritten(policy.sanitizeJsonWithResult("{\"token\":\"Bearer abc123 extra\"}"),
				"{\"token\":\"[REDACTED:bearer_token] extra\"}");
		assertRewritten(policy.sanitizeJsonWithResult("token: Bearer abc123 C:\\temp"),
				"token: [REDACTED:bearer_token] C:\\temp");
		assertRewritten(
				policy.sanitizeJsonWithResult("{\"payload\":\"{\\\"log\\\":\\\"token: Bearer abc123def456\\\"}\"}"),
				"{\"payload\":\"{\\\"log\\\":\\\"token: [REDACTED:bearer_token]\\\"}\"}");
	}

	@Test
	void blocksAnEscapedSecretBesideAMaskInTheSameValue() {
		DataMinimizationPolicy.SanitizeResult result = maskingPolicy()
			.sanitizeJsonWithResult("{\"a\":\"bob@example.com ada\\\\u0040example.com\"}");

		assertThat(result.blocked()).isTrue();
	}

	@Test
	void blocksAnEscapedSecretBetweenTwoMasks() {
		String value = "bob@example.com ada\\\\u0040example.com carl@example.com";
		DataMinimizationPolicy bare = DataMinimizationPolicy.builder()
			.detector(RegexSensitiveDataDetector.defaults())
			.maskTemplate("{category}")
			.build();

		assertThat(maskingPolicy().sanitizeJsonWithResult("{\"a\":\"" + value + "\"}").blocked()).isTrue();
		assertThat(maskingPolicy().sanitizeJsonWithResult("{\"" + value + "\":1}").blocked()).isTrue();
		assertThat(bare.sanitizeJsonWithResult("{\"a\":\"" + value + "\"}").blocked()).isTrue();
	}

	@Test
	void doesNotDetectItsOwnMasks() {
		DataMinimizationPolicy policy = maskingPolicy();
		String text = policy.sanitize("token: Bearer abc123def456, then api_key=abcdefghijklmnop1234");
		String json = policy.sanitizeJsonWithResult("{\"api_key\":\"abcdefghijklmnop1234\"}").text();

		assertThat(policy.detect(text)).isEmpty();
		assertThat(policy.detect("token: [REDACTED:bearer_token].")).isEmpty();
		assertThat(policy.sanitizeJsonWithResult(json).matches()).isEmpty();
	}

	@Test
	void redactsTruncatedJsonStoredUnderASecretKey() {
		assertRewritten(
				maskingPolicy()
					.sanitizeJsonWithResult("{\"api_key\":\"{\\\"value\\\": \\\"abcdefghijklmnop1234\\\"\"}"),
				"{\"api_key\":\"[REDACTED:api_key_generic]\"}");
	}

	@Test
	void doesNotDetectMasksOfCustomCategories() {
		DataMinimizationPolicy policy = DataMinimizationPolicy.builder()
			.detector(RegexSensitiveDataDetector.defaults())
			.detector(RegexSensitiveDataDetector.builder().pattern("EMPLOYEE_ID2", "EMP-\\d{4}").build())
			.build();

		assertThat(policy.detect("token: [REDACTED:EMPLOYEE_ID2]")).isEmpty();
		assertThat(policy.detect("token: [REDACTED:ipv4].")).isEmpty();
		assertThat(policy.detect("token: [REDACTED:abcdefghijklmnop1234]")).hasSize(1);
	}

	@Test
	void detectsASecretAttachedToAMask() {
		assertThat(maskingPolicy().detect("token=[REDACTED:email]abcdefghijklmnop1234")).hasSize(1);
		assertThat(maskingPolicy().detect("token=abcdefghijklmnop1234[REDACTED:email]")).hasSize(1);
	}

	private static void assertRewritten(DataMinimizationPolicy.SanitizeResult result, String expected) {
		assertThat(result.blocked()).isFalse();
		assertThat(result.text()).isEqualTo(expected);
	}

	@Test
	void blocksAnEscapedSecretBesideAPlainOneInProse() {
		DataMinimizationPolicy.SanitizeResult result = maskingPolicy()
			.sanitizeJsonWithResult("Contact bob@example.com, see {\"email\":\"ada\\u0040example.com\"}");

		assertThat(result.blocked()).isTrue();
	}

	@Test
	void redactsABareCardNumberWithoutAddingQuotes() {
		DataMinimizationPolicy.SanitizeResult masked = maskingPolicy().sanitizeJsonWithResult("4111111111111111");
		DataMinimizationPolicy remove = DataMinimizationPolicy.builder()
			.detector(RegexSensitiveDataDetector.defaults())
			.replacement(ReplacementStyle.REMOVE)
			.build();

		assertThat(masked.text()).isEqualTo("[REDACTED:credit_card]");
		assertThat(remove.sanitizeJsonWithResult("4111111111111111").text()).isEmpty();
	}

	@Test
	void redactsACustomKeyDependentValue() {
		DataMinimizationPolicy policy = DataMinimizationPolicy.builder()
			.detector(RegexSensitiveDataDetector.builder().pattern("employee_id", "employee_id=\\d{4}").build())
			.build();

		DataMinimizationPolicy.SanitizeResult result = policy.sanitizeJsonWithResult("{\"employee_id\":\"1042\"}");

		assertThat(result.text()).isEqualTo("{\"employee_id\":\"[REDACTED:employee_id]\"}");
	}

	@Test
	void blocksSecretHiddenByADuplicateNestedJsonKey() {
		DataMinimizationPolicy.SanitizeResult result = maskingPolicy()
			.sanitizeJsonWithResult("{\"token\":{\"access\":\"abcdefghijklmnop1234\"},\"token\":{\"access\":\"ok\"}}");

		assertThat(result.blocked()).isTrue();
	}

	@Test
	void sanitizesTextThatFollowsAJsonValue() {
		DataMinimizationPolicy.SanitizeResult result = maskingPolicy()
			.sanitizeJsonWithResult("{\"q\":\"ok\"} token=abcdefghijklmnop1234");

		assertThat(result.text()).contains("[REDACTED:api_key_generic]").doesNotContain("abcdefghijklmnop1234");
	}

	@Test
	void sanitizesEscapedSecretInARootJsonString() {
		DataMinimizationPolicy.SanitizeResult result = maskingPolicy()
			.sanitizeJsonWithResult("\"ada\\u0040example.com\"");

		assertRewritten(result, "\"[REDACTED:email]\"");
	}

	@Test
	void rewritesMultiLineTextHeldInARootJsonString() {
		DataMinimizationPolicy policy = maskingPolicy();

		assertRewritten(policy.sanitizeJsonWithResult("\"Ada\\n123-45-6789\""), "\"Ada\\n[REDACTED:ssn_us]\"");
		assertRewritten(policy.sanitizeJsonWithResult("\"Contact:\\nada@example.com\""),
				"\"Contact:\\n[REDACTED:email]\"");
		assertRewritten(policy.sanitizeJsonWithResult("\"api_key=\\\"abcdefghijklmnop1234\\\" set\""),
				"\"[REDACTED:api_key_generic] set\"");
	}

	@Test
	void sanitizesProseThatOnlyStartsWithAQuote() {
		assertRewritten(maskingPolicy().sanitizeJsonWithResult("\"Ada\" uses ada@example.com"),
				"\"Ada\" uses [REDACTED:email]");
	}

	@Test
	void blocksEscapedSecretInsideProse() {
		DataMinimizationPolicy.SanitizeResult result = maskingPolicy()
			.sanitizeJsonWithResult("Look at {\"email\":\"ada\\u0040example.com\"}");

		assertThat(result.blocked()).isTrue();
	}

	@Test
	void sanitizesNestedJsonStoredAsAStringValue() {
		DataMinimizationPolicy.SanitizeResult result = maskingPolicy()
			.sanitizeJsonWithResult("{\"payload\":\"{\\\"email\\\":\\\"ada\\\\u0040example.com\\\"}\"}");

		assertThat(result.blocked() || !result.text().contains("example.com")).isTrue();
	}

	@Test
	void matchToStringOmitsTheRawValue() {
		SensitiveDataMatch match = maskingPolicy().detect("ada@example.com").get(0);

		assertThat(match.toString()).doesNotContain("ada@example.com").contains("email");
	}

	@Test
	void builderRequiresADetector() {
		assertThatThrownBy(() -> DataMinimizationPolicy.builder().build()).isInstanceOf(IllegalStateException.class);
	}

	private static DataMinimizationPolicy maskingPolicy() {
		return DataMinimizationPolicy.builder()
			.detector(RegexSensitiveDataDetector.defaults())
			.replacement(ReplacementStyle.MASK)
			.build();
	}

}
