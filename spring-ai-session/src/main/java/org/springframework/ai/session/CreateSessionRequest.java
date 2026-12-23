/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.session;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * What {@link SessionService#create} needs: an id, a time to live and metadata, each
 * optional. The owner goes into the metadata, under
 * {@link SessionAttributes#PRINCIPAL_NAME}.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
public final class CreateSessionRequest {

	@Nullable private final String id;

	@Nullable private final Duration timeToLive;

	private final Map<String, Object> metadata;

	private CreateSessionRequest(@Nullable String id, @Nullable Duration timeToLive, Map<String, Object> metadata) {
		this.id = id;
		this.timeToLive = timeToLive;
		this.metadata = Map.copyOf(metadata);
	}

	/** The requested session id, or {@code null} for one the service generates. */
	@Nullable public String id() {
		return this.id;
	}

	@Nullable public Duration timeToLive() {
		return this.timeToLive;
	}

	public Map<String, Object> metadata() {
		return this.metadata;
	}

	public static Builder builder() {
		return new Builder();
	}

	public static final class Builder {

		@Nullable private String id;

		@Nullable private Duration timeToLive;

		private Map<String, Object> metadata = new HashMap<>();

		/** The session id; a random UUID when unset. */
		public Builder id(@Nullable String id) {
			this.id = id;
			return this;
		}

		public Builder timeToLive(@Nullable Duration timeToLive) {
			this.timeToLive = timeToLive;
			return this;
		}

		public Builder metadata(Map<String, Object> metadata) {
			this.metadata.putAll(metadata);
			return this;
		}

		public Builder metadata(String key, Object value) {
			this.metadata.put(key, value);
			return this;
		}

		public CreateSessionRequest build() {
			return new CreateSessionRequest(this.id, this.timeToLive, this.metadata);
		}

	}

}
