/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.tool.resolution

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.ComponentScan
import org.springframework.context.annotation.Configuration
import org.springframework.context.support.GenericApplicationContext

@SpringBootTest
class TypeResolverHelperKotlinIT {

	@Autowired
	lateinit var applicationContext: GenericApplicationContext

	@ParameterizedTest(name = "{0} : {displayName} ")
	@ValueSource(strings = ["weatherClassDefinition", "weatherFunctionDefinition", "standaloneWeatherFunction", "scannedStandaloneWeatherFunction"])
	fun beanInputTypeResolutionTest(beanName: String) {
		assertThat(this.applicationContext).isNotNull()
		val functionType = TypeResolverHelper.resolveBeanType(this.applicationContext, beanName);
		val functionInputClass = TypeResolverHelper.getFunctionArgumentType(functionType, 0).rawClass;
		assertThat(functionInputClass).isNotNull();
		assertThat(functionInputClass?.typeName).isEqualTo(WeatherRequest::class.java.getName());
	}

	class Outer {

		class InnerWeatherFunction : Function1<WeatherRequest, WeatherResponse> {

			override fun invoke(weatherRequest: WeatherRequest): WeatherResponse {
				return WeatherResponse(42.0f)
			}
		}
	}

	@Configuration
	@ComponentScan("org.springframework.ai.tool.resolution.kotlinconfig")
	open class TypeResolverHelperConfiguration {

		@Bean
		open fun weatherClassDefinition(): Outer.InnerWeatherFunction {
			return Outer.InnerWeatherFunction();
		}

		@Bean
		open fun weatherFunctionDefinition(): Function1<WeatherRequest, WeatherResponse> {
			return Outer.InnerWeatherFunction();
		}

		@Bean
		open fun standaloneWeatherFunction(): StandaloneWeatherKotlinFunction {
			return StandaloneWeatherKotlinFunction();
		}

	}

}

data class WeatherRequest(val city: String)

data class WeatherResponse(val temperatureInCelsius: Float)
