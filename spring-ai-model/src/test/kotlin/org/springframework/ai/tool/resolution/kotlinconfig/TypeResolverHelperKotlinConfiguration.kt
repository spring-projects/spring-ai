/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.tool.resolution.kotlinconfig

import org.springframework.ai.tool.resolution.StandaloneWeatherKotlinFunction
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
open class TypeResolverHelperKotlinConfiguration {

	@Bean
	open fun scannedStandaloneWeatherFunction(): StandaloneWeatherKotlinFunction {
		return StandaloneWeatherKotlinFunction()
	}
}
