/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.bedrock.autoconfigure;

import org.jspecify.annotations.Nullable;

/**
 * Configuration properties for Bedrock AWS connection using profile.
 *
 * @author Baojun Jiang
 */
public class ProfileProperties {

	/**
	 * Name of the profile to use.
	 */
	private @Nullable String name;

	/**
	 * (optional) Path to the credentials file. default: ~/.aws/credentials
	 */
	private @Nullable String credentialsPath;

	/**
	 * (optional) Path to the configuration file. default: ~/.aws/config
	 */
	private @Nullable String configurationPath;

	public @Nullable String getName() {
		return this.name;
	}

	public void setName(@Nullable String name) {
		this.name = name;
	}

	public @Nullable String getCredentialsPath() {
		return this.credentialsPath;
	}

	public void setCredentialsPath(@Nullable String credentialsPath) {
		this.credentialsPath = credentialsPath;
	}

	public @Nullable String getConfigurationPath() {
		return this.configurationPath;
	}

	public void setConfigurationPath(@Nullable String configurationPath) {
		this.configurationPath = configurationPath;
	}

}
