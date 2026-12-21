/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.google.genai.metadata;

import java.util.Locale;

import com.fasterxml.jackson.annotation.JsonValue;
import com.google.genai.types.TrafficType;

/**
 * Represents the traffic type for Google GenAI requests, indicating whether a request
 * consumes Pay-As-You-Go or Provisioned Throughput quota.
 *
 * @author Dan Dobrin
 * @since 1.1.0
 */
public enum GoogleGenAiTrafficType {

	/**
	 * Pay-As-You-Go traffic type.
	 */
	ON_DEMAND("ON_DEMAND"),

	/**
	 * Provisioned Throughput traffic type.
	 */
	PROVISIONED_THROUGHPUT("PROVISIONED_THROUGHPUT"),

	/**
	 * Unknown or unspecified traffic type.
	 */
	UNKNOWN("UNKNOWN");

	private final String value;

	GoogleGenAiTrafficType(String value) {
		this.value = value;
	}

	/**
	 * Creates a GoogleGenAiTrafficType from the SDK's TrafficType.
	 * @param trafficType the SDK traffic type
	 * @return the corresponding GoogleGenAiTrafficType
	 */
	public static GoogleGenAiTrafficType from(TrafficType trafficType) {
		if (trafficType == null) {
			return UNKNOWN;
		}

		// Try to match by string value
		String typeStr = trafficType.toString().toUpperCase(Locale.ROOT);

		// Map SDK values to our enum values
		return switch (typeStr) {
			case "ON_DEMAND" -> ON_DEMAND;
			case "PROVISIONED_THROUGHPUT" -> PROVISIONED_THROUGHPUT;
			case "TRAFFIC_TYPE_UNSPECIFIED" -> UNKNOWN;
			default -> {
				// Try exact match
				for (GoogleGenAiTrafficType type : values()) {
					if (type.value.equals(typeStr)) {
						yield type;
					}
				}
				yield UNKNOWN;
			}
		};
	}

	/**
	 * Returns the string value of the traffic type.
	 * @return the traffic type value
	 */
	@JsonValue
	public String getValue() {
		return this.value;
	}

	@Override
	public String toString() {
		return this.value;
	}

}
