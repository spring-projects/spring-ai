/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.decision;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DecisionOptions} and {@link DefaultDecisionOptions}.
 *
 * @author Thomas Vitale
 * @author Christian Tzolov
 */
class DecisionOptionsTests {

	@Test
	void buildsImmutableOptions() {
		var options = DecisionOptions.builder().model("jev-1").build();

		assertThat(options).isInstanceOf(DefaultDecisionOptions.class);
		assertThat(options.getModel()).isEqualTo("jev-1");
		assertThat(options).isEqualTo(DecisionOptions.builder().model("jev-1").build());
	}

	@Test
	void mutateStartsFromTheOptions() {
		var options = DecisionOptions.builder().model("jev-1").build();

		var mutated = options.mutate().model("jev-2").build();

		assertThat(mutated.getModel()).isEqualTo("jev-2");
		assertThat(options.getModel()).isEqualTo("jev-1");
	}

	@Test
	void combineWithOverridesOnlyTheValuesSet() {
		var defaults = DecisionOptions.builder().model("jev-1");

		assertThat(defaults.clone().combineWith(DecisionOptions.builder()).build().getModel()).isEqualTo("jev-1");
		assertThat(defaults.clone().combineWith(DecisionOptions.builder().model("jev-2")).build().getModel())
			.isEqualTo("jev-2");
		assertThat(defaults.build().getModel()).isEqualTo("jev-1");
	}

	@Test
	void combineWithReadsAnotherImplementationThroughItsOptions() {
		var defaults = DecisionOptions.builder().model("jev-1");

		assertThat(defaults.clone().combineWith(new ForeignBuilder("jev-2")).build().getModel()).isEqualTo("jev-2");
		assertThat(defaults.clone().combineWith(new ForeignBuilder(null)).build().getModel()).isEqualTo("jev-1");
	}

	@Test
	void cloneIsIndependent() {
		var builder = DecisionOptions.builder().model("jev-1");
		var copy = builder.clone().model("jev-2");

		assertThat(builder.build().getModel()).isEqualTo("jev-1");
		assertThat(copy.build().getModel()).isEqualTo("jev-2");
	}

	/**
	 * A builder that does not extend {@link DefaultDecisionOptions.Builder}.
	 */
	private static final class ForeignBuilder implements DecisionOptions.Builder<ForeignBuilder> {

		private @Nullable String model;

		ForeignBuilder(@Nullable String model) {
			this.model = model;
		}

		@Override
		public ForeignBuilder clone() {
			return new ForeignBuilder(this.model);
		}

		@Override
		public ForeignBuilder model(@Nullable String model) {
			this.model = model;
			return this;
		}

		@Override
		public ForeignBuilder combineWith(DecisionOptions.Builder<?> other) {
			return this;
		}

		@Override
		public DecisionOptions build() {
			return new DefaultDecisionOptions(this.model);
		}

	}

}
