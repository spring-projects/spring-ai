/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.tool.resolution

class StandaloneWeatherKotlinFunction : Function1<WeatherRequest, WeatherResponse> {

	override fun invoke(weatherRequest: WeatherRequest): WeatherResponse {
		return WeatherResponse(42.0f)
	}
}
