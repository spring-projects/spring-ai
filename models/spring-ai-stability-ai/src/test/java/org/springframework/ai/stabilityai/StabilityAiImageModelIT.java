/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.stabilityai;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.ai.image.Image;
import org.springframework.ai.image.ImageGeneration;
import org.springframework.ai.image.ImageModel;
import org.springframework.ai.image.ImagePrompt;
import org.springframework.ai.image.ImageResponse;
import org.springframework.ai.stabilityai.api.StabilityAiImageOptions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = StabilityAiImageTestConfiguration.class)
@EnabledIfEnvironmentVariable(named = "STABILITYAI_API_KEY", matches = ".+")
public class StabilityAiImageModelIT {

	@Autowired
	protected ImageModel stabilityAiImageModel;

	private static void writeFile(Image image) throws IOException {
		byte[] imageBytes = Base64.getDecoder().decode(image.getB64Json());
		String systemTempDir = System.getProperty("java.io.tmpdir");
		String filePath = systemTempDir + File.separator + "dog.png";
		File file = new File(filePath);
		try (FileOutputStream fos = new FileOutputStream(file)) {
			fos.write(imageBytes);
		}
	}

	@Test
	void imageAsBase64Test() throws IOException {

		StabilityAiImageOptions imageOptions = StabilityAiImageOptions.builder()
			.stylePreset(StyleEnum.PHOTOGRAPHIC)
			.build();

		var instructions = """
				A light cream colored mini golden doodle.
				""";

		ImagePrompt imagePrompt = new ImagePrompt(instructions, imageOptions);

		ImageResponse imageResponse = this.stabilityAiImageModel.call(imagePrompt);

		ImageGeneration imageGeneration = imageResponse.getResult();
		Image image = imageGeneration.getOutput();

		assertThat(image.getB64Json()).isNotEmpty();

		writeFile(image);
	}

}
