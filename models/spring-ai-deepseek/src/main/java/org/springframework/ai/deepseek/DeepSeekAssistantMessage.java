/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.deepseek;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.content.Media;

/**
 * DeepSeek-specific {@link AssistantMessage} that extends the standard assistant message
 * with DeepSeek reasoning model capabilities.
 * <p>
 * In addition to the regular assistant content, DeepSeek reasoning models (such as
 * {@code deepseek-reasoner}) may emit a {@link #getReasoningContent() reasoning content}
 * that exposes the model's chain-of-thought, and a {@link #getPrefix() prefix} flag that
 * indicates whether the provided content should be treated as a completion prefix.
 *
 * @author Mark Pollack
 * @author Soby Chacko
 * @author Sun Yuhan
 * @author guan xu
 */
public class DeepSeekAssistantMessage extends AssistantMessage {

	private @Nullable Boolean prefix;

	private @Nullable String reasoningContent;

	protected DeepSeekAssistantMessage(@Nullable String content, @Nullable String reasoningContent,
			@Nullable Boolean prefix, Map<String, Object> properties, List<ToolCall> toolCalls, List<Media> media) {
		super(content, properties, toolCalls, media);
		this.reasoningContent = reasoningContent;
		this.prefix = prefix;
	}

	@Deprecated(forRemoval = true, since = "2.0.0")
	public static DeepSeekAssistantMessage prefixAssistantMessage(@Nullable String content) {
		return prefixAssistantMessage(content, null);
	}

	@Deprecated(forRemoval = true, since = "2.0.0")
	public static DeepSeekAssistantMessage prefixAssistantMessage(@Nullable String content,
			@Nullable String reasoningContent) {
		return new Builder().content(content).prefix(true).reasoningContent(reasoningContent).build();
	}

	public @Nullable Boolean getPrefix() {
		return this.prefix;
	}

	public void setPrefix(Boolean prefix) {
		this.prefix = prefix;
	}

	public @Nullable String getReasoningContent() {
		return this.reasoningContent;
	}

	public void setReasoningContent(@Nullable String reasoningContent) {
		this.reasoningContent = reasoningContent;
	}

	@Override
	public Builder mutate() {
		return builder().content(getText())
			.properties(getMetadata())
			.toolCalls(getToolCalls())
			.media(getMedia())
			.reasoningContent(getReasoningContent())
			.prefix(getPrefix());
	}

	@Override
	public boolean equals(@Nullable Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof DeepSeekAssistantMessage that)) {
			return false;
		}
		if (!super.equals(o)) {
			return false;
		}
		return Objects.equals(this.reasoningContent, that.reasoningContent) && Objects.equals(this.prefix, that.prefix);
	}

	@Override
	public int hashCode() {
		return Objects.hash(super.hashCode(), this.prefix, this.reasoningContent);
	}

	@Override
	public String toString() {
		return "DeepSeekAssistantMessage [messageType=" + this.messageType + ", toolCalls=" + super.getToolCalls()
				+ ", textContent=" + this.textContent + ", reasoningContent=" + this.reasoningContent + ", prefix="
				+ this.prefix + ", metadata=" + this.metadata + "]";
	}

	public static Builder builder() {
		return new Builder();
	}

	// public Builder class exposed to users. Avoids having to deal with noisy generic
	// parameters.
	public static class Builder extends AbstractBuilder<Builder> {

	}

	public static class AbstractBuilder<B extends AbstractBuilder<B>> extends AssistantMessage.Builder<B> {

		protected @Nullable Boolean prefix;

		protected @Nullable String reasoningContent;

		public B prefix(@Nullable Boolean prefix) {
			this.prefix = prefix;
			return self();
		}

		public B reasoningContent(@Nullable String reasoningContent) {
			this.reasoningContent = reasoningContent;
			return self();
		}

		@Override
		public DeepSeekAssistantMessage build() {
			return new DeepSeekAssistantMessage(this.content, this.reasoningContent, this.prefix, this.properties,
					this.toolCalls, this.media);
		}

	}

}
