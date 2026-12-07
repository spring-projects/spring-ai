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

import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.google.genai.gaos.models.decisions.Answer;
import com.google.genai.gaos.models.decisions.ChoiceQuestionInstructions;
import com.google.genai.gaos.models.decisions.CreateDecisionRequest;
import com.google.genai.gaos.models.decisions.CreateDecisionResponse;
import com.google.genai.gaos.models.decisions.DecisionInputContent;
import com.google.genai.gaos.models.decisions.Input;
import com.google.genai.gaos.models.decisions.NoulAnswer;
import com.google.genai.gaos.models.decisions.NoulCriteria;
import com.google.genai.gaos.models.decisions.NoulQuestion;
import com.google.genai.gaos.models.decisions.NoulQuestionInstructions;
import com.google.genai.gaos.models.decisions.PromptFeedback;
import com.google.genai.gaos.models.decisions.Question;
import com.google.genai.gaos.models.decisions.ScoreQuestionInstructions;
import com.google.genai.gaos.models.interactions.AudioContent;
import com.google.genai.gaos.models.interactions.AudioContentMimeType;
import com.google.genai.gaos.models.interactions.DocumentContent;
import com.google.genai.gaos.models.interactions.DocumentContentMimeType;
import com.google.genai.gaos.models.interactions.ImageContent;
import com.google.genai.gaos.models.interactions.ImageContentMimeType;
import com.google.genai.gaos.models.interactions.TextContent;
import com.google.genai.gaos.models.interactions.VideoContent;
import com.google.genai.gaos.models.interactions.VideoContentMimeType;
import org.jspecify.annotations.Nullable;

import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.part.MediaPart;
import org.springframework.ai.chat.messages.part.MessagePart;
import org.springframework.ai.chat.messages.part.TextPart;
import org.springframework.ai.chat.messages.part.ToolCallPart;
import org.springframework.ai.chat.messages.part.ToolResultPart;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.metadata.EmptyUsage;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.content.Media;
import org.springframework.ai.decision.DecisionPrompt;
import org.springframework.ai.decision.DecisionResponse;
import org.springframework.ai.decision.DecisionResponseMetadata;
import org.springframework.ai.decision.answer.ChoiceAnswer;
import org.springframework.ai.decision.answer.DecisionAnswer;
import org.springframework.ai.decision.answer.RefusalAnswer;
import org.springframework.ai.decision.answer.ScoreAnswer;
import org.springframework.ai.decision.answer.YesNoAnswer;
import org.springframework.ai.decision.input.ConversationInput;
import org.springframework.ai.decision.input.DecisionInput;
import org.springframework.ai.decision.input.FieldsInput;
import org.springframework.ai.decision.input.TextInput;
import org.springframework.ai.decision.question.ChoiceQuestion;
import org.springframework.ai.decision.question.DecisionQuestion;
import org.springframework.ai.decision.question.ScoreLevel;
import org.springframework.ai.decision.question.ScoreQuestion;
import org.springframework.ai.decision.question.YesNoQuestion;
import org.springframework.ai.util.JsonHelper;
import org.springframework.util.Assert;
import org.springframework.util.MimeType;
import org.springframework.util.StringUtils;

/**
 * Maps a {@link DecisionPrompt} to a Gemini Decisions API request, and the API response
 * back to a {@link DecisionResponse}.
 *
 * <p>
 * An input made of text only is sent as a string. Any other input becomes a list of
 * content blocks, in order: text blocks, and an image, audio, video or document block for
 * each media. The content parts of a {@link TextInput} are sent as they are. The fields
 * of a {@link FieldsInput} become one {@code name: value} line each, a value that is not
 * a string as JSON. A conversation becomes the lines of each message, prefixed with its
 * role, with tool calls and results as extra lines and media where it appears, since the
 * API takes no conversation history. The API joins adjacent text blocks without a
 * separator, so the line breaks are part of the text.
 *
 * <p>
 * A {@link YesNoQuestion} becomes a {@code noul} question with its criteria, a
 * {@link ChoiceQuestion} a {@code choice} question and a {@link ScoreQuestion} a
 * {@code score} question whose levels are sent as {@code label: description}, since a
 * level is a single string for the API.
 *
 * <p>
 * The API identifies questions by keys of letters, digits, underscores and hyphens, up to
 * 64 characters. A question name that fits is its key; any other name is sent under a
 * generated key, which the model never sees, and mapped back in the response.
 *
 * @author Christian Tzolov
 * @since 2.1.1
 */
final class GoogleGenAiDecisionMapper {

	/**
	 * The error codes of an HTTP 400 response that tell the request was blocked, as
	 * opposed to invalid.
	 */
	private static final Set<String> BLOCK_CODES = Set.of("safety", "prohibited_content", "blocklist", "image_safety",
			"content_blocked");

	private static final Pattern QUESTION_KEY = Pattern.compile("[A-Za-z0-9_-]{1,64}");

	private static final MimeType PDF = MimeType.valueOf("application/pdf");

	private static final JsonHelper JSON = new JsonHelper();

	private GoogleGenAiDecisionMapper() {
	}

	// Request

	/**
	 * The key each question is sent under, by question name, in the order of the names:
	 * the name itself when the API accepts it as a key, a generated one otherwise.
	 */
	static Map<String, String> questionKeys(Collection<String> names) {
		Set<String> taken = names.stream()
			.filter(name -> QUESTION_KEY.matcher(name).matches())
			.collect(Collectors.toCollection(HashSet::new));
		Map<String, String> keys = new LinkedHashMap<>();
		int position = 0;
		for (String name : names) {
			String key = name;
			if (!QUESTION_KEY.matcher(name).matches()) {
				key = "q" + position;
				while (!taken.add(key)) {
					key += "_";
				}
			}
			keys.put(name, key);
			position++;
		}
		return keys;
	}

	static CreateDecisionRequest request(DecisionPrompt prompt, String model, Map<String, String> keys) {
		Map<String, Question> questions = new LinkedHashMap<>();
		prompt.getQuestions().forEach((name, question) -> questions.put(key(keys, name), question(question)));
		return CreateDecisionRequest.builder()
			.model(model)
			.input(input(prompt.getInstructions()))
			.questions(questions)
			.build();
	}

	private static String key(Map<String, String> keys, String name) {
		String key = keys.get(name);
		Assert.state(key != null, () -> "No key for question '" + name + "'");
		return key;
	}

	static Input input(DecisionInput input) {
		Blocks blocks = new Blocks();
		if (input instanceof TextInput textInput) {
			textInput.getParts().forEach(part -> blocks.part(part, "the input"));
		}
		else if (input instanceof FieldsInput fieldsInput) {
			fieldsInput.getFields().forEach((name, value) -> {
				blocks.line(name + ": ");
				String field = "field '" + name + "'";
				if (value instanceof MessagePart part) {
					blocks.part(part, field);
				}
				else if (FieldsInput.isPartList(value)) {
					((List<?>) value).forEach(part -> blocks.part((MessagePart) part, field));
				}
				else {
					blocks.text(value instanceof String string ? string : JSON.toJson(value));
				}
			});
		}
		else if (input instanceof ConversationInput conversationInput) {
			conversationInput.getMessages().forEach(message -> message(message, blocks));
		}
		else {
			// Unreachable while DecisionInput is sealed to the three kinds above.
			throw new IllegalStateException("Unexpected decision input of type " + input.getClass().getName());
		}
		return blocks.toInput();
	}

	/**
	 * Adds a message: a line that starts with its role for its first content, then a line
	 * for each further text, tool call and tool result, and each media where it appears.
	 * Reasoning and unknown parts are not sent, and a message with nothing else adds
	 * nothing at all.
	 */
	private static void message(Message message, Blocks blocks) {
		String role = message.getMessageType().getValue();
		boolean started = false;
		for (MessagePart part : ConversationInput.parts(message)) {
			if (part instanceof MediaPart mediaPart) {
				if (!started) {
					blocks.line(role + ":");
				}
				blocks.media(mediaPart.media());
			}
			else {
				String line = line(part);
				if (line == null) {
					continue;
				}
				blocks.line(started ? line : role + ": " + line);
			}
			started = true;
		}
	}

	private static @Nullable String line(MessagePart part) {
		if (part instanceof TextPart textPart) {
			return StringUtils.hasText(textPart.text()) ? textPart.text() : null;
		}
		if (part instanceof ToolCallPart toolCallPart) {
			return "[calls " + toolCallPart.toolCall().name() + " " + toolCallPart.toolCall().arguments() + "]";
		}
		if (part instanceof ToolResultPart toolResultPart) {
			String result = toolResultPart.content()
				.stream()
				.filter(TextPart.class::isInstance)
				.map(TextPart.class::cast)
				.map(TextPart::text)
				.collect(Collectors.joining());
			String name = toolResultPart.name() != null ? toolResultPart.name() : toolResultPart.id();
			return name != null ? name + ": " + result : result;
		}
		return null;
	}

	/**
	 * The media as an image, audio, video or document block, with its bytes inline as
	 * base64 or its URL as a reference.
	 */
	private static DecisionInputContent media(Media media) {
		MimeType mimeType = media.getMimeType();
		String type = mimeType.getType() + "/" + mimeType.getSubtype();
		Object data = media.getData();
		String inline = null;
		String uri = null;
		if (data instanceof byte[] bytes) {
			inline = Base64.getEncoder().encodeToString(bytes);
		}
		else {
			String url = data.toString();
			if (url.startsWith("data:")) {
				int marker = url.indexOf(";base64,");
				Assert.isTrue(marker > 0, "Only base64 data URLs are supported as decision input media");
				inline = url.substring(marker + ";base64,".length());
			}
			else {
				uri = url;
			}
		}
		switch (mimeType.getType()) {
			case "image":
				return ImageContent.builder().mimeType(ImageContentMimeType.of(type)).data(inline).uri(uri).build();
			case "audio":
				return AudioContent.builder().mimeType(AudioContentMimeType.of(type)).data(inline).uri(uri).build();
			case "video":
				return VideoContent.builder().mimeType(VideoContentMimeType.of(type)).data(inline).uri(uri).build();
			default:
				if (PDF.equalsTypeAndSubtype(mimeType)) {
					return DocumentContent.builder()
						.mimeType(DocumentContentMimeType.of(type))
						.data(inline)
						.uri(uri)
						.build();
				}
				throw new IllegalArgumentException("Unsupported decision input media type " + mimeType
						+ ": the Gemini Decisions API accepts images, audio, video and PDF documents");
		}
	}

	static Question question(DecisionQuestion question) {
		if (question instanceof YesNoQuestion yesNo) {
			NoulQuestion.Builder builder = NoulQuestion.builder()
				.instructions(NoulQuestionInstructions.of(yesNo.getText()));
			if (yesNo.getWhenYes() != null || yesNo.getWhenNo() != null) {
				builder.criteria(NoulCriteria.builder()
					.trueDescription(yesNo.getWhenYes())
					.falseDescription(yesNo.getWhenNo())
					.build());
			}
			return builder.build();
		}
		if (question instanceof ChoiceQuestion choice) {
			// An option without a description is sent with an empty one.
			Map<String, String> criteria = new LinkedHashMap<>();
			choice.getOptions()
				.forEach((option, description) -> criteria.put(option, description != null ? description : ""));
			return com.google.genai.gaos.models.decisions.ChoiceQuestion.builder()
				.instructions(ChoiceQuestionInstructions.of(choice.getText()))
				.criteria(criteria)
				.build();
		}
		if (question instanceof ScoreQuestion score) {
			List<String> criteria = new ArrayList<>();
			for (ScoreLevel level : score.getLevels()) {
				criteria.add(level.getDescription() != null ? level.getLabel() + ": " + level.getDescription()
						: level.getLabel());
			}
			return com.google.genai.gaos.models.decisions.ScoreQuestion.builder()
				.instructions(ScoreQuestionInstructions.of(score.getText()))
				.criteria(criteria)
				.build();
		}
		// Unreachable while DecisionQuestion is sealed to the three kinds above.
		throw new IllegalStateException("Unexpected decision question of type " + question.getClass().getName());
	}

	// Response

	/**
	 * The response to the prompt. A question the API left unanswered is refused when the
	 * response reports that the prompt was blocked; without such a report it is an error.
	 */
	static DecisionResponse response(DecisionPrompt prompt, Map<String, String> keys, String model,
			CreateDecisionResponse response) {
		Map<String, Answer> answers = response.answers().orElse(Map.of());
		Set<String> asked = new HashSet<>(keys.values());
		for (String key : answers.keySet()) {
			Assert.state(asked.contains(key),
					() -> "The response answers '" + key + "', which is not a question of the request");
		}
		String blockReason = response.promptFeedback().map(GoogleGenAiDecisionMapper::blockReason).orElse(null);
		DecisionResponse.Builder builder = DecisionResponse.builder(prompt)
			.metadata(DecisionResponseMetadata.builder()
				.model(model)
				.usage(usage(response.usage().orElse(null)))
				.build());
		prompt.getQuestions().forEach((name, question) -> {
			Answer answer = answers.get(key(keys, name));
			if (answer != null) {
				builder.answer(name, answer(name, question, answer));
			}
			else if (blockReason != null) {
				builder.answer(name, RefusalAnswer.builder().reason(blockReason).build());
			}
		});
		return builder.build();
	}

	/**
	 * A response that refuses every question of the prompt for the given reason, for a
	 * request the API blocked as a whole.
	 */
	static DecisionResponse refused(DecisionPrompt prompt, String model, String reason) {
		DecisionResponse.Builder builder = DecisionResponse.builder(prompt)
			.metadata(DecisionResponseMetadata.builder().model(model).build());
		RefusalAnswer refusal = RefusalAnswer.builder().reason(reason).build();
		prompt.getQuestions().keySet().forEach(name -> builder.answer(name, refusal));
		return builder.build();
	}

	/**
	 * The reason a request was blocked, when the body of an HTTP 400 response says so: an
	 * {@code error} whose {@code code} is one of the block codes. Any other body, such as
	 * the one of an invalid request, gives {@code null}.
	 */
	static @Nullable String blockReason(@Nullable String errorBody) {
		if (!StringUtils.hasText(errorBody)) {
			return null;
		}
		Map<String, Object> body;
		try {
			body = JSON.fromJsonToMap(errorBody);
		}
		catch (RuntimeException ex) {
			return null;
		}
		if (!(body.get("error") instanceof Map<?, ?> error) || !(error.get("code") instanceof String code)
				|| !BLOCK_CODES.contains(code.toLowerCase(Locale.ROOT))) {
			return null;
		}
		return reason(code, error.get("message") instanceof String message ? message : null);
	}

	private static @Nullable String blockReason(PromptFeedback feedback) {
		String code = feedback.blockReason().map(reason -> reason.value()).orElse(null);
		String message = feedback.blockReasonMessage().orElse(null);
		if (!StringUtils.hasText(code)) {
			return StringUtils.hasText(message) ? message : null;
		}
		return reason(code, message);
	}

	private static String reason(String code, @Nullable String message) {
		return StringUtils.hasText(message) ? code + ": " + message : code;
	}

	private static DecisionAnswer answer(String name, DecisionQuestion question, Answer answer) {
		if (answer instanceof NoulAnswer noul) {
			return YesNoAnswer.builder().probability(required(name, "noul", noul.noul().orElse(null))).build();
		}
		if (answer instanceof com.google.genai.gaos.models.decisions.ChoiceAnswer choice) {
			return ChoiceAnswer.builder()
				.value(required(name, "choice", choice.choice().orElse(null)))
				.probabilities(choiceProbabilities(question, choice.probabilities().orElse(Map.of())))
				.confidence(choice.confidence().orElse(null))
				.build();
		}
		if (answer instanceof com.google.genai.gaos.models.decisions.ScoreAnswer score) {
			return ScoreAnswer.builder()
				.value(required(name, "score", score.score().orElse(null)))
				.probabilities(scoreProbabilities(name, question, score.probabilities().orElse(Map.of())))
				.confidence(score.confidence().orElse(null))
				.build();
		}
		throw new IllegalStateException(
				"Unsupported answer of type '" + answer.type() + "' to question '" + name + "'");
	}

	private static <T> T required(String name, String field, @Nullable T value) {
		Assert.state(value != null, () -> "The answer to question '" + name + "' has no '" + field + "'");
		return value;
	}

	/**
	 * The probabilities in the order the options were declared in, since the API reports
	 * them sorted by option name. An option the question doesn't offer is kept, at the
	 * end, for the response to reject.
	 */
	private static Map<String, Double> choiceProbabilities(DecisionQuestion question, Map<String, Double> reported) {
		Map<String, Double> probabilities = new LinkedHashMap<>();
		if (question instanceof ChoiceQuestion choice) {
			for (String option : choice.getOptionNames()) {
				Double probability = reported.get(option);
				if (probability != null) {
					probabilities.put(option, probability);
				}
			}
		}
		reported.forEach(probabilities::putIfAbsent);
		return probabilities;
	}

	/**
	 * The probabilities by level position, from the ones the API reports by level index.
	 * A level it doesn't report has a probability of 0.
	 */
	private static List<Double> scoreProbabilities(String name, DecisionQuestion question,
			Map<String, Double> reported) {
		if (reported.isEmpty()) {
			return List.of();
		}
		Map<Integer, Double> byLevel = new LinkedHashMap<>();
		reported.forEach((index, probability) -> {
			try {
				byLevel.put(Integer.valueOf(index), probability);
			}
			catch (NumberFormatException ex) {
				throw new IllegalStateException("The answer to question '" + name + "' reports a probability for '"
						+ index + "', which is not a level index", ex);
			}
		});
		int levels = question instanceof ScoreQuestion score ? score.getLevels().size()
				: Collections.max(byLevel.keySet()) + 1;
		List<Double> probabilities = new ArrayList<>(Collections.nCopies(levels, 0.0));
		byLevel.forEach((level, probability) -> {
			Assert.state(level >= 0 && level < levels, () -> "The answer to question '" + name
					+ "' reports a probability for level " + level + " of " + levels);
			probabilities.set(level, probability);
		});
		return probabilities;
	}

	private static Usage usage(com.google.genai.gaos.models.interactions.@Nullable Usage usage) {
		if (usage == null) {
			return new EmptyUsage();
		}
		return new DefaultUsage(usage.totalInputTokens().orElse(null), usage.totalOutputTokens().orElse(null),
				usage.totalTokens().orElse(null), usage);
	}

	/**
	 * Collects the content blocks of an input: text is gathered until a media comes, so
	 * that an input without media ends up as one string.
	 */
	private static final class Blocks {

		private final List<DecisionInputContent> contents = new ArrayList<>();

		private final StringBuilder text = new StringBuilder();

		/**
		 * Adds text on a line of its own.
		 */
		void line(String line) {
			if (!this.contents.isEmpty() || !this.text.isEmpty()) {
				this.text.append('\n');
			}
			this.text.append(line);
		}

		void text(String text) {
			this.text.append(text);
		}

		void media(Media media) {
			flush();
			this.contents.add(GoogleGenAiDecisionMapper.media(media));
		}

		void part(MessagePart part, String where) {
			if (part instanceof TextPart textPart) {
				text(textPart.text());
			}
			else if (part instanceof MediaPart mediaPart) {
				media(mediaPart.media());
			}
			else {
				throw new IllegalArgumentException("Unsupported decision input part " + part.getClass().getSimpleName()
						+ " in " + where + ": the Gemini Decisions API accepts text and media parts");
			}
		}

		private void flush() {
			if (!this.text.isEmpty()) {
				this.contents.add(TextContent.builder().text(this.text.toString()).build());
				this.text.setLength(0);
			}
		}

		Input toInput() {
			if (this.contents.isEmpty()) {
				Assert.isTrue(StringUtils.hasText(this.text), "The decision input has no text and no media to send");
				return Input.of(this.text.toString());
			}
			flush();
			return Input.of(List.copyOf(this.contents));
		}

	}

}
