/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.weaviate;

import org.springframework.util.Assert;

/**
 * Provided Weaviate vector option configuration.
 *
 * @author Jonghoon Park
 * @since 1.1.0
 */
public class WeaviateVectorStoreOptions {

	private String objectClass = "SpringAiWeaviate";

	private String contentFieldName = "content";

	private String metaFieldPrefix = "meta_";

	public String getObjectClass() {
		return this.objectClass;
	}

	public void setObjectClass(String objectClass) {
		Assert.hasText(objectClass, "objectClass cannot be null or empty");
		this.objectClass = objectClass;
	}

	public String getContentFieldName() {
		return this.contentFieldName;
	}

	public void setContentFieldName(String contentFieldName) {
		Assert.hasText(contentFieldName, "contentFieldName cannot be null or empty");
		this.contentFieldName = contentFieldName;
	}

	public String getMetaFieldPrefix() {
		return this.metaFieldPrefix;
	}

	public void setMetaFieldPrefix(String metaFieldPrefix) {
		Assert.notNull(metaFieldPrefix, "metaFieldPrefix can be empty but not null");
		this.metaFieldPrefix = metaFieldPrefix;
	}

}
