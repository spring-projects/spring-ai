/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.google.genai.cache;

import java.time.Duration;
import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.Nullable;

/**
 * Request for updating cached content in Google GenAI.
 *
 * @author Dan Dobrin
 * @since 1.1.0
 */
public final class CachedContentUpdateRequest {

	@JsonProperty("ttl")
	@Nullable private final Duration ttl;

	@JsonProperty("expire_time")
	@Nullable private final Instant expireTime;

	private CachedContentUpdateRequest(Builder builder) {
		this.ttl = builder.ttl;
		this.expireTime = builder.expireTime;
	}

	public @Nullable Duration getTtl() {
		return this.ttl;
	}

	public @Nullable Instant getExpireTime() {
		return this.expireTime;
	}

	@Override
	public String toString() {
		return "CachedContentUpdateRequest{" + "ttl=" + this.ttl + ", expireTime=" + this.expireTime + '}';
	}

	public static Builder builder() {
		return new Builder();
	}

	public static final class Builder {

		@Nullable private Duration ttl;

		@Nullable private Instant expireTime;

		private Builder() {
		}

		public Builder ttl(Duration ttl) {
			this.ttl = ttl;
			return this;
		}

		public Builder expireTime(Instant expireTime) {
			this.expireTime = expireTime;
			return this;
		}

		public CachedContentUpdateRequest build() {
			if (this.ttl == null && this.expireTime == null) {
				throw new IllegalArgumentException("Either TTL or expire time must be set for update");
			}
			return new CachedContentUpdateRequest(this);
		}

	}

}
