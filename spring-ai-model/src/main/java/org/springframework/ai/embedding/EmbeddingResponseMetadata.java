/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.embedding;

import java.util.Map;

import org.springframework.ai.chat.metadata.EmptyUsage;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.model.AbstractResponseMetadata;
import org.springframework.ai.model.ResponseMetadata;

/**
 * Common AI provider metadata returned in an embedding response.
 *
 * @author Christian Tzolov
 * @author Thomas Vitale
 * @author Mengqi Xu
 */
public class EmbeddingResponseMetadata extends AbstractResponseMetadata implements ResponseMetadata {

	private String model = "";

	private Usage usage = new EmptyUsage();

	public EmbeddingResponseMetadata() {
	}

	public EmbeddingResponseMetadata(String model, Usage usage) {
		this(model, usage, Map.of());
	}

	public EmbeddingResponseMetadata(String model, Usage usage, Map<String, Object> metadata) {
		this.model = model;
		this.usage = usage;
		this.map.putAll(metadata);
	}

	/**
	 * The model that handled the request.
	 */
	public String getModel() {
		return this.model;
	}

	public void setModel(String model) {
		this.model = model;
	}

	/**
	 * The AI provider specific metadata on API usage.
	 * @see Usage
	 */
	public Usage getUsage() {
		return this.usage;
	}

	public void setUsage(Usage usage) {
		this.usage = usage;
	}

}
