/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.image.observation;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.image.ImagePrompt;
import org.springframework.ai.image.ImageResponse;
import org.springframework.ai.model.observation.ModelObservationContext;
import org.springframework.ai.observation.AiOperationMetadata;
import org.springframework.ai.observation.conventions.AiOperationType;
import org.springframework.util.Assert;

/**
 * Context used to store metadata for image model exchanges.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 */
public class ImageModelObservationContext extends ModelObservationContext<ImagePrompt, ImageResponse> {

	ImageModelObservationContext(ImagePrompt imagePrompt, String provider) {
		super(imagePrompt,
				AiOperationMetadata.builder().operationType(AiOperationType.IMAGE.value()).provider(provider).build());
		Assert.notNull(imagePrompt.getOptions(), "image options cannot be null");
	}

	public static Builder builder() {
		return new Builder();
	}

	public String getOperationType() {
		return AiOperationType.IMAGE.value();
	}

	public static final class Builder {

		private @Nullable ImagePrompt imagePrompt;

		private @Nullable String provider;

		private Builder() {
		}

		public Builder imagePrompt(ImagePrompt imagePrompt) {
			this.imagePrompt = imagePrompt;
			return this;
		}

		public Builder provider(String provider) {
			this.provider = provider;
			return this;
		}

		public ImageModelObservationContext build() {
			Assert.notNull(this.imagePrompt, "imagePrompt cannot be null");
			Assert.hasText(this.provider, "provider cannot be null or empty");
			return new ImageModelObservationContext(this.imagePrompt, this.provider);
		}

	}

}
