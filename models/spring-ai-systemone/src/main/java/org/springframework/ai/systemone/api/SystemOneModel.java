/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.systemone.api;

/**
 * The model aliases of the hosted System One service. Aliases are resolved server side,
 * so pinning a version is only necessary when an application must not move underneath
 * itself. Other System One servers name their models differently.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
public enum SystemOneModel {

	/** Alias tracking the current flagship release. */
	LATEST("jev-latest"),

	/** Alias tracking the current preview release. */
	PREVIEW("jev-preview");

	private final String id;

	SystemOneModel(String id) {
		this.id = id;
	}

	/**
	 * @return the model name sent to the server
	 */
	public String id() {
		return this.id;
	}

}
