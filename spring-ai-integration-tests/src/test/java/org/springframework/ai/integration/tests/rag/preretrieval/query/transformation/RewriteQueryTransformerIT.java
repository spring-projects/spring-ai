/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.integration.tests.rag.preretrieval.query.transformation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.integration.tests.TestApplication;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.preretrieval.query.transformation.QueryTransformer;
import org.springframework.ai.rag.preretrieval.query.transformation.RewriteQueryTransformer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link RewriteQueryTransformer}.
 *
 * @author Thomas Vitale
 */
@SpringBootTest(classes = TestApplication.class)
@EnabledIfEnvironmentVariable(named = "OPENAI_API_KEY", matches = ".+")
class RewriteQueryTransformerIT {

	@Autowired
	OpenAiChatModel openAiChatModel;

	@Test
	void whenTransformerWithDefaults() {
		Query query = new Query("What are the main tourist attractions in L.A.?");
		QueryTransformer queryTransformer = RewriteQueryTransformer.builder()
			.chatClientBuilder(ChatClient.builder(this.openAiChatModel))
			.build();

		Query transformedQuery = queryTransformer.apply(query);

		assertThat(transformedQuery).isNotNull();
		assertThat(transformedQuery.text()).containsIgnoringCase("Angeles");
	}

}
