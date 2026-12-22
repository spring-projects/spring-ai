/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.openai.setup;

import java.lang.reflect.Field;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import com.openai.azure.AzureUrlPathMode;
import com.openai.azure.credential.AzureApiKeyCredential;
import com.openai.client.OpenAIClient;
import com.openai.client.OpenAIClientAsync;
import com.openai.core.ClientOptions;
import com.openai.credential.Credential;
import com.openai.models.ChatModel;
import io.micrometer.core.instrument.Tag;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Unit tests for {@link OpenAiSetup}.
 *
 * @author Jewoo Shin
 */
public class OpenAiSetupTests {

	@Test
	void detectModelProvider_returnsMicrosoftFoundry_whenMicrosoftFoundryFlagIsTrue() {
		OpenAiSetup.ModelProvider result = OpenAiSetup.detectModelProvider(true, false, null, null, null);

		assertEquals(OpenAiSetup.ModelProvider.MICROSOFT_FOUNDRY, result);
	}

	@Test
	void detectModelProvider_returnsGitHubModels_whenGitHubFlagIsTrue() {
		OpenAiSetup.ModelProvider result = OpenAiSetup.detectModelProvider(false, true, null, null, null);

		assertEquals(OpenAiSetup.ModelProvider.GITHUB_MODELS, result);
	}

	@Test
	void detectModelProvider_returnsMicrosoftFoundry_whenBaseUrlMatchesAzure() {
		OpenAiSetup.ModelProvider result = OpenAiSetup.detectModelProvider(false, false,
				"https://example.openai.azure.com", null, null);

		assertEquals(OpenAiSetup.ModelProvider.MICROSOFT_FOUNDRY, result);
	}

	@Test
	void detectModelProvider_returnsGitHubModels_whenBaseUrlMatchesGitHub() {
		OpenAiSetup.ModelProvider result = OpenAiSetup.detectModelProvider(false, false,
				"https://models.github.ai/inference", null, null);

		assertEquals(OpenAiSetup.ModelProvider.GITHUB_MODELS, result);
	}

	@Test
	void detectModelProvider_returnsOpenAI_whenNoConditionsMatch() {
		OpenAiSetup.ModelProvider result = OpenAiSetup.detectModelProvider(false, false, null, null, null);

		assertEquals(OpenAiSetup.ModelProvider.OPEN_AI, result);
	}

	@Test
	void setupSyncClient_returnsClient_whenValidApiKeyProvided() {
		OpenAIClient client = OpenAiSetup.setupSyncClient(null, "valid-api-key", null, null, null, null, false, false,
				null, Duration.ofSeconds(30), 2, null, null, io.micrometer.observation.ObservationRegistry.NOOP, null,
				List.of());

		assertNotNull(client);
	}

	@Test
	void setupSyncClient_appliesCustomHeaders_whenProvided() {
		Map<String, String> customHeaders = Collections.singletonMap("X-Custom-Header", "value");

		OpenAIClient client = OpenAiSetup.setupSyncClient(null, "valid-api-key", null, null, null, null, false, false,
				null, Duration.ofSeconds(30), 2, null, customHeaders,
				io.micrometer.observation.ObservationRegistry.NOOP, null, List.of());

		assertNotNull(client);
	}

	@Test
	void calculateBaseUrl_returnsDefaultOpenAIUrl_whenBaseUrlIsNull() {
		String result = OpenAiSetup.calculateBaseUrl(null, OpenAiSetup.ModelProvider.OPEN_AI, null, null);

		assertEquals(OpenAiSetup.OPENAI_URL, result);
	}

	@Test
	void calculateBaseUrl_returnsGitHubUrl_whenModelHostIsGitHub() {
		String result = OpenAiSetup.calculateBaseUrl(null, OpenAiSetup.ModelProvider.GITHUB_MODELS, null, null);

		assertEquals(OpenAiSetup.GITHUB_MODELS_URL, result);
	}

	@Test
	void calculateBaseUrl_returnsCorrectMicrosoftFoundryUrl_whenMicrosoftFoundryEndpointProvided() {
		String endpoint = "https://xxx.openai.azure.com/openai/v1/";
		String result = OpenAiSetup.calculateBaseUrl(endpoint, OpenAiSetup.ModelProvider.MICROSOFT_FOUNDRY,
				ChatModel.GPT_5_4_MINI.asString(), null);

		assertEquals("https://xxx.openai.azure.com/openai/v1", result);
	}

	@Test
	void setupSyncClient_returnsClient_whenMicrosoftFoundryEndpointAndApiKeyProvided() {
		String endpoint = "https://xxx.openai.azure.com/openai/v1/";
		String apiKey = "test-foundry-api-key";
		String deploymentName = ChatModel.GPT_5_2.asString();

		OpenAIClient client = OpenAiSetup.setupSyncClient(endpoint, apiKey, null, deploymentName, null, null, true,
				false, null, Duration.ofSeconds(30), 2, null, null, io.micrometer.observation.ObservationRegistry.NOOP,
				null, List.of());

		assertNotNull(client);
	}

	@Test
	void setupSyncClient_usesApiKeyHeader_notBearerToken_forMicrosoftFoundry() throws Exception {
		OpenAIClient client = OpenAiSetup.setupSyncClient("https://my-resource.openai.azure.com/", "my-foundry-key",
				null, null, null, null, true, false, null, Duration.ofSeconds(30), 2, null, null,
				io.micrometer.observation.ObservationRegistry.NOOP, null, List.of());

		Field field = client.getClass().getDeclaredField("clientOptions");
		field.setAccessible(true);
		ClientOptions options = (ClientOptions) field.get(client);
		assertInstanceOf(AzureApiKeyCredential.class, options.credential());
		AzureApiKeyCredential credential = (AzureApiKeyCredential) options.credential();
		assertEquals("my-foundry-key", credential.apiKey());
		assertThat(options.headers().values("Authorization")).isEmpty();
	}

	@Test
	void setupSyncClient_propagatesLegacyPathMode_forMicrosoftFoundryProxyHost() throws Exception {
		OpenAIClient client = OpenAiSetup.setupSyncClient("https://enterprise-proxy.example.com/azure-openai-api",
				"my-foundry-key", null, "my-deployment", null, null, true, false, null, Duration.ofSeconds(30), 2, null,
				null, io.micrometer.observation.ObservationRegistry.NOOP, null, List.of());

		Field field = client.getClass().getDeclaredField("clientOptions");
		field.setAccessible(true);
		ClientOptions options = (ClientOptions) field.get(client);
		assertEquals(AzureUrlPathMode.LEGACY, options.azureUrlPathMode());
	}

	@Test
	void setupAsyncClient_propagatesLegacyPathMode_forMicrosoftFoundryProxyHost() throws Exception {
		OpenAIClientAsync client = OpenAiSetup.setupAsyncClient("https://enterprise-proxy.example.com/azure-openai-api",
				"my-foundry-key", null, "my-deployment", null, null, true, false, null, Duration.ofSeconds(30), 2, null,
				null, io.micrometer.observation.ObservationRegistry.NOOP, null, List.of());

		Field field = client.getClass().getDeclaredField("clientOptions");
		field.setAccessible(true);
		ClientOptions options = (ClientOptions) field.get(client);
		assertEquals(AzureUrlPathMode.LEGACY, options.azureUrlPathMode());
	}

	@Test
	void setupSyncClient_propagatesUnifiedPathMode_forMicrosoftFoundryUnifiedEndpoint() throws Exception {
		OpenAIClient client = OpenAiSetup.setupSyncClient("https://my-resource.openai.azure.com/openai/v1",
				"my-foundry-key", null, null, null, null, true, false, null, Duration.ofSeconds(30), 2, null, null,
				io.micrometer.observation.ObservationRegistry.NOOP, null, List.of());

		Field field = client.getClass().getDeclaredField("clientOptions");
		field.setAccessible(true);
		ClientOptions options = (ClientOptions) field.get(client);
		assertEquals(AzureUrlPathMode.UNIFIED, options.azureUrlPathMode());
	}

	@Test
	void setupSyncClient_keepsAutoPathMode_forNonFoundryProvider() throws Exception {
		OpenAIClient client = OpenAiSetup.setupSyncClient(null, "sk-test", null, null, null, null, false, false, null,
				Duration.ofSeconds(30), 2, null, null, io.micrometer.observation.ObservationRegistry.NOOP, null,
				List.of());

		Field field = client.getClass().getDeclaredField("clientOptions");
		field.setAccessible(true);
		ClientOptions options = (ClientOptions) field.get(client);
		assertEquals(AzureUrlPathMode.AUTO, options.azureUrlPathMode());
	}

	@Test
	void setupSyncClient_propagatesLegacyPathMode_whenCredentialProvidedWithoutApiKey() throws Exception {
		Credential credential = AzureApiKeyCredential.create("explicit-credential-key");
		OpenAIClient client = OpenAiSetup.setupSyncClient("https://enterprise-proxy.example.com/azure-openai-api", null,
				credential, "my-deployment", null, null, true, false, null, Duration.ofSeconds(30), 2, null, null,
				io.micrometer.observation.ObservationRegistry.NOOP, null, List.of());

		Field field = client.getClass().getDeclaredField("clientOptions");
		field.setAccessible(true);
		ClientOptions options = (ClientOptions) field.get(client);
		assertEquals(AzureUrlPathMode.LEGACY, options.azureUrlPathMode());
	}

	@Test
	void setupSyncClient_keepsAutoPathMode_forGitHubModelsProvider() throws Exception {
		OpenAIClient client = OpenAiSetup.setupSyncClient(null, "ghp-test", null, null, null, null, false, true, null,
				Duration.ofSeconds(30), 2, null, null, io.micrometer.observation.ObservationRegistry.NOOP, null,
				List.of());

		Field field = client.getClass().getDeclaredField("clientOptions");
		field.setAccessible(true);
		ClientOptions options = (ClientOptions) field.get(client);
		assertEquals(AzureUrlPathMode.AUTO, options.azureUrlPathMode());
	}

	@Test
	void setupSyncAndAsyncClients_disambiguateConnectionPoolGaugesInSharedRegistry() {
		SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();

		OpenAiSetup.setupSyncClient(null, "sk-test", null, null, null, null, false, false, null, Duration.ofSeconds(30),
				2, null, null, ObservationRegistry.NOOP, meterRegistry, List.of(),
				List.of(Tag.of("spring.ai.model", "chat")));
		OpenAiSetup.setupAsyncClient(null, "sk-test", null, null, null, null, false, false, null,
				Duration.ofSeconds(30), 2, null, null, ObservationRegistry.NOOP, meterRegistry, List.of(),
				List.of(Tag.of("spring.ai.model", "chat")));

		assertThat(meterRegistry.find("okhttp.pool.connection.count").gauges()).hasSize(4);
		assertThat(meterRegistry.find("okhttp.pool.connection.count")
			.tags("client.kind", "sync", "spring.ai.model", "chat")
			.gauges()).hasSize(2);
		assertThat(meterRegistry.find("okhttp.pool.connection.count")
			.tags("client.kind", "async", "spring.ai.model", "chat")
			.gauges()).hasSize(2);
	}

	@Test
	void setupNoAuthSyncAndAsyncClients_disambiguateConnectionPoolGaugesInSharedRegistry() {
		SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();

		OpenAiSetup.setupSyncClient("http://localhost:8080/v1", "", null, null, null, null, false, false, null,
				Duration.ofSeconds(30), 0, null, null, ObservationRegistry.NOOP, meterRegistry, List.of(),
				List.of(Tag.of("spring.ai.model", "chat")));
		OpenAiSetup.setupAsyncClient("http://localhost:8080/v1", "", null, null, null, null, false, false, null,
				Duration.ofSeconds(30), 0, null, null, ObservationRegistry.NOOP, meterRegistry, List.of(),
				List.of(Tag.of("spring.ai.model", "chat")));

		assertThat(meterRegistry.find("okhttp.pool.connection.count")
			.tags("client.kind", "sync", "spring.ai.model", "chat")
			.gauges()).hasSize(2);
		assertThat(meterRegistry.find("okhttp.pool.connection.count")
			.tags("client.kind", "async", "spring.ai.model", "chat")
			.gauges()).hasSize(2);
	}

}
