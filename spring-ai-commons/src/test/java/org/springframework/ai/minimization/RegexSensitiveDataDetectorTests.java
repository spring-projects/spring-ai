/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.minimization;

import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/**
 * Tests for {@link RegexSensitiveDataDetector}.
 *
 * @author Lordwill Kandiro
 */
class RegexSensitiveDataDetectorTests {

	private final RegexSensitiveDataDetector detector = RegexSensitiveDataDetector.defaults();

	@Test
	void detectsEmailAndApiKey() {
		String text = "Contact ada@example.com with api_key=sk_live_abcdefghijklmnopqrstuv";

		List<SensitiveDataMatch> matches = this.detector.detect(text);

		assertThat(matches).extracting(SensitiveDataMatch::category).contains("email", "api_key_generic");
	}

	@Test
	void detectsAwsAccessKeyAndJwt() {
		String text = "AKIAIOSFODNN7EXAMPLE header eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjMifQ.signature";

		List<SensitiveDataMatch> matches = this.detector.detect(text);

		assertThat(matches).extracting(SensitiveDataMatch::category).contains("aws_access_key", "jwt");
	}

	@Test
	void detectsPhoneSsnCardAndAddress() {
		String text = "Call 415-555-2671, SSN 123-45-6789, card 4111 1111 1111 1111, host 192.168.0.1";

		List<SensitiveDataMatch> matches = this.detector.detect(text);

		assertThat(matches).extracting(SensitiveDataMatch::category)
			.contains("phone_us", "ssn_us", "credit_card", "ipv4");
	}

	@Test
	void detectsParenthesizedPhoneWithoutLeavingTheOpeningParen() {
		List<SensitiveDataMatch> matches = this.detector.detect("Call (415) 555-2671 now");

		assertThat(matches).singleElement().satisfies(match -> {
			assertThat(match.category()).isEqualTo("phone_us");
			assertThat(match.value()).isEqualTo("(415) 555-2671");
		});
	}

	@Test
	void doesNotTreatABareTenDigitNumberAsAPhone() {
		assertThat(this.detector.detect("order 1234567890 shipped")).isEmpty();
	}

	@Test
	void detectsJsonApiKeyAndBase64Secret() {
		List<SensitiveDataMatch> json = this.detector.detect("{\"api_key\":\"abcdefghijklmnop1234\"}");
		List<SensitiveDataMatch> secret = this.detector.detect("secret=AAAABBBBCCCCDDDD/EEEEFFFF+GGGG");

		assertThat(json).extracting(SensitiveDataMatch::category).contains("api_key_generic");
		assertThat(secret).singleElement()
			.extracting(SensitiveDataMatch::value)
			.isEqualTo("secret=AAAABBBBCCCCDDDD/EEEEFFFF+GGGG");
	}

	@Test
	void detectsPrefixedSecretAssignments() {
		List<SensitiveDataMatch> matches = this.detector
			.detect("client_secret=abcdefghijklmnop1234 access_token=abcdefghijklmnop5678");

		assertThat(matches).extracting(SensitiveDataMatch::category).containsOnly("api_key_generic");
		assertThat(matches).hasSize(2);
	}

	@Test
	void detectsCamelCaseSecretAssignments() {
		List<SensitiveDataMatch> matches = this.detector
			.detect("clientSecret=abcdefghijklmnop1234 accessToken=abcdefghijklmnop5678");

		assertThat(matches).extracting(SensitiveDataMatch::category).containsOnly("api_key_generic");
		assertThat(matches).hasSize(2);
	}

	@Test
	void doesNotTreatADecimalFractionAsACreditCard() {
		assertThat(this.detector.detect("score 0.8234567890123456")).isEmpty();
	}

	@Test
	void scansLongHyphenatedAndBase64TextWithoutStalling() {
		String hyphenated = "ab-".repeat(70_000);
		byte[] bytes = new byte[160_000];
		new Random(1).nextBytes(bytes);
		String base64 = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

		assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
			assertThat(this.detector.detect(hyphenated)).isEmpty();
			assertThat(this.detector.detect(base64)).isEmpty();
		});
	}

	@Test
	void detectsSecretValuesWithPunctuation() {
		List<SensitiveDataMatch> matches = this.detector.detect("token=abcd!efgh#ijkl@mnop");

		assertThat(matches).singleElement()
			.extracting(SensitiveDataMatch::value)
			.isEqualTo("token=abcd!efgh#ijkl@mnop");
	}

	@Test
	void detectsBearerTokenPadding() {
		List<SensitiveDataMatch> matches = this.detector.detect("Authorization: Bearer abcdefgh==");

		assertThat(matches).singleElement().extracting(SensitiveDataMatch::value).isEqualTo("Bearer abcdefgh==");
	}

	@Test
	void detectsBearerToken() {
		List<SensitiveDataMatch> matches = this.detector.detect("Authorization: Bearer abc.def.ghi");

		assertThat(matches).extracting(SensitiveDataMatch::category).contains("bearer_token");
	}

	@Test
	void detectsABearerTokenWithoutAHeader() {
		assertThat(this.detector.detect("use Bearer abc123def456")).singleElement()
			.extracting(SensitiveDataMatch::value)
			.isEqualTo("Bearer abc123def456");
		assertThat(this.detector.detect("use Bearer " + "abcdefgh".repeat(4))).hasSize(1);
	}

	@Test
	void doesNotTreatProseAboutBearerTokensAsACredential() {
		assertThat(this.detector.detect("Authenticate with a bearer token.")).isEmpty();
		assertThat(this.detector.detect("Bearer authentication/authorization is required")).isEmpty();
		assertThat(this.detector.detect("Authorization: Bearer <token>")).isEmpty();
	}

	@Test
	void customPatternUsesTheGivenCategory() {
		RegexSensitiveDataDetector detector = RegexSensitiveDataDetector.builder()
			.pattern("employee_id", "EMP-\\d{4}")
			.build();

		List<SensitiveDataMatch> matches = detector.detect("id EMP-1042");

		assertThat(matches).singleElement().satisfies(match -> {
			assertThat(match.category()).isEqualTo("employee_id");
			assertThat(match.value()).isEqualTo("EMP-1042");
		});
	}

}
