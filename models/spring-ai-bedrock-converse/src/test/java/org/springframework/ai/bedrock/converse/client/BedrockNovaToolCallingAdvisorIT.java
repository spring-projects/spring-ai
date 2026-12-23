/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.bedrock.converse.client;

import java.time.Duration;

import org.junit.jupiter.api.Disabled;
import software.amazon.awssdk.auth.credentials.EnvironmentVariableCredentialsProvider;
import software.amazon.awssdk.regions.Region;

import org.springframework.ai.bedrock.converse.BedrockChatOptions;
import org.springframework.ai.bedrock.converse.BedrockProxyChatModel;
import org.springframework.ai.bedrock.converse.RequiresAwsCredentials;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.test.chat.client.advisor.AbstractToolCallingAdvisorIT;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Integration tests for {@link ToolCallingAdvisor} functionality with Bedrock SDK.
 *
 * @author Christian Tzolov
 * @author Sebastien Deleuze
 */
@SpringBootTest
@RequiresAwsCredentials
@Disabled
class BedrockNovaToolCallingAdvisorIT extends AbstractToolCallingAdvisorIT {

	@Override
	protected ChatModel getChatModel() {
		String modelId = "us.amazon.nova-pro-v1:0";

		return BedrockProxyChatModel.builder()
			.credentialsProvider(EnvironmentVariableCredentialsProvider.create())
			.region(Region.US_EAST_1)
			.timeout(Duration.ofSeconds(120))
			.options(BedrockChatOptions.builder().model(modelId).build())
			.build();
	}

	@SpringBootConfiguration
	public static class TestConfiguration {

	}

}
