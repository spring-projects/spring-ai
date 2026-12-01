/*
 * Copyright 2023-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.springframework.ai.model.google.genai.autoconfigure.decision;

import io.micrometer.observation.ObservationRegistry;

import org.springframework.ai.decision.observation.DecisionModelObservationConvention;
import org.springframework.ai.google.genai.decision.GoogleGenAiDecisionConnectionDetails;
import org.springframework.ai.google.genai.decision.GoogleGenAiDecisionModel;
import org.springframework.ai.model.SpringAIModelProperties;
import org.springframework.ai.model.SpringAIModels;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * Auto-configuration for the Google GenAI decision model.
 *
 * @author Christian Tzolov
 * @since 2.1.1
 */
@AutoConfiguration(after = GoogleGenAiDecisionConnectionAutoConfiguration.class)
@ConditionalOnClass(GoogleGenAiDecisionModel.class)
@ConditionalOnProperty(name = SpringAIModelProperties.DECISION_MODEL, havingValue = SpringAIModels.GOOGLE_GEN_AI,
		matchIfMissing = true)
@EnableConfigurationProperties(GoogleGenAiDecisionProperties.class)
public class GoogleGenAiDecisionAutoConfiguration {

	@Bean
	@ConditionalOnMissingBean
	public GoogleGenAiDecisionModel googleGenAiDecisionModel(GoogleGenAiDecisionConnectionDetails connectionDetails,
			GoogleGenAiDecisionProperties decisionProperties, ObjectProvider<ObservationRegistry> observationRegistry,
			ObjectProvider<DecisionModelObservationConvention> observationConvention) {

		var decisionModelBuilder = GoogleGenAiDecisionModel.builder()
			.connectionDetails(connectionDetails)
			.options(decisionProperties.toOptions())
			.observationRegistry(observationRegistry.getIfUnique(() -> ObservationRegistry.NOOP));

		observationConvention.ifAvailable(decisionModelBuilder::observationConvention);

		return decisionModelBuilder.build();
	}

}
