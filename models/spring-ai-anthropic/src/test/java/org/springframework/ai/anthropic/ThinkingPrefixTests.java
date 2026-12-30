/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.anthropic;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.anthropic.core.JsonValue;
import com.anthropic.models.messages.CacheControlEphemeral;
import com.anthropic.models.messages.ContentBlockParam;
import com.anthropic.models.messages.ImageBlockParam;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.MessageParam;
import com.anthropic.models.messages.RedactedThinkingBlockParam;
import com.anthropic.models.messages.TextBlockParam;
import com.anthropic.models.messages.ThinkingBlockParam;
import com.anthropic.models.messages.ThinkingConfigAdaptive;
import com.anthropic.models.messages.Tool;
import com.anthropic.models.messages.UrlImageSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.part.OpaquePayload;
import org.springframework.ai.chat.messages.part.ReasoningPart;
import org.springframework.ai.chat.messages.part.TextPart;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link ThinkingPrefix}.
 *
 * @author Christian Tzolov
 */
class ThinkingPrefixTests {

	private static final String MODEL = "claude-sonnet-5-6";

	/** The replies so far, for their fingerprints. */
	private final List<Message> history = new ArrayList<>();

	private final MessageParam q1 = MessageParam.ofUser("q1");

	private final MessageParam q2 = MessageParam.ofUser("q2");

	private final MessageParam q3 = MessageParam.ofUser("q3");

	private final MessageParam q4 = MessageParam.ofUser("q4");

	@Test
	void unchangedPrefixKeepsAllThinking() {
		conversation();
		MessageCreateParams request = request("sys", this.q1, a("s1"), this.q2, a("s2"), this.q3, a("s3"), this.q4);

		assertThat(ThinkingPrefix.withoutChanged(request, this.history)).isSameAs(request);
	}

	@Test
	void changedSystemPromptLeavesOutAllThinking() {
		conversation();

		assertThat(sent(request("other", this.q1, a("s1"), this.q2, a("s2"), this.q3, a("s3"), this.q4))).isEmpty();
	}

	@Test
	void changedMessageLeavesOutTheThinkingAfterIt() {
		conversation();

		assertThat(sent(request("sys", this.q1, a("s1"), MessageParam.ofUser("q2 + context"), a("s2"), this.q3, a("s3"),
				this.q4)))
			.containsExactly("s1");
	}

	@Test
	void droppedFirstTurnLeavesOutAllThinking() {
		conversation();

		assertThat(sent(request("sys", this.q2, a("s2"), this.q3, a("s3"), this.q4))).isEmpty();
	}

	@Test
	void changedToolLeavesOutAllThinking() {
		MessageCreateParams first = request("sys", this.q1).toBuilder().addTool(tool("old", null)).build();
		reply("s1", first);

		assertThat(sent(first.toBuilder().messages(List.of(this.q1, a("s1"), this.q2)).build())).containsExactly("s1");
		assertThat(sent(request("sys", this.q1, a("s1"), this.q2).toBuilder().addTool(tool("new", null)).build()))
			.isEmpty();
	}

	@Test
	void toolOrderDoesNotCount() {
		Tool a = tool("a", null);
		Tool b = tool("b", null);
		reply("s1", request("sys", this.q1).toBuilder().addTool(a).addTool(b).build());

		assertThat(sent(request("sys", this.q1, a("s1"), this.q2).toBuilder().addTool(b).addTool(a).build()))
			.containsExactly("s1");
	}

	@Test
	void oldestThinkingMayBeMissing() {
		conversation();

		assertThat(sent(request("sys", this.q1, a(null), this.q2, a("s2"), this.q3, a("s3"), this.q4)))
			.containsExactly("s2", "s3");
	}

	@Test
	void thinkingMissingInBetweenLeavesOutTheNext() {
		conversation();

		assertThat(sent(request("sys", this.q1, a("s1"), this.q2, a(null), this.q3, a("s3"), this.q4)))
			.containsExactly("s1");
	}

	@Test
	void conversationGoesOnAfterThinkingWasLeftOut() {
		conversation();
		// The system prompt changes once: the reply is produced without the old thinking
		MessageCreateParams changed = request("new", this.q1, a("s1"), this.q2);
		reply("s4", ThinkingPrefix.withoutChanged(changed, this.history));

		assertThat(sent(request("new", this.q1, a("s1"), this.q2, a("s4"), this.q3))).containsExactly("s4");
	}

	@Test
	void restoredSystemPromptKeepsOnlyTheThinkingThatWasProducedWithIt() {
		reply("s1", request("sys", this.q1));
		reply("s2", ThinkingPrefix.withoutChanged(request("other", this.q1, a("s1"), this.q2), this.history));

		assertThat(sent(request("sys", this.q1, a("s1"), this.q2, a("s2"), this.q3))).containsExactly("s1");
	}

	@Test
	void cacheMarkersAndTextFormDoNotCount() {
		reply("s1", request("sys", this.q1).toBuilder().addTool(tool("t", null)).build());
		CacheControlEphemeral cache = CacheControlEphemeral.builder().build();
		MessageParam cachedQ1 = MessageParam.ofUserOfContentBlockParams(
				List.of(ContentBlockParam.ofText(TextBlockParam.builder().text("q1").cacheControl(cache).build())));
		MessageCreateParams request = request("sys", cachedQ1, a("s1"), this.q2).toBuilder()
			.systemOfTextBlockParams(List.of(TextBlockParam.builder().text("sys").cacheControl(cache).build()))
			.addTool(tool("t", cache))
			.build();

		assertThat(sent(request)).containsExactly("s1");
	}

	@Test
	void thinkingWithoutFingerprintIsSent() {
		assertThat(sent(request("sys", this.q1, a("old"), this.q2))).containsExactly("old");
		reply("s1", request("sys", this.q1, a("old"), this.q2));
		assertThat(sent(request("sys", this.q1, a("old"), this.q2, a("s1"), this.q3))).containsExactly("old", "s1");
	}

	@Test
	void redactedThinkingIsLeftOutToo() {
		reply("r1", request("sys", this.q1));
		MessageParam redacted = MessageParam.ofAssistantOfContentBlockParams(
				List.of(ContentBlockParam.ofRedactedThinking(RedactedThinkingBlockParam.builder().data("r1").build()),
						ContentBlockParam.ofText(TextBlockParam.builder().text("answer").build())));

		assertThat(sent(request("sys", this.q1, redacted, this.q2))).containsExactly("r1");
		assertThat(sent(request("other", this.q1, redacted, this.q2))).isEmpty();
	}

	@Test
	void messageThatHoldsOnlyThinkingIsLeftOut() {
		reply("s1", request("sys", this.q1));
		MessageParam onlyThinking = MessageParam.ofAssistantOfContentBlockParams(List.of(thinking("s1")));

		MessageCreateParams request = ThinkingPrefix.withoutChanged(request("other", this.q1, onlyThinking, this.q2),
				this.history);
		assertThat(request.messages()).containsExactly(this.q1, this.q2);
	}

	@Test
	void changeInsideAReplyLeavesOutTheThinkingAfterIt() {
		ThinkingPrefix.Reply reply = thinkingReply(request("sys", this.q1));
		thinking(reply, "s1");
		reply.add(TextPart.of("first"));
		thinking(reply, "s2");

		assertThat(sent(request("sys", this.q1, assistant(thinking("s1"), text("first"), thinking("s2"), text("end")),
				this.q2)))
			.containsExactly("s1", "s2");
		assertThat(sent(request("sys", this.q1, assistant(thinking("s1"), text("edited"), thinking("s2"), text("end")),
				this.q2)))
			.containsExactly("s1");
		assertThat(sent(request("sys", this.q1, assistant(thinking("s1"), thinking("s2"), text("end")), this.q2)))
			.containsExactly("s1");
		assertThat(sent(request("sys", this.q1, assistant(text("first"), thinking("s2"), text("end")), this.q2)))
			.containsExactly("s2");
	}

	@Test
	void thinkingAfterAPartThatIsNotSentBackIsLeftOut() {
		ThinkingPrefix.Reply reply = thinkingReply(request("sys", this.q1));
		thinking(reply, "s1");
		reply.addChanged();
		thinking(reply, "s2");
		MessageParam sentBack = assistant(thinking("s1"), text("cited"), thinking("s2"), text("end"));
		MessageCreateParams next = request("sys", this.q1, sentBack, this.q2);

		assertThat(sent(next)).containsExactly("s1");

		// The conversation goes on from what was sent
		reply("s3", ThinkingPrefix.withoutChanged(next, this.history));
		assertThat(sent(request("sys", this.q1, sentBack, this.q2, a("s3"), this.q3))).containsExactly("s1", "s3");
	}

	@Test
	void adjacentThinkingIsSentTogetherOrNotAtAll() {
		ThinkingPrefix.Reply reply = thinkingReply(request("sys", this.q1));
		thinking(reply, "s1");
		thinking(reply, "s2");

		assertThat(sent(request("sys", this.q1, assistant(thinking("s1"), thinking("s2"), text("end")), this.q2)))
			.containsExactly("s1", "s2");
		assertThat(sent(request("sys", this.q1, assistant(thinking("s2"), text("end")), this.q2))).isEmpty();
	}

	@Test
	void queryOfAFileUrlDoesNotCount() {
		reply("s1", request("sys", image("https://files.example/a.png?signature=1")));

		assertThat(sent(request("sys", image("https://files.example/a.png?signature=2"), a("s1"), this.q2)))
			.containsExactly("s1");
		assertThat(sent(request("sys", image("https://files.example/b.png?signature=1"), a("s1"), this.q2))).isEmpty();
	}

	@Test
	void callerThatSetsBlockBindingDecides() {
		conversation();
		MessageCreateParams request = request("other", this.q1, a("s1"), this.q2).toBuilder()
			.thinking(ThinkingConfigAdaptive.builder()
				.putAdditionalProperty("block_binding",
						JsonValue.from(Map.of("prefix_mismatch_behavior", "drop_block")))
				.build())
			.build();

		assertThat(ThinkingPrefix.withoutChanged(request, this.history)).isSameAs(request);
	}

	@ParameterizedTest
	@ValueSource(strings = { "claude-3-7-sonnet-20250219", "claude-sonnet-4-20250514", "claude-sonnet-4-6",
			"claude-opus-4-8", "claude-haiku-4-5", "claude-haiku-4-5-20251001", "claude-opus-5", "claude-sonnet-5",
			"claude-fable-5", "claude-mythos-preview", "anthropic/claude-sonnet-4-6", "anthropic/claude-sonnet-4.6",
			"us.anthropic.claude-sonnet-4-5-20250929-v1:0", "anthropic.claude-opus-5-v1:0",
			"anthropic/claude-4.5-sonnet", "claude-4-sonnet-20250514", "claude-sonnet-4:thinking",
			"databricks-claude-sonnet-4-5", "claude-sonnet-5@default", "claude-sonnet-5:thinking" })
	void modelsWithoutTheCheckAreLeftAlone(String model) {
		assertThat(ThinkingPrefix.isCheckedBy(model)).isFalse();
		assertThat(thinkingReply(request("sys", this.q1).toBuilder().model(model).build()).addThinking("s1")).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "claude-sonnet-5-6", "claude-opus-5-6", "claude-opus-5-5", "claude-haiku-5-5",
			"claude-fable-5-1", "claude-fable-5-2", "claude-mythos-5-1", "claude-opus-6", "anthropic/claude-sonnet-5-6",
			"anthropic/claude-sonnet-5.6", "anthropic.claude-opus-5-5-v1:0", "claude-sonnet-5-6@default",
			"claude-sonnet-5-6:thinking", "databricks-claude-sonnet-5-5", "my-deployment" })
	void newerAndUnknownModelsAreChecked(String model) {
		assertThat(ThinkingPrefix.isCheckedBy(model)).isTrue();
	}

	/** Three turns with thinking s1, s2 and s3. */
	private void conversation() {
		reply("s1", request("sys", this.q1));
		reply("s2", request("sys", this.q1, a("s1"), this.q2));
		reply("s3", request("sys", this.q1, a("s1"), this.q2, a("s2"), this.q3));
	}

	private void reply(String signature, MessageCreateParams request) {
		this.history.add(AssistantMessage.builder()
			.part(new ReasoningPart("", null, new OpaquePayload("anthropic", "signature", signature),
					thinkingReply(request).addThinking(signature)))
			.build());
	}

	/** Adds a thinking block of a reply that holds more than one. */
	private void thinking(ThinkingPrefix.Reply reply, String signature) {
		this.history.add(AssistantMessage.builder()
			.part(new ReasoningPart("", null, new OpaquePayload("anthropic", "signature", signature),
					reply.addThinking(signature)))
			.build());
	}

	/** A reply that holds only texts and thinking. */
	private static ThinkingPrefix.Reply thinkingReply(MessageCreateParams request) {
		return new ThinkingPrefix.Reply(request, part -> List.of(text(((TextPart) part).text())));
	}

	private static MessageParam assistant(ContentBlockParam... blocks) {
		return MessageParam.ofAssistantOfContentBlockParams(List.of(blocks));
	}

	private static ContentBlockParam text(String text) {
		return ContentBlockParam.ofText(TextBlockParam.builder().text(text).build());
	}

	private static MessageParam image(String url) {
		return MessageParam.ofUserOfContentBlockParams(List.of(ContentBlockParam
			.ofImage(ImageBlockParam.builder().source(UrlImageSource.builder().url(url).build()).build())));
	}

	/** The thinking that is sent for a request. */
	private List<String> sent(MessageCreateParams request) {
		return ThinkingPrefix.withoutChanged(request, this.history)
			.messages()
			.stream()
			.filter(message -> message.content().isContentBlockParams())
			.flatMap(message -> message.content().asContentBlockParams().stream())
			.filter(block -> block.isThinking() || block.isRedactedThinking())
			.map(block -> block.isThinking() ? block.asThinking().signature() : block.asRedactedThinking().data())
			.toList();
	}

	private static MessageCreateParams request(String system, MessageParam... messages) {
		return MessageCreateParams.builder()
			.model(MODEL)
			.maxTokens(100)
			.system(system)
			.messages(List.of(messages))
			.build();
	}

	/** A reply, with thinking unless the signature is {@code null}. */
	private static MessageParam a(String signature) {
		ContentBlockParam text = ContentBlockParam.ofText(TextBlockParam.builder().text("answer").build());
		return MessageParam
			.ofAssistantOfContentBlockParams((signature != null) ? List.of(thinking(signature), text) : List.of(text));
	}

	private static ContentBlockParam thinking(String signature) {
		return ContentBlockParam.ofThinking(ThinkingBlockParam.builder().thinking("").signature(signature).build());
	}

	private static Tool tool(String description, CacheControlEphemeral cache) {
		Tool.Builder tool = Tool.builder()
			.name("tool")
			.description(description)
			.inputSchema(Tool.InputSchema.builder().build());
		return (cache != null) ? tool.cacheControl(cache).build() : tool.build();
	}

}
