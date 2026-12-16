/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.converter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.jspecify.annotations.Nullable;

import org.springframework.util.Assert;

/**
 * A composite {@link ResponseTextCleaner} that applies multiple cleaners in sequence.
 * This allows for a flexible pipeline of text cleaning operations.
 *
 * @author liugddx
 * @since 1.1.0
 */
public class CompositeResponseTextCleaner implements ResponseTextCleaner {

	private final List<ResponseTextCleaner> cleaners;

	/**
	 * Creates a composite cleaner with the given cleaners.
	 * @param cleaners the list of cleaners to apply in order
	 */
	public CompositeResponseTextCleaner(List<ResponseTextCleaner> cleaners) {
		Assert.notNull(cleaners, "cleaners cannot be null");
		this.cleaners = new ArrayList<>(cleaners);
	}

	/**
	 * Creates a composite cleaner with no cleaners. Text will be returned unchanged.
	 */
	public CompositeResponseTextCleaner() {
		this(new ArrayList<>());
	}

	/**
	 * Creates a composite cleaner with the given cleaners.
	 * @param cleaners the cleaners to apply in order
	 */
	public CompositeResponseTextCleaner(ResponseTextCleaner... cleaners) {
		this(Arrays.asList(cleaners));
	}

	@Override
	public @Nullable String clean(@Nullable String text) {
		String result = text;
		for (ResponseTextCleaner cleaner : this.cleaners) {
			result = cleaner.clean(result);
		}
		return result;
	}

	/**
	 * Creates a builder for constructing a composite cleaner.
	 * @return a new builder instance
	 */
	public static Builder builder() {
		return new Builder();
	}

	/**
	 * Builder for {@link CompositeResponseTextCleaner}.
	 */
	public static final class Builder {

		private final List<ResponseTextCleaner> cleaners = new ArrayList<>();

		private Builder() {
		}

		/**
		 * Add a cleaner to the pipeline.
		 * @param cleaner the cleaner to add
		 * @return this builder
		 */
		public Builder addCleaner(ResponseTextCleaner cleaner) {
			Assert.notNull(cleaner, "cleaner cannot be null");
			this.cleaners.add(cleaner);
			return this;
		}

		/**
		 * Build the composite cleaner.
		 * @return a new composite cleaner instance
		 */
		public CompositeResponseTextCleaner build() {
			return new CompositeResponseTextCleaner(this.cleaners);
		}

	}

}
