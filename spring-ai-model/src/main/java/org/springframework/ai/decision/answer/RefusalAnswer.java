/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.decision.answer;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * The answer to a question the provider explicitly declined to answer. A refusal is not a
 * request failure: the other questions in the same request are answered as usual.
 *
 * @author Thomas Vitale
 * @since 2.1.0
 */
public final class RefusalAnswer implements DecisionAnswer {

	private final @Nullable String reason;

	private RefusalAnswer(@Nullable String reason) {
		this.reason = reason;
	}

	public static Builder builder() {
		return new Builder();
	}

	/**
	 * The reason the provider gave, or {@code null} when it gave none.
	 */
	public @Nullable String getReason() {
		return this.reason;
	}

	@Override
	public boolean equals(@Nullable Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof RefusalAnswer that)) {
			return false;
		}
		return Objects.equals(this.reason, that.reason);
	}

	@Override
	public int hashCode() {
		return Objects.hashCode(this.reason);
	}

	@Override
	public String toString() {
		return "RefusalAnswer{reason='" + this.reason + "'}";
	}

	public static final class Builder {

		private @Nullable String reason;

		private Builder() {
		}

		public Builder reason(@Nullable String reason) {
			this.reason = reason;
			return this;
		}

		public RefusalAnswer build() {
			return new RefusalAnswer(this.reason);
		}

	}

}
