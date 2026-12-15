/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.bedrock.autoconfigure;

import java.time.Duration;

import org.jspecify.annotations.Nullable;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.NestedConfigurationProperty;

/**
 * Configuration properties for Bedrock AWS connection.
 *
 * @author Christian Tzolov
 * @author Baojun Jiang
 * @since 0.8.0
 */
@ConfigurationProperties(BedrockAwsConnectionProperties.CONFIG_PREFIX)
public class BedrockAwsConnectionProperties {

	public static final String CONFIG_PREFIX = "spring.ai.bedrock.aws";

	/**
	 * AWS region to use. Defaults to us-east-1.
	 */
	private String region = "us-east-1";

	/**
	 * AWS access key.
	 */
	private @Nullable String accessKey;

	/**
	 * AWS secret key.
	 */
	private @Nullable String secretKey;

	/**
	 * AWS session token. (optional) When provided the AwsSessionCredentials are used.
	 * Otherwise, the AwsBasicCredentials are used.
	 */
	private @Nullable String sessionToken;

	/**
	 * Aws profile. (optional) When the {@link #accessKey} and {@link #secretKey} are not
	 * declared. Otherwise, the AwsBasicCredentials are used.
	 */
	@NestedConfigurationProperty
	private @Nullable ProfileProperties profile;

	/**
	 * Maximum duration of the entire API call operation.
	 */
	private Duration timeout = Duration.ofMinutes(5L);

	/**
	 * Maximum time to wait while establishing connection with AWS service.
	 */
	private Duration connectionTimeout = Duration.ofSeconds(5L);

	/**
	 * Maximum duration spent reading response data.
	 */
	private Duration asyncReadTimeout = Duration.ofSeconds(30L);

	/**
	 * Maximum time to wait for a new connection from the pool.
	 */
	private Duration connectionAcquisitionTimeout = Duration.ofSeconds(30L);

	/**
	 * Maximum time to wait for response data.
	 */
	private Duration socketTimeout = Duration.ofSeconds(90L);

	public String getRegion() {
		return this.region;
	}

	public void setRegion(String awsRegion) {
		this.region = awsRegion;
	}

	public @Nullable String getAccessKey() {
		return this.accessKey;
	}

	public void setAccessKey(@Nullable String accessKey) {
		this.accessKey = accessKey;
	}

	public @Nullable String getSecretKey() {
		return this.secretKey;
	}

	public void setSecretKey(@Nullable String secretKey) {
		this.secretKey = secretKey;
	}

	public Duration getTimeout() {
		return this.timeout;
	}

	public void setTimeout(Duration timeout) {
		this.timeout = timeout;
	}

	public Duration getConnectionTimeout() {
		return this.connectionTimeout;
	}

	public void setConnectionTimeout(Duration connectionTimeout) {
		this.connectionTimeout = connectionTimeout;
	}

	public Duration getAsyncReadTimeout() {
		return this.asyncReadTimeout;
	}

	public void setAsyncReadTimeout(Duration asyncReadTimeout) {
		this.asyncReadTimeout = asyncReadTimeout;
	}

	public Duration getConnectionAcquisitionTimeout() {
		return this.connectionAcquisitionTimeout;
	}

	public void setConnectionAcquisitionTimeout(Duration connectionAcquisitionTimeout) {
		this.connectionAcquisitionTimeout = connectionAcquisitionTimeout;
	}

	public Duration getSocketTimeout() {
		return this.socketTimeout;
	}

	public void setSocketTimeout(Duration socketTimeout) {
		this.socketTimeout = socketTimeout;
	}

	public @Nullable String getSessionToken() {
		return this.sessionToken;
	}

	public void setSessionToken(@Nullable String sessionToken) {
		this.sessionToken = sessionToken;
	}

	public @Nullable ProfileProperties getProfile() {
		return this.profile;
	}

	public void setProfile(@Nullable ProfileProperties profile) {
		this.profile = profile;
	}

}
