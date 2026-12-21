/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.stabilityai;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.ai.stabilityai.api.StabilityAiApi;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfEnvironmentVariable(named = "STABILITYAI_API_KEY", matches = ".+")
public class StabilityAiApiIT {

	StabilityAiApi stabilityAiApi = new StabilityAiApi(System.getenv("STABILITYAI_API_KEY"));

	private static void writeToFile(List<StabilityAiApi.GenerateImageResponse.Artifacts> artifacts) throws IOException {
		int counter = 0;
		String systemTempDir = System.getProperty("java.io.tmpdir");
		for (StabilityAiApi.GenerateImageResponse.Artifacts artifact : artifacts) {
			counter++;
			byte[] imageBytes = Base64.getDecoder().decode(artifact.base64());
			String fileName = String.format("dog%d.png", counter);
			String filePath = systemTempDir + File.separator + fileName;
			File file = new File(filePath);
			try (FileOutputStream fos = new FileOutputStream(file)) {
				fos.write(imageBytes);
			}
		}
	}

	@Test
	void generateImage() throws IOException {

		List<StabilityAiApi.GenerateImageRequest.TextPrompts> textPrompts = List
			.of(new StabilityAiApi.GenerateImageRequest.TextPrompts(
					"A light cream colored mini golden doodle holding a sign that says 'Heading to BARCADE !'", 0.5f));
		var builder = StabilityAiApi.GenerateImageRequest.builder()
			.textPrompts(textPrompts)
			.height(1024)
			.width(1024)
			.cfgScale(7f)
			.samples(1)
			.seed(123L)
			.steps(30)
			.stylePreset("photographic");
		StabilityAiApi.GenerateImageRequest request = builder.build();
		StabilityAiApi.GenerateImageResponse response = this.stabilityAiApi.generateImage(request);

		assertThat(response).isNotNull();
		List<StabilityAiApi.GenerateImageResponse.Artifacts> artifacts = response.artifacts();
		writeToFile(artifacts);
		assertThat(artifacts).hasSize(1);
		var firstArtifact = artifacts.get(0);
		assertThat(firstArtifact.base64()).isNotEmpty();
		assertThat(firstArtifact.seed()).isPositive();
		assertThat(firstArtifact.finishReason()).isEqualTo("SUCCESS");

	}

}
