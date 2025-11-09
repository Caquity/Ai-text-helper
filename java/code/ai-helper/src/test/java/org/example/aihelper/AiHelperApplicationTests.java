package org.example.aihelper;

import dev.langchain4j.data.message.*;
import jakarta.annotation.Resource;
import org.example.aihelper.ai.AiHelper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class AiHelperApplicationTests {

	@Resource
	private AiHelper aiHelper;

	@Test
	void chat() {
		aiHelper.chat("Test: Introduce yourself in chinese and emoji if you activate ");
	}

	@Test
	void chatWithMessage() {
		UserMessage userMessage = UserMessage.from(
				TextContent.from("Describe this image"), //prompt words
				ImageContent.from("https://example.com/cat.jpg")
		);

		UserMessage audioMessage = UserMessage.from(
				TextContent.from("Recognise this audio"), //prompt words
				AudioContent.from("http://") //URL
		);

		UserMessage pdfMeesage = UserMessage.from(
				TextContent.from("Recognise this audio"), //prompt words
				PdfFileContent.from("http://") //URL
		);

		aiHelper.chatWithMessage(userMessage);
	}




}
