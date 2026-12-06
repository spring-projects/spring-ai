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

package org.springframework.ai.google.genai.decision;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.imageio.ImageIO;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.messages.part.MediaPart;
import org.springframework.ai.chat.messages.part.TextPart;
import org.springframework.ai.content.Media;
import org.springframework.ai.decision.DecisionPrompt;
import org.springframework.ai.decision.DecisionResponse;
import org.springframework.ai.decision.input.DecisionInput;
import org.springframework.ai.decision.question.ChoiceQuestion;
import org.springframework.ai.decision.question.ScoreQuestion;
import org.springframework.ai.decision.question.YesNoQuestion;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.util.MimeTypeUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link GoogleGenAiDecisionModel}, against the Gemini Developer
 * API.
 *
 * @author Christian Tzolov
 */
@EnabledIfEnvironmentVariable(named = "GOOGLE_API_KEY", matches = ".+")
class GoogleGenAiDecisionModelIT {

	private GoogleGenAiDecisionModel decisionModel;

	@BeforeEach
	void setUp() {
		this.decisionModel = GoogleGenAiDecisionModel.builder()
			.connectionDetails(
					GoogleGenAiDecisionConnectionDetails.builder().apiKey(System.getenv("GOOGLE_API_KEY")).build())
			.build();
	}

	@Test
	void docsExample() {
		DecisionResponse response = this.decisionModel.call(DecisionPrompt.builder()
			.text("My new headphones arrived yesterday, but the left side doesn't work. Can I get my money back?")
			.question("defect",
					YesNoQuestion.builder()
						.text("Does the customer report a defect?")
						.whenYes("Part of the item does not work as it should")
						.whenNo("The item works, and the message is about something else")
						.build())
			.question("topic",
					ChoiceQuestion.builder()
						.text("What is the message about?")
						.option("delivery", "Where an order is, or when it will arrive")
						.option("product", "A problem with an item the customer received")
						.option("account", "Login, address or payment details")
						.option("other", "None of the above")
						.build())
			.question("satisfaction", ScoreQuestion.of("How satisfied is the customer?", "unhappy", "neutral", "happy"))
			.build());

		assertThat(response.getAnswers().keySet()).containsExactly("defect", "topic", "satisfaction");
		assertThat(response.getYesNo("defect").isYes()).isTrue();
		assertThat(response.getChoice("topic").getValue()).isEqualTo("product");
		assertThat(response.getChoice("topic").getProbabilities().keySet()).containsExactly("delivery", "product",
				"account", "other");
		assertThat(response.getScore("satisfaction").getNearestLevel()).isLessThanOrEqualTo(1);
		assertThat(response.getScore("satisfaction").getProbabilities()).hasSize(3);
		assertThat(response.getMetadata().getModel()).isEqualTo(GoogleGenAiDecisionOptions.DEFAULT_MODEL);
		assertThat(response.getMetadata().getUsage().getPromptTokens()).isPositive();
		assertThat(response.getMetadata().getUsage().getCompletionTokens()).isZero();
	}

	@Test
	void questionNamesTheApiRejectsAsKeys() {
		DecisionResponse response = this.decisionModel.call("Where is my order? I ordered it two weeks ago.",
				Map.of("is it about a delivery?", YesNoQuestion.of("Is the message about a delivery?")));

		assertThat(response.getYesNo("is it about a delivery?").isYes()).isTrue();
	}

	@Test
	void fieldsInput() {
		Map<String, @Nullable Object> fields = new LinkedHashMap<>();
		fields.put("message", "This is the third time my order arrives late.");
		fields.put("orders", 12);
		fields.put("late_deliveries", 3);

		DecisionResponse response = this.decisionModel.call(DecisionPrompt.builder()
			.fields(fields)
			.question("repeated", YesNoQuestion.of("Does the customer say that the problem happened before?"))
			.question("topic", ChoiceQuestion.of("What is the message about?", "delivery", "product", "account"))
			.build());

		assertThat(response.getYesNo("repeated").isYes()).isTrue();
		assertThat(response.getChoice("topic").getValue()).isEqualTo("delivery");
	}

	@Test
	void conversationInput() {
		var question = YesNoQuestion.of("Does the last assistant message answer the user's question?");

		var answered = this.decisionModel.call(
				DecisionInput.conversation(List.of(new UserMessage("Can I return the headphones?"),
						new AssistantMessage("Yes, you can return them within 30 days of delivery."))),
				Map.of("answered", question));
		var notAnswered = this.decisionModel
			.call(DecisionInput.conversation(List.of(new UserMessage("Can I return the headphones?"),
					new AssistantMessage("Your order will arrive on Friday."))), Map.of("answered", question));

		assertThat(answered.getYesNo("answered").getProbability())
			.isGreaterThan(notAnswered.getYesNo("answered").getProbability());
	}

	@Test
	void imageInput() throws Exception {
		var image = new Media(MimeTypeUtils.IMAGE_PNG, new ByteArrayResource(redSquare()));

		var response = this.decisionModel.call(DecisionInput.content(TextPart.of("A picture: "), MediaPart.of(image)),
				Map.of("color", ChoiceQuestion.of("Which color fills the picture?", "red", "green", "blue")));

		assertThat(response.getChoice("color").getValue()).isEqualTo("red");
	}

	private static byte[] redSquare() throws Exception {
		BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setColor(Color.RED);
		graphics.fillRect(0, 0, 64, 64);
		graphics.dispose();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(image, "png", out);
		return out.toByteArray();
	}

}
