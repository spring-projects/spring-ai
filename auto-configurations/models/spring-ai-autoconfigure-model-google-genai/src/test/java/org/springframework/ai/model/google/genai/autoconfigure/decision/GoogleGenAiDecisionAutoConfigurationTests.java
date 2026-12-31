/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.google.genai.autoconfigure.decision;

import java.util.Optional;

import com.google.auth.oauth2.UserCredentials;
import com.google.genai.ApiClient;
import com.google.genai.Client;
import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import org.springframework.ai.decision.DecisionModel;
import org.springframework.ai.decision.observation.DecisionModelObservationConvention;
import org.springframework.ai.google.genai.decision.GoogleGenAiDecisionConnectionDetails;
import org.springframework.ai.google.genai.decision.GoogleGenAiDecisionModel;
import org.springframework.ai.google.genai.decision.GoogleGenAiDecisionOptions;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link GoogleGenAiDecisionAutoConfiguration} and
 * {@link GoogleGenAiDecisionConnectionAutoConfiguration}.
 *
 * @author Christian Tzolov
 */
class GoogleGenAiDecisionAutoConfigurationTests {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withPropertyValues("spring.ai.google.genai.decision.api-key=test-key")
		.withConfiguration(AutoConfigurations.of(GoogleGenAiDecisionAutoConfiguration.class,
				GoogleGenAiDecisionConnectionAutoConfiguration.class));

	@Test
	void createsDecisionModelWithTheDefaultModel() {
		this.contextRunner.run(context -> {
			assertThat(context).hasSingleBean(DecisionModel.class);
			assertThat(context.getBean(GoogleGenAiDecisionModel.class).getOptions().getModel())
				.isEqualTo(GoogleGenAiDecisionOptions.DEFAULT_MODEL);
			GoogleGenAiDecisionConnectionDetails connectionDetails = context
				.getBean(GoogleGenAiDecisionConnectionDetails.class);
			assertThat(connectionDetails.getGenAiClient().vertexAI()).isFalse();
			assertThat(connectionDetails.getApiVersion())
				.isEqualTo(GoogleGenAiDecisionConnectionDetails.DEFAULT_API_VERSION);
		});
	}

	@Test
	void appliesTheConfiguredModel() {
		this.contextRunner.withPropertyValues("spring.ai.google.genai.decision.model=gemini-decision-2")
			.run(context -> assertThat(context.getBean(GoogleGenAiDecisionModel.class).getOptions().getModel())
				.isEqualTo("gemini-decision-2"));
	}

	@Test
	void failsWithoutAnApiKeyOrAProjectId() {
		new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(GoogleGenAiDecisionAutoConfiguration.class,
					GoogleGenAiDecisionConnectionAutoConfiguration.class))
			.run(context -> assertThat(context).hasFailed()
				.getFailure()
				.rootCause()
				.hasMessageContaining("spring.ai.google.genai.decision.api-key")
				.hasMessageContaining("spring.ai.google.genai.decision.project-id"));
	}

	@Test
	void connectsToVertexAiWithAProjectAndCredentials() {
		ApplicationContextRunner vertexContextRunner = new ApplicationContextRunner()
			.withPropertyValues("spring.ai.google.genai.decision.project-id=test-project",
					"spring.ai.google.genai.decision.credentials-uri=classpath:fake-credentials.json",
					"spring.ai.google.genai.decision.timeout=5s")
			.withConfiguration(AutoConfigurations.of(GoogleGenAiDecisionAutoConfiguration.class,
					GoogleGenAiDecisionConnectionAutoConfiguration.class));

		vertexContextRunner.run(context -> {
			assertThat(context).hasSingleBean(GoogleGenAiDecisionModel.class);
			Client client = context.getBean(GoogleGenAiDecisionConnectionDetails.class).getGenAiClient();
			assertThat(client.vertexAI()).isTrue();
			assertThat(apiClient(client).project()).isEqualTo("test-project");
			assertThat(apiClient(client).location()).isEqualTo("global");
			assertThat(apiClient(client).credentials()).isInstanceOfSatisfying(UserCredentials.class,
					credentials -> assertThat(credentials.getClientId())
						.isEqualTo("test-client-id.apps.googleusercontent.com"));
			assertThat(timeout(client)).contains(5_000);
		});
		vertexContextRunner.withPropertyValues("spring.ai.google.genai.decision.location=eu")
			.run(context -> assertThat(
					apiClient(context.getBean(GoogleGenAiDecisionConnectionDetails.class).getGenAiClient()).location())
				.isEqualTo("eu"));
	}

	@Test
	void prefersTheApiKeyToTheVertexAiSettings() {
		this.contextRunner
			.withPropertyValues("spring.ai.google.genai.decision.project-id=test-project",
					"spring.ai.google.genai.decision.credentials-uri=classpath:fake-credentials.json")
			.run(context -> assertThat(
					context.getBean(GoogleGenAiDecisionConnectionDetails.class).getGenAiClient().vertexAI())
				.isFalse());
	}

	@Test
	void needsNoApiKeyWhenAnotherProviderIsSelected() {
		new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(GoogleGenAiDecisionAutoConfiguration.class,
					GoogleGenAiDecisionConnectionAutoConfiguration.class))
			.withPropertyValues("spring.ai.model.decision=none")
			.run(context -> {
				assertThat(context).hasNotFailed();
				assertThat(context).doesNotHaveBean(GoogleGenAiDecisionConnectionDetails.class);
				assertThat(context).doesNotHaveBean(GoogleGenAiDecisionModel.class);
			});
	}

	@Test
	void givesTheClientTheConfiguredTimeout() {
		this.contextRunner.run(context -> {
			assertThat(context.getBean(GoogleGenAiDecisionConnectionProperties.class).getTimeout())
				.isEqualTo(GoogleGenAiDecisionConnectionDetails.DEFAULT_TIMEOUT);
			assertThat(timeout(context.getBean(GoogleGenAiDecisionConnectionDetails.class).getGenAiClient()))
				.contains(120_000);
		});
		this.contextRunner.withPropertyValues("spring.ai.google.genai.decision.timeout=5s")
			.run(context -> assertThat(
					timeout(context.getBean(GoogleGenAiDecisionConnectionDetails.class).getGenAiClient()))
				.contains(5_000));
	}

	@Test
	void treatsABlankModelAsTheDefaultOne() {
		this.contextRunner.withPropertyValues("spring.ai.google.genai.decision.model=")
			.run(context -> assertThat(context.getBean(GoogleGenAiDecisionModel.class).getOptions().getModel())
				.isEqualTo(GoogleGenAiDecisionOptions.DEFAULT_MODEL));
	}

	@Test
	void acceptsObservationRegistryAndConvention() {
		DecisionModelObservationConvention convention = Mockito.mock(DecisionModelObservationConvention.class);

		this.contextRunner.withBean(ObservationRegistry.class, ObservationRegistry::create)
			.withBean(DecisionModelObservationConvention.class, () -> convention)
			.run(context -> assertThat(context).hasSingleBean(GoogleGenAiDecisionModel.class));
	}

	@Test
	void disabledWhenTheDecisionModelIsAnotherProvider() {
		this.contextRunner.withPropertyValues("spring.ai.model.decision=none")
			.run(context -> assertThat(context).doesNotHaveBean(GoogleGenAiDecisionModel.class));
		this.contextRunner.withPropertyValues("spring.ai.model.decision=google-genai")
			.run(context -> assertThat(context).hasSingleBean(GoogleGenAiDecisionModel.class));
	}

	@Test
	void backsOffWhenTheApplicationDefinesItsOwnBeans() {
		this.contextRunner.withUserConfiguration(CustomDecisionModelConfiguration.class).run(context -> {
			assertThat(context).hasSingleBean(GoogleGenAiDecisionModel.class);
			assertThat(context.getBean(GoogleGenAiDecisionModel.class))
				.isSameAs(CustomDecisionModelConfiguration.CUSTOM_MODEL);
		});
		GoogleGenAiDecisionConnectionDetails custom = GoogleGenAiDecisionConnectionDetails.builder()
			.apiKey("other-key")
			.build();
		this.contextRunner.withBean(GoogleGenAiDecisionConnectionDetails.class, () -> custom)
			.run(context -> assertThat(context.getBean(GoogleGenAiDecisionConnectionDetails.class)).isSameAs(custom));
	}

	private static Optional<Integer> timeout(Client client) {
		return apiClient(client).httpOptions().timeout();
	}

	private static ApiClient apiClient(Client client) {
		ApiClient apiClient = (ApiClient) ReflectionTestUtils.getField(client, "apiClient");
		assertThat(apiClient).isNotNull();
		return apiClient;
	}

	@Configuration(proxyBeanMethods = false)
	static class CustomDecisionModelConfiguration {

		static final GoogleGenAiDecisionModel CUSTOM_MODEL = GoogleGenAiDecisionModel.builder()
			.connectionDetails(GoogleGenAiDecisionConnectionDetails.builder().apiKey("custom-key").build())
			.build();

		@Bean
		GoogleGenAiDecisionModel googleGenAiDecisionModel() {
			return CUSTOM_MODEL;
		}

	}

}
