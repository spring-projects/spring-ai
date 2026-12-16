/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.bedrock.converse;

import java.time.Duration;

import software.amazon.awssdk.auth.credentials.EnvironmentVariableCredentialsProvider;
import software.amazon.awssdk.regions.Region;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.context.annotation.Bean;

@SpringBootConfiguration
public class BedrockConverseTestConfiguration {

	@Bean
	public BedrockProxyChatModel bedrockConverseChatModel() {

		String modelId = "us.anthropic.claude-haiku-4-5-20251001-v1:0";

		return BedrockProxyChatModel.builder()
			.credentialsProvider(EnvironmentVariableCredentialsProvider.create())
			.region(Region.US_EAST_1)
			// .region(Region.US_EAST_1)
			.timeout(Duration.ofSeconds(120))
			.options(BedrockChatOptions.builder().model(modelId).build())
			.build();
	}

}
