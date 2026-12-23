/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.decision;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * Default implementation of {@link DecisionOptions}.
 *
 * @author Thomas Vitale
 * @author Christian Tzolov
 * @since 2.1.0
 */
public class DefaultDecisionOptions implements DecisionOptions {

	private final @Nullable String model;

	protected DefaultDecisionOptions(@Nullable String model) {
		this.model = model;
	}

	@Override
	public @Nullable String getModel() {
		return this.model;
	}

	@Override
	public DecisionOptions.Builder<?> mutate() {
		return DecisionOptions.builder().model(this.model);
	}

	@Override
	public boolean equals(@Nullable Object o) {
		if (this == o) {
			return true;
		}
		if (o == null || getClass() != o.getClass()) {
			return false;
		}
		DefaultDecisionOptions that = (DefaultDecisionOptions) o;
		return Objects.equals(this.model, that.model);
	}

	@Override
	public int hashCode() {
		return Objects.hashCode(this.model);
	}

	@Override
	public String toString() {
		return "DefaultDecisionOptions{model='" + this.model + "'}";
	}

	/**
	 * Default builder. Provider builders extend it with their own fields and override
	 * {@link #combineWith(DecisionOptions.Builder)} to merge them.
	 */
	public static class Builder<B extends Builder<B>> implements DecisionOptions.Builder<B> {

		protected @Nullable String model;

		public Builder() {
		}

		@Override
		@SuppressWarnings("unchecked")
		public B clone() {
			try {
				return (B) super.clone();
			}
			catch (CloneNotSupportedException ex) {
				throw new IllegalStateException(ex);
			}
		}

		@SuppressWarnings("unchecked")
		protected B self() {
			return (B) this;
		}

		@Override
		public B model(@Nullable String model) {
			this.model = model;
			return self();
		}

		/**
		 * {@inheritDoc}
		 * <p>
		 * A builder of another implementation is read through the options it builds, so a
		 * model its {@code build()} fills in counts as set.
		 */
		@Override
		public B combineWith(DecisionOptions.Builder<?> other) {
			String otherModel = other instanceof Builder<?> that ? that.model : other.build().getModel();
			if (otherModel != null) {
				this.model = otherModel;
			}
			return self();
		}

		@Override
		public DecisionOptions build() {
			return new DefaultDecisionOptions(this.model);
		}

	}

}
