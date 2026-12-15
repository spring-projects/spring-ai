/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.messages;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.content.Media;
import org.springframework.ai.content.MediaContent;
import org.springframework.util.Assert;
import org.springframework.util.CollectionUtils;

/**
 * Lets the generative know the content was generated as a response to the user. This role
 * indicates messages that the generative has previously generated in the conversation. By
 * including assistant messages in the series, you provide context to the generative about
 * prior exchanges in the conversation.
 *
 * @author Mark Pollack
 * @author Christian Tzolov
 * @author Thomas Vitale
 * @author guan xu
 * @since 1.0.0
 */
public class AssistantMessage extends AbstractMessage implements MediaContent {

	private final List<ToolCall> toolCalls;

	protected final List<Media> media;

	public AssistantMessage(@Nullable String content) {
		this(content, Map.of(), List.of(), List.of());
	}

	protected AssistantMessage(@Nullable String content, Map<String, Object> properties, List<ToolCall> toolCalls,
			List<Media> media) {
		super(MessageType.ASSISTANT, content, properties);
		Assert.notNull(toolCalls, "Tool calls must not be null");
		Assert.notNull(media, "Media must not be null");
		this.toolCalls = toolCalls;
		this.media = media;
	}

	public List<ToolCall> getToolCalls() {
		return this.toolCalls;
	}

	public boolean hasToolCalls() {
		return !CollectionUtils.isEmpty(this.toolCalls);
	}

	@Override
	public List<Media> getMedia() {
		return this.media;
	}

	public AssistantMessage copy() {
		return mutate().build();
	}

	public Builder<?> mutate() {
		return builder().content(getText()).properties(getMetadata()).toolCalls(getToolCalls()).media(getMedia());
	}

	@Override
	public boolean equals(@Nullable Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof AssistantMessage that)) {
			return false;
		}
		if (!super.equals(o)) {
			return false;
		}
		return Objects.equals(this.toolCalls, that.toolCalls) && Objects.equals(this.media, that.media);
	}

	@Override
	public int hashCode() {
		return Objects.hash(super.hashCode(), this.toolCalls, this.media);
	}

	@Override
	public String toString() {
		return "AssistantMessage [messageType=" + this.messageType + ", toolCalls=" + this.toolCalls + ", textContent="
				+ this.textContent + ", metadata=" + this.metadata + "]";
	}

	public static Builder<?> builder() {
		return new Builder<>();
	}

	public record ToolCall(String id, String type, String name, String arguments) {

	}

	public static class Builder<B extends Builder<B>> {

		protected @Nullable String content;

		protected Map<String, Object> properties = Map.of();

		protected List<ToolCall> toolCalls = List.of();

		protected List<Media> media = List.of();

		protected Builder() {
		}

		@SuppressWarnings("unchecked")
		protected B self() {
			return (B) this;
		}

		public B content(@Nullable String content) {
			this.content = content;
			return self();
		}

		public B properties(Map<String, Object> properties) {
			this.properties = properties;
			return self();
		}

		public B toolCalls(List<ToolCall> toolCalls) {
			this.toolCalls = toolCalls;
			return self();
		}

		public B media(List<Media> media) {
			this.media = media;
			return self();
		}

		public AssistantMessage build() {
			return new AssistantMessage(this.content, this.properties, this.toolCalls, this.media);
		}

	}

}
