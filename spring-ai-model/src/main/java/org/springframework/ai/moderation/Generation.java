/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.moderation;

import org.springframework.ai.model.ModelResult;

/**
 * The Generation class represents a response from a moderation process. It encapsulates
 * the moderation generation metadata and the moderation object.
 *
 * @author Ahmed Yousri
 * @since 1.0.0
 */
public class Generation implements ModelResult<Moderation> {

	private static final ModerationGenerationMetadata NONE = new ModerationGenerationMetadata() {
	};

	private ModerationGenerationMetadata moderationGenerationMetadata = NONE;

	private final Moderation moderation;

	public Generation(Moderation moderation) {
		this.moderation = moderation;
	}

	public Generation(Moderation moderation, ModerationGenerationMetadata moderationGenerationMetadata) {
		this.moderation = moderation;
		this.moderationGenerationMetadata = moderationGenerationMetadata;
	}

	public Generation generationMetadata(ModerationGenerationMetadata moderationGenerationMetadata) {
		this.moderationGenerationMetadata = moderationGenerationMetadata;
		return this;
	}

	@Override
	public Moderation getOutput() {
		return this.moderation;
	}

	@Override
	public ModerationGenerationMetadata getMetadata() {
		return this.moderationGenerationMetadata;
	}

	@Override
	public String toString() {
		return "Generation{" + "moderationGenerationMetadata=" + this.moderationGenerationMetadata + ", moderation="
				+ this.moderation + '}';
	}

}
