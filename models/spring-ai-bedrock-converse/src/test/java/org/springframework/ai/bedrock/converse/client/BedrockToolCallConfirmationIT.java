/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.bedrock.converse.client;

import java.time.Duration;

import software.amazon.awssdk.auth.credentials.EnvironmentVariableCredentialsProvider;
import software.amazon.awssdk.regions.Region;

import org.springframework.ai.bedrock.converse.BedrockChatOptions;
import org.springframework.ai.bedrock.converse.BedrockProxyChatModel;
import org.springframework.ai.bedrock.converse.RequiresAwsCredentials;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.test.chat.client.advisor.AbstractToolCallConfirmationIT;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Tool call confirmation with Amazon Bedrock, through the Converse API.
 *
 * @author Christian Tzolov
 */
@SpringBootTest(classes = BedrockToolCallConfirmationIT.TestConfiguration.class)
@RequiresAwsCredentials
class BedrockToolCallConfirmationIT extends AbstractToolCallConfirmationIT {

	@Override
	protected ChatModel getChatModel() {
		return BedrockProxyChatModel.builder()
			.credentialsProvider(EnvironmentVariableCredentialsProvider.create())
			.region(Region.US_EAST_1)
			.timeout(Duration.ofSeconds(120))
			.options(BedrockChatOptions.builder().model("us.anthropic.claude-haiku-4-5-20251001-v1:0").build())
			.build();
	}

	@SpringBootConfiguration
	public static class TestConfiguration {

	}

}
