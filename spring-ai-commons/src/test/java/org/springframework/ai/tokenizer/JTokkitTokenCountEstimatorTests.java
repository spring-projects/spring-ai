/*
 * Copyright 2023-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.springframework.ai.tokenizer;

import com.knuddels.jtokkit.Encodings;
import com.knuddels.jtokkit.api.EncodingType;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JTokkitTokenCountEstimatorTests {

	@Test
	void estimatesLiteralSpecialTokenNamesAsText() {
		var encoding = Encodings.newLazyEncodingRegistry().getEncoding(EncodingType.CL100K_BASE);
		var estimator = new JTokkitTokenCountEstimator();

		String text = "The marker <|endoftext|> appears in the tokenizer documentation.";
		assertThat(estimator.estimate(text)).isEqualTo(encoding.encodeOrdinary(text).size());
		assertThat(estimator.estimate("ordinary text")).isEqualTo(encoding.countTokens("ordinary text"));
	}

}
