/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.google.genai.decision;

import java.net.URI;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import com.google.auth.oauth2.AccessToken;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.auth.oauth2.UserCredentials;
import com.google.genai.ApiClient;
import com.google.genai.Client;
import com.google.genai.errors.GenAiIOException;
import com.google.genai.types.HttpOptions;
import com.google.genai.types.HttpRetryOptions;
import io.micrometer.observation.tck.TestObservationRegistry;
import io.micrometer.observation.tck.TestObservationRegistryAssert;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.QueueDispatcher;
import okhttp3.mockwebserver.RecordedRequest;
import okhttp3.mockwebserver.SocketPolicy;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.skyscreamer.jsonassert.JSONAssert;
import org.skyscreamer.jsonassert.JSONCompareMode;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.messages.part.MediaPart;
import org.springframework.ai.chat.messages.part.ReasoningPart;
import org.springframework.ai.chat.messages.part.TextPart;
import org.springframework.ai.content.Media;
import org.springframework.ai.decision.DecisionOptions;
import org.springframework.ai.decision.DecisionPrompt;
import org.springframework.ai.decision.DecisionResponse;
import org.springframework.ai.decision.answer.RefusalAnswer;
import org.springframework.ai.decision.input.DecisionInput;
import org.springframework.ai.decision.observation.DefaultDecisionModelObservationConvention;
import org.springframework.ai.decision.question.ChoiceQuestion;
import org.springframework.ai.decision.question.ScoreQuestion;
import org.springframework.ai.decision.question.YesNoQuestion;
import org.springframework.ai.observation.conventions.AiObservationAttributes;
import org.springframework.ai.observation.conventions.AiOperationType;
import org.springframework.ai.retry.NonTransientAiException;
import org.springframework.ai.retry.TransientAiException;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.util.MimeType;
import org.springframework.util.MimeTypeUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link GoogleGenAiDecisionModel}, against a local server that stands in
 * for the Gemini Decisions API, so that the request the SDK sends and the answers it
 * parses are both covered.
 *
 * @author Christian Tzolov
 */
class GoogleGenAiDecisionModelTests {

	private static final Map<String, YesNoQuestion> DEFECT = Map.of("defect", YesNoQuestion.of("A defect?"));

	private final MockWebServer server = new MockWebServer();

	private final TestObservationRegistry observationRegistry = TestObservationRegistry.create();

	private Client client;

	private GoogleGenAiDecisionModel model;

	@BeforeEach
	void setUp() throws Exception {
		// An unexpected request fails instead of waiting for a response forever.
		((QueueDispatcher) this.server.getDispatcher()).setFailFast(true);
		this.server.start();
		// A single attempt, so that the tests see every response they stub.
		this.model = model(HttpRetryOptions.builder().attempts(1).build());
	}

	private GoogleGenAiDecisionModel model(HttpRetryOptions retryOptions) {
		String baseUrl = this.server.url("/").toString();
		this.client = Client.builder()
			.apiKey("test-key")
			.httpOptions(HttpOptions.builder()
				.baseUrl(baseUrl.substring(0, baseUrl.length() - 1))
				.retryOptions(retryOptions)
				.build())
			.build();
		return GoogleGenAiDecisionModel.builder()
			.connectionDetails(GoogleGenAiDecisionConnectionDetails.builder().client(this.client).build())
			.observationRegistry(this.observationRegistry)
			.build();
	}

	@AfterEach
	void tearDown() throws Exception {
		this.server.shutdown();
	}

	private void stubResponse(String responseJson) {
		stubResponse(200, responseJson);
	}

	private void stubResponse(int status, String responseJson) {
		this.server.enqueue(new MockResponse().setResponseCode(status)
			.setHeader("Content-Type", "application/json")
			.setBody(responseJson));
	}

	private void assertSent(String expectedJson) throws Exception {
		RecordedRequest request = this.server.takeRequest();
		assertThat(request.getMethod()).isEqualTo("POST");
		assertThat(request.getPath()).isEqualTo("/v1beta/decisions");
		assertThat(request.getHeader("x-goog-api-key")).isEqualTo("test-key");
		JSONAssert.assertEquals(expectedJson, request.getBody().readUtf8(), JSONCompareMode.STRICT);
	}

	private static String yesNoResponse(double probability) {
		return """
				{"answers": {"defect": {"type": "noul", "noul": %s, "confidence": 0.9}},
				"usage": {"total_input_tokens": 12, "total_output_tokens": 0, "total_tokens": 12,
				"input_tokens_by_modality": [{"modality": "text", "tokens": 12}]}}""".formatted(probability);
	}

	private static String defectRequest(String inputJson) {
		return """
				{"model": "gemini-decision-1", "input": %s,
				"questions": {"defect": {"type": "noul", "instructions": "A defect?"}}}""".formatted(inputJson);
	}

	@Test
	void sendsTextAndYesNoQuestionWithCriteria() throws Exception {
		stubResponse(yesNoResponse(0.9));

		DecisionResponse response = this.model.call(DecisionPrompt.builder()
			.text("The handle broke off after two days.")
			.question("defect",
					YesNoQuestion.builder()
						.text("Does the customer report a defect?")
						.whenYes("Part of the item does not work")
						.whenNo("The item works")
						.build())
			.build());

		assertSent("""
				{"model": "gemini-decision-1", "input": "The handle broke off after two days.",
				"questions": {"defect": {"type": "noul", "instructions": "Does the customer report a defect?",
				"criteria": {"true_description": "Part of the item does not work",
				"false_description": "The item works"}}}}""");
		assertThat(response.getYesNo("defect").getProbability()).isEqualTo(0.9);
		assertThat(response.getYesNo("defect").isYes()).isTrue();
		assertThat(response.getMetadata().getId()).isNull();
		assertThat(response.getMetadata().getModel()).isEqualTo("gemini-decision-1");
		assertThat(response.getMetadata().getUsage().getPromptTokens()).isEqualTo(12);
		assertThat(response.getMetadata().getUsage().getCompletionTokens()).isZero();
		assertThat(response.getMetadata().getUsage().getTotalTokens()).isEqualTo(12);
	}

	@Test
	void sendsOnlyTheCriterionThatIsSet() throws Exception {
		stubResponse(yesNoResponse(0.2));

		this.model.call("x", Map.of("defect", YesNoQuestion.builder().text("A defect?").whenYes("It broke").build()));

		assertSent("""
				{"model": "gemini-decision-1", "input": "x", "questions": {"defect": {"type": "noul",
				"instructions": "A defect?", "criteria": {"true_description": "It broke"}}}}""");
	}

	@Test
	void sendsChoiceAndScoreQuestions() throws Exception {
		// The API reports the options sorted by name, not as they were declared.
		stubResponse("""
				{"answers": {
				"department": {"type": "choice", "choice": "shipping", "confidence": 0.7,
				"probabilities": {"billing": 0.1, "other": 0.2, "shipping": 0.7}},
				"severity": {"type": "score", "score": 1.6, "confidence": 0.6,
				"legend": {"0": "low", "1": "medium: Needs a reply today", "2": "high"},
				"probabilities": {"1": 0.4, "2": 0.6}}},
				"usage": {"total_input_tokens": 30, "total_output_tokens": 0, "total_tokens": 30}}""");

		DecisionResponse response = this.model.call(DecisionPrompt.builder()
			.text("My parcel is two weeks late!")
			.question("department",
					ChoiceQuestion.builder()
						.text("Which department handles it?")
						.option("shipping", "Delivery and tracking")
						.option("billing")
						.option("other")
						.build())
			.question("severity",
					ScoreQuestion.builder()
						.text("How urgent is it?")
						.level("low")
						.level("medium", "Needs a reply today")
						.level("high")
						.build())
			.build());

		assertSent("""
				{"model": "gemini-decision-1", "input": "My parcel is two weeks late!", "questions": {
				"department": {"type": "choice", "instructions": "Which department handles it?",
				"criteria": {"shipping": "Delivery and tracking", "billing": "", "other": ""}},
				"severity": {"type": "score", "instructions": "How urgent is it?",
				"criteria": ["low", "medium: Needs a reply today", "high"]}}}""");
		assertThat(response.getChoice("department").getValue()).isEqualTo("shipping");
		assertThat(response.getChoice("department").getConfidence()).isEqualTo(0.7);
		assertThat(response.getChoice("department").getProbabilities().keySet()).containsExactly("shipping", "billing",
				"other");
		assertThat(response.getChoice("department").getProbability("other")).isEqualTo(0.2);
		assertThat(response.getScore("severity").getValue()).isEqualTo(1.6);
		assertThat(response.getScore("severity").getProbabilities()).containsExactly(0.0, 0.4, 0.6);
		assertThat(response.getScore("severity").getNearestLevel()).isEqualTo(2);
		assertThat(response.getScore("severity").getConfidence()).isEqualTo(0.6);
		assertThat(response.getAnswers().keySet()).containsExactly("department", "severity");
	}

	@Test
	void sendsQuestionNamesTheApiRejectsUnderGeneratedKeys() throws Exception {
		stubResponse("""
				{"answers": {"q1": {"type": "noul", "noul": 0.3, "confidence": 0.7},
				"q1_": {"type": "noul", "noul": 0.8, "confidence": 0.8},
				"q2": {"type": "noul", "noul": 0.6, "confidence": 0.6},
				"in_stock": {"type": "noul", "noul": 0.1, "confidence": 0.9}}}""");
		String longName = "x".repeat(65);
		Map<String, YesNoQuestion> questions = new LinkedHashMap<>();
		questions.put("q1", YesNoQuestion.of("Urgent?"));
		questions.put("is it spam?", YesNoQuestion.of("Spam?"));
		questions.put(longName, YesNoQuestion.of("Polite?"));
		questions.put("in_stock", YesNoQuestion.of("In stock?"));

		DecisionResponse response = this.model.call("x", questions);

		// The second question would be q1, which the first one already is.
		assertSent("""
				{"model": "gemini-decision-1", "input": "x", "questions": {
				"q1": {"type": "noul", "instructions": "Urgent?"},
				"q1_": {"type": "noul", "instructions": "Spam?"},
				"q2": {"type": "noul", "instructions": "Polite?"},
				"in_stock": {"type": "noul", "instructions": "In stock?"}}}""");
		assertThat(response.getAnswers().keySet()).containsExactly("q1", "is it spam?", longName, "in_stock");
		assertThat(response.getYesNo("q1").getProbability()).isEqualTo(0.3);
		assertThat(response.getYesNo("is it spam?").getProbability()).isEqualTo(0.8);
		assertThat(response.getYesNo(longName).getProbability()).isEqualTo(0.6);
		assertThat(response.getYesNo("in_stock").getProbability()).isEqualTo(0.1);
	}

	@Test
	void sendsContentPartsAsBlocks() throws Exception {
		stubResponse(yesNoResponse(0.9));
		Media photo = new Media(MimeTypeUtils.IMAGE_PNG, new ByteArrayResource(new byte[] { 1, 2, 3 }));
		Media call = new Media(MimeType.valueOf("audio/wav"), URI.create("https://example.com/call.wav"));
		Media invoice = new Media(MimeType.valueOf("application/pdf"), new ByteArrayResource(new byte[] { 4 }));
		Media clip = Media.builder().mimeType(MimeType.valueOf("video/mp4")).data("data:video/mp4;base64,BQY=").build();

		this.model.call(DecisionInput.content(TextPart.of("The photo: "), MediaPart.of(photo),
				TextPart.of("The call, "), TextPart.of("the invoice and the clip:"), MediaPart.of(call),
				MediaPart.of(invoice), MediaPart.of(clip)), DEFECT);

		assertSent(defectRequest("""
				[{"type": "text", "text": "The photo: "},
				{"type": "image", "mime_type": "image/png", "data": "AQID"},
				{"type": "text", "text": "The call, the invoice and the clip:"},
				{"type": "audio", "mime_type": "audio/wav", "uri": "https://example.com/call.wav"},
				{"type": "document", "mime_type": "application/pdf", "data": "BA=="},
				{"type": "video", "mime_type": "video/mp4", "data": "BQY="}]"""));
	}

	@Test
	void sendsFieldsAsLinesWithMediaWhereItAppears() throws Exception {
		stubResponse(yesNoResponse(0.9));
		stubResponse(yesNoResponse(0.9));
		Media photo = new Media(MimeTypeUtils.IMAGE_JPEG, new ByteArrayResource(new byte[] { 1, 2, 3 }));
		Map<String, @Nullable Object> fields = new LinkedHashMap<>();
		fields.put("subject", "Broken handle");
		fields.put("order", Map.of("id", "A-1001"));
		fields.put("refunded", null);
		fields.put("body", TextPart.of("It broke."));

		this.model.call(DecisionInput.fields(fields), DEFECT);

		assertSent(defectRequest("""
				"subject: Broken handle\\norder: {\\"id\\":\\"A-1001\\"}\\nrefunded: null\\nbody: It broke.\""""));

		fields.put("attachment", List.of(TextPart.of("see "), MediaPart.of(photo)));
		fields.put("items", 2);

		this.model.call(DecisionInput.fields(fields), DEFECT);

		assertSent(defectRequest(
				"""
						[{"type": "text", "text": "subject: Broken handle\\norder: {\\"id\\":\\"A-1001\\"}\\nrefunded: null\\nbody: It broke.\\nattachment: see "},
						{"type": "image", "mime_type": "image/jpeg", "data": "AQID"},
						{"type": "text", "text": "\\nitems: 2"}]"""));
	}

	@Test
	void sendsConversationAsLinesWithToolCallsAndResults() throws Exception {
		stubResponse(yesNoResponse(0.8));
		stubResponse(yesNoResponse(0.8));
		var messages = List.of(new UserMessage("When will my order arrive?"), AssistantMessage.builder()
			.content("Let me check.")
			.reasoning(ReasoningPart.of("The user wants the delivery date."))
			.toolCalls(List
				.of(new AssistantMessage.ToolCall("call_1", "function", "get_delivery_date", "{\"order\":\"A-1001\"}")))
			.build(),
				ToolResponseMessage.builder()
					.responses(List.of(new ToolResponseMessage.ToolResponse("call_1", "get_delivery_date", "Friday")))
					.build(),
				new AssistantMessage("Your order will arrive on Friday."));

		this.model.call(DecisionInput.conversation(messages), DEFECT);

		assertSent(defectRequest(
				"""
						"user: When will my order arrive?\\nassistant: Let me check.\\n[calls get_delivery_date {\\"order\\":\\"A-1001\\"}]\\ntool: get_delivery_date: Friday\\nassistant: Your order will arrive on Friday.\""""));

		Media photo = new Media(MimeTypeUtils.IMAGE_PNG, new ByteArrayResource(new byte[] { 1, 2, 3 }));
		var withMedia = List.of(UserMessage.builder().media(photo).text("Is this the right part?").build(),
				new AssistantMessage("Yes."));

		this.model.call(DecisionInput.conversation(withMedia), DEFECT);

		RecordedRequest request = this.server.takeRequest();
		String body = request.getBody().readUtf8();
		assertThat(body).contains("\"type\":\"image\"").contains("user: Is this the right part?");
		assertThat(body).contains("\\nassistant: Yes.");
	}

	@Test
	void rejectsUnsupportedMediaAndEmptyInputs() {
		Media csv = new Media(MimeType.valueOf("text/csv"), new ByteArrayResource(new byte[] { 1 }));
		Media plainDataUrl = Media.builder().mimeType(MimeTypeUtils.IMAGE_PNG).data("data:image/png,abc").build();

		assertThatThrownBy(() -> this.model.call(DecisionInput.content(MediaPart.of(csv)), DEFECT))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("text/csv")
			.hasMessageContaining("images, audio, video and PDF documents");
		assertThatThrownBy(() -> this.model.call(DecisionInput.content(MediaPart.of(plainDataUrl)), DEFECT))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("base64 data URLs");
		assertThatThrownBy(() -> this.model
			.call(DecisionInput.content(ReasoningPart.of("The user wants the delivery date.")), DEFECT))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("ReasoningPart");
		assertThatThrownBy(() -> this.model.call(DecisionInput.conversation(List.of(new UserMessage("  "))), DEFECT))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("no text and no media");
		assertThat(this.server.getRequestCount()).isZero();
	}

	@Test
	void refusesEveryQuestionWhenTheRequestIsBlocked() {
		stubResponse(400,
				"""
						{"error": {"code": "safety", "message": "Request blocked due to safety violations (harmful content)."}}""");

		DecisionResponse response = this.model.call(DecisionPrompt.builder()
			.text("x")
			.question("defect", YesNoQuestion.of("A defect?"))
			.question("department", ChoiceQuestion.of("Which department?", "shipping", "billing"))
			.build());

		assertThat(response.isRefused("defect")).isTrue();
		assertThat(response.isRefused("department")).isTrue();
		assertThat(response.getAnswer("defect", RefusalAnswer.class).getReason())
			.isEqualTo("safety: Request blocked due to safety violations (harmful content).");
		assertThat(response.getMetadata().getModel()).isEqualTo("gemini-decision-1");
		assertThat(response.getMetadata().getUsage().getTotalTokens()).isZero();
		assertThat(this.server.getRequestCount()).isEqualTo(1);
	}

	@Test
	void refusesUnansweredQuestionsWhenThePromptFeedbackReportsABlock() {
		stubResponse("""
				{"prompt_feedback": {"block_reason": "prohibited_content"},
				"usage": {"total_input_tokens": 7, "total_output_tokens": 0, "total_tokens": 7}}""");

		DecisionResponse response = this.model.call("x", DEFECT);

		assertThat(response.getAnswer("defect", RefusalAnswer.class).getReason()).isEqualTo("prohibited_content");
		assertThat(response.getMetadata().getUsage().getPromptTokens()).isEqualTo(7);
	}

	@Test
	void throwsTheApiErrorOfAnInvalidRequestWithoutRetrying() {
		stubResponse(400, """
				{"error": {"code": "invalid_argument", "message": "questions: at most 1000 entries"}}""");

		assertThatThrownBy(() -> this.model.call("x", DEFECT)).isInstanceOf(NonTransientAiException.class)
			.hasMessageContaining("400")
			.hasMessageContaining("questions: at most 1000 entries");
		assertThat(this.server.getRequestCount()).isEqualTo(1);
	}

	@Test
	void doesNotTakeAnErrorWithoutABlockCodeForABlock() {
		stubResponse(400, "not json");
		stubResponse(400, """
				{"error": {"code": 400, "message": "safety", "status": "INVALID_ARGUMENT"}}""");
		stubResponse(403, """
				{"error": {"code": "safety", "message": "API key not valid"}}""");

		for (int i = 0; i < 3; i++) {
			assertThatThrownBy(() -> this.model.call("x", DEFECT)).isInstanceOf(NonTransientAiException.class);
		}
	}

	@Test
	void leavesRetriesToTheSdkClient() {
		stubResponse(503, """
				{"error": {"code": "unavailable", "message": "The model is overloaded"}}""");
		stubResponse(429, """
				{"error": {"code": "resource_exhausted", "message": "Quota exceeded"}}""");
		stubResponse(yesNoResponse(0.9));
		GoogleGenAiDecisionModel retrying = model(
				HttpRetryOptions.builder().attempts(3).initialDelay(0.001).maxDelay(0.001).jitter(0.0).build());

		DecisionResponse response = retrying.call("x", DEFECT);

		assertThat(response.getYesNo("defect").isYes()).isTrue();
		assertThat(this.server.getRequestCount()).isEqualTo(3);
	}

	@Test
	void throwsTransientErrorsAsSuch() {
		stubResponse(500, """
				{"error": {"code": "internal", "message": "Internal error"}}""");
		stubResponse(429, """
				{"error": {"code": "resource_exhausted", "message": "Quota exceeded"}}""");

		assertThatThrownBy(() -> this.model.call("x", DEFECT)).isInstanceOf(TransientAiException.class)
			.hasMessageContaining("500")
			.hasMessageContaining("Internal error");
		assertThatThrownBy(() -> this.model.call("x", DEFECT)).isInstanceOf(TransientAiException.class)
			.hasMessageContaining("Quota exceeded");
		assertThat(this.server.getRequestCount()).isEqualTo(2);
	}

	@Test
	void requestsTheApiVersionOfTheConnectionDetails() throws Exception {
		stubResponse(yesNoResponse(0.9));
		GoogleGenAiDecisionModel other = this.model.mutate()
			.connectionDetails(
					GoogleGenAiDecisionConnectionDetails.builder().client(this.client).apiVersion("v1alpha").build())
			.build();

		other.call("x", DEFECT);

		assertThat(this.server.takeRequest().getPath()).isEqualTo("/v1alpha/decisions");
		assertThat(GoogleGenAiDecisionConnectionDetails.builder()
			.client(this.client)
			.apiVersion(" ")
			.build()
			.getApiVersion()).isEqualTo(GoogleGenAiDecisionConnectionDetails.DEFAULT_API_VERSION);
	}

	@Test
	void promptOptionsOverrideTheModel() throws Exception {
		stubResponse(yesNoResponse(0.9));

		DecisionResponse response = this.model.call(DecisionPrompt.builder()
			.text("x")
			.questions(DEFECT)
			.options(DecisionOptions.builder().model("gemini-decision-2").build())
			.build());

		assertSent(defectRequest("\"x\"").replace("gemini-decision-1", "gemini-decision-2"));
		assertThat(response.getMetadata().getModel()).isEqualTo("gemini-decision-2");
	}

	@Test
	void throwsARequestWithoutAnAnswerAsTransient() {
		// More than one, since the HTTP client tries a failed connection again.
		for (int i = 0; i < 3; i++) {
			this.server.enqueue(new MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START));
		}

		assertThatThrownBy(() -> this.model.call("x", DEFECT)).isInstanceOf(TransientAiException.class)
			.hasMessageContaining("The request to the Gemini Decisions API failed");
	}

	@Test
	void throwsAnAttemptThatTimesOutAsTransient() {
		this.server.enqueue(new MockResponse().setHeadersDelay(5, TimeUnit.SECONDS)
			.setHeader("Content-Type", "application/json")
			.setBody(yesNoResponse(0.9)));
		String baseUrl = this.server.url("/").toString();
		Client impatientClient = Client.builder()
			.apiKey("test-key")
			.httpOptions(HttpOptions.builder()
				.baseUrl(baseUrl.substring(0, baseUrl.length() - 1))
				.timeout(200)
				.retryOptions(HttpRetryOptions.builder().attempts(3).build())
				.build())
			.build();
		GoogleGenAiDecisionModel impatient = this.model.mutate()
			.connectionDetails(GoogleGenAiDecisionConnectionDetails.builder().client(impatientClient).build())
			.build();

		assertThatThrownBy(() -> impatient.call("x", DEFECT)).isInstanceOf(TransientAiException.class)
			.hasMessageContaining("The request to the Gemini Decisions API failed");
		// An attempt that timed out is not tried again.
		assertThat(this.server.getRequestCount()).isEqualTo(1);
	}

	@Test
	void builderAppliesDefaultsAndMutateKeepsThem() {
		assertThat(this.model.getOptions().getModel()).isEqualTo(GoogleGenAiDecisionOptions.DEFAULT_MODEL);
		assertThat(this.model.mutate()
			.options(GoogleGenAiDecisionOptions.builder().model(" ").build())
			.build()
			.getOptions()
			.getModel()).isEqualTo(GoogleGenAiDecisionOptions.DEFAULT_MODEL);
		GoogleGenAiDecisionModel other = this.model.mutate()
			.options(GoogleGenAiDecisionOptions.builder().model("gemini-decision-2").build())
			.build();
		assertThat(other.getOptions().getModel()).isEqualTo("gemini-decision-2");
		assertThat(other.mutate().build().getOptions()).isEqualTo(other.getOptions());
		assertThat(other.getOptions().mutate().build()).isEqualTo(other.getOptions());
		assertThat(other.getOptions()).hasToString("GoogleGenAiDecisionOptions{model='gemini-decision-2'}");
		assertThatThrownBy(() -> GoogleGenAiDecisionModel.builder().build()).isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("connectionDetails");
		assertThatThrownBy(() -> this.model.call(DecisionPrompt.builder()
			.text("x")
			.questions(DEFECT)
			.options(DecisionOptions.builder().model(" ").build())
			.build())).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("model");
	}

	@Test
	void failsOnAnswersThatDoNotMatchTheQuestions() {
		stubResponse("""
				{"answers": {}}""");
		stubResponse("""
				{"answers": {"defect": {"type": "noul", "noul": 0.9, "confidence": 0.9},
				"other": {"type": "noul", "noul": 0.1, "confidence": 0.9}}}""");
		stubResponse("""
				{"answers": {"defect": {"type": "ranking", "order": [1, 2]}}}""");
		stubResponse("""
				{"answers": {"defect": {"type": "choice", "choice": "yes", "confidence": 1.0,
				"probabilities": {"yes": 1.0}}}}""");
		// The SDK itself rejects an answer without its required numbers.
		stubResponse("""
				{"answers": {"defect": {"type": "noul"}}}""");

		assertThatThrownBy(() -> this.model.call("x", DEFECT)).isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("missing answer for question 'defect'");
		assertThatThrownBy(() -> this.model.call("x", DEFECT)).isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("'other', which is not a question of the request");
		assertThatThrownBy(() -> this.model.call("x", DEFECT)).isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("Unsupported answer")
			.hasMessageContaining("'defect'");
		assertThatThrownBy(() -> this.model.call("x", DEFECT)).isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("YesNoAnswer was expected");
		assertThatThrownBy(() -> this.model.call("x", DEFECT)).isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("cannot be read");
	}

	@Test
	void failsOnScoreProbabilitiesOutsideTheLevels() {
		stubResponse("""
				{"answers": {"severity": {"type": "score", "score": 1.0, "confidence": 0.5,
				"probabilities": {"0": 0.5, "5": 0.5}}}}""");
		stubResponse("""
				{"answers": {"severity": {"type": "score", "score": 1.0, "confidence": 1.0,
				"probabilities": {"low": 1.0}}}}""");
		stubResponse("""
				{"answers": {"severity": {"type": "score", "score": 1.0, "confidence": 1.0}}}""");
		Map<String, ScoreQuestion> severity = Map.of("severity", ScoreQuestion.of("How urgent?", "low", "high"));

		assertThatThrownBy(() -> this.model.call("x", severity)).isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("level 5 of 2");
		assertThatThrownBy(() -> this.model.call("x", severity)).isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("'low', which is not a level index");
		assertThat(this.model.call("x", severity).getScore("severity").getProbabilities()).isEmpty();
	}

	@Test
	void recordsObservationWithProviderAndModel() {
		stubResponse(yesNoResponse(0.9));

		this.model.call("x", DEFECT);

		TestObservationRegistryAssert.assertThat(this.observationRegistry)
			.hasObservationWithNameEqualTo(DefaultDecisionModelObservationConvention.DEFAULT_NAME)
			.that()
			.hasLowCardinalityKeyValue(AiObservationAttributes.AI_OPERATION_TYPE.value(),
					AiOperationType.DECISION.value())
			.hasLowCardinalityKeyValue(AiObservationAttributes.AI_PROVIDER.value(), "google_genai")
			.hasLowCardinalityKeyValue(AiObservationAttributes.REQUEST_MODEL.value(), "gemini-decision-1")
			.hasLowCardinalityKeyValue(AiObservationAttributes.RESPONSE_MODEL.value(), "gemini-decision-1");
	}

	@Test
	void connectionDetailsRequireAnApiKeyOrProjectId() {
		Client vertexClient = mock(Client.class);
		given(vertexClient.vertexAI()).willReturn(true);

		assertThatThrownBy(() -> GoogleGenAiDecisionConnectionDetails.builder().build())
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("API key");
		assertThat(GoogleGenAiDecisionConnectionDetails.builder().client(vertexClient).build().getGenAiClient())
			.isSameAs(vertexClient);
		assertThat(
				GoogleGenAiDecisionConnectionDetails.builder().apiKey("test-key").build().getGenAiClient().vertexAI())
			.isFalse();
	}

	@Test
	void connectionDetailsBuildVertexAiClientWithCredentials() {
		GoogleCredentials credentials = GoogleCredentials.create(new AccessToken("test-token", null));
		Client client = GoogleGenAiDecisionConnectionDetails.builder()
			.projectId("test-project")
			.credentials(credentials)
			.apiVersion("v1beta1")
			.timeout(Duration.ofSeconds(30))
			.build()
			.getGenAiClient();
		ApiClient apiClient = (ApiClient) ReflectionTestUtils.getField(client, "apiClient");

		assertThat(client.vertexAI()).isTrue();
		assertThat(apiClient).isNotNull();
		assertThat(apiClient.project()).isEqualTo("test-project");
		assertThat(apiClient.location()).isEqualTo("global");
		assertThat(apiClient.credentials()).isSameAs(credentials);
		assertThat(apiClient.httpOptions().apiVersion()).contains("v1beta1");
		assertThat(timeout(client)).contains(30_000);
	}

	@Test
	void connectionDetailsUseTheGivenVertexAiLocation() {
		Client client = GoogleGenAiDecisionConnectionDetails.builder()
			.projectId("test-project")
			.location("eu")
			.credentials(GoogleCredentials.create(new AccessToken("test-token", null)))
			.build()
			.getGenAiClient();
		ApiClient apiClient = (ApiClient) ReflectionTestUtils.getField(client, "apiClient");

		assertThat(apiClient).isNotNull();
		assertThat(apiClient.location()).isEqualTo("eu");
		assertThat(apiClient.httpOptions().baseUrl()).contains("https://aiplatform.eu.rep.googleapis.com");
	}

	@Test
	void connectionDetailsScopeTheCredentialsThatNeedIt() {
		GoogleCredentials unscoped = mock(GoogleCredentials.class);
		GoogleCredentials scoped = GoogleCredentials.create(new AccessToken("test-token", null));
		given(unscoped.createScopedRequired()).willReturn(true);
		given(unscoped.createScoped("https://www.googleapis.com/auth/cloud-platform")).willReturn(scoped);

		Client client = GoogleGenAiDecisionConnectionDetails.builder()
			.projectId("test-project")
			.credentials(unscoped)
			.build()
			.getGenAiClient();
		ApiClient apiClient = (ApiClient) ReflectionTestUtils.getField(client, "apiClient");

		assertThat(apiClient).isNotNull();
		assertThat(apiClient.credentials()).isSameAs(scoped);
	}

	@Test
	void apiKeyTakesPrecedenceOverVertexAiSettings() {
		Client client = GoogleGenAiDecisionConnectionDetails.builder()
			.apiKey("test-key")
			.projectId("test-project")
			.credentials(GoogleCredentials.create(new AccessToken("test-token", null)))
			.build()
			.getGenAiClient();

		assertThat(client.vertexAI()).isFalse();
	}

	@Test
	void vertexAiDecisionUsesLocationAndCredentials() throws Exception {
		stubResponse(yesNoResponse(0.9));
		String baseUrl = this.server.url("/").toString();
		Client vertexClient = Client.builder()
			.project("test-project")
			.location("eu")
			.credentials(GoogleCredentials.create(new AccessToken("test-token", null)))
			.vertexAI(true)
			.httpOptions(HttpOptions.builder().baseUrl(baseUrl).apiVersion("v1beta1").build())
			.build();
		GoogleGenAiDecisionModel vertexModel = this.model.mutate()
			.connectionDetails(GoogleGenAiDecisionConnectionDetails.builder()
				.client(vertexClient)
				.apiVersion("ignored-for-custom-vertex-client")
				.build())
			.options(GoogleGenAiDecisionOptions.builder().model("gemini-decision-2").build())
			.build();

		vertexModel.call("x", DEFECT);

		RecordedRequest request = this.server.takeRequest();
		assertThat(request.getPath()).isEqualTo("/v1beta1/projects/test-project/locations/eu/decisions");
		assertThat(request.getHeader("Authorization")).isEqualTo("Bearer test-token");
	}

	@Test
	void throwsACredentialsRefreshThatMaySucceedLaterAsTransient() {
		GoogleGenAiDecisionModel vertexModel = vertexModelWithExpiredCredentials();

		stubResponse(503, "{\"error\": \"temporarily_unavailable\"}");
		assertThatThrownBy(() -> vertexModel.call("x", DEFECT)).isInstanceOf(TransientAiException.class)
			.hasMessageContaining("Failed to refresh credentials")
			.hasCauseInstanceOf(GenAiIOException.class);

		this.server.enqueue(new MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST));
		assertThatThrownBy(() -> vertexModel.call("x", DEFECT)).isInstanceOf(TransientAiException.class)
			.hasMessageContaining("Failed to refresh credentials")
			.hasCauseInstanceOf(GenAiIOException.class);
	}

	@Test
	void throwsARejectedCredentialsRefreshAsNonTransient() {
		GoogleGenAiDecisionModel vertexModel = vertexModelWithExpiredCredentials();
		stubResponse(400, "{\"error\": \"invalid_grant\"}");

		assertThatThrownBy(() -> vertexModel.call("x", DEFECT)).isInstanceOf(NonTransientAiException.class)
			.hasMessageContaining("Failed to refresh credentials")
			.hasCauseInstanceOf(GenAiIOException.class);
	}

	/**
	 * A model whose credentials have no access token yet, so that its first request goes
	 * to the token endpoint, which the local server stands in for too.
	 */
	private GoogleGenAiDecisionModel vertexModelWithExpiredCredentials() {
		Client vertexClient = Client.builder()
			.project("test-project")
			.location("eu")
			.credentials(UserCredentials.newBuilder()
				.setClientId("test-client-id")
				.setClientSecret("test-client-secret")
				.setRefreshToken("test-refresh-token")
				.setTokenServerUri(this.server.url("/token").uri())
				.build())
			.vertexAI(true)
			.httpOptions(HttpOptions.builder()
				.baseUrl(this.server.url("/").toString())
				.retryOptions(HttpRetryOptions.builder().attempts(1).build())
				.build())
			.build();
		return this.model.mutate()
			.connectionDetails(GoogleGenAiDecisionConnectionDetails.builder().client(vertexClient).build())
			.build();
	}

	@Test
	void connectionDetailsGiveTheClientTheyBuildATimeout() {
		Client client = GoogleGenAiDecisionConnectionDetails.builder().apiKey("test-key").build().getGenAiClient();
		Client patient = GoogleGenAiDecisionConnectionDetails.builder()
			.apiKey("test-key")
			.timeout(Duration.ofMinutes(5))
			.build()
			.getGenAiClient();

		assertThat(timeout(client)).contains(120_000);
		assertThat(timeout(patient)).contains(300_000);
		assertThatThrownBy(
				() -> GoogleGenAiDecisionConnectionDetails.builder().apiKey("test-key").timeout(Duration.ZERO).build())
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("timeout");
	}

	private static Optional<Integer> timeout(Client client) {
		ApiClient apiClient = (ApiClient) ReflectionTestUtils.getField(client, "apiClient");
		assertThat(apiClient).isNotNull();
		return apiClient.httpOptions().timeout();
	}

}
