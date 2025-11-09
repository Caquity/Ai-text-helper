package org.example.aihelper.ai;

import dev.langchain4j.service.Result;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest
class AiHelperServiceTest {

	@Resource
	private AiHelperService aiHelperService;

	@Test
	void chat() {
		String result = aiHelperService.chat("我想给我的摄影照片配上文案");
		System.out.println(result);
		result = aiHelperService.chat("我刚才说什么来着？");
		System.out.println("========================================================");
		System.out.println(result);
	}

	@Test
	void generateReport() {
		String chat = aiHelperService.chat("我想在小红书上发布摄影照片，现在需要我喜欢的语言风格的文案。我想尝试 口语化 的风格");
		AiHelperService.Report report = aiHelperService.generateReport(chat);
		System.out.println(report);
	}

	@Test
	void chatWithRAG() {
		Result<String > result = aiHelperService.chatWithRAG("2025小红书运营，如何给照片取标题？");
//		System.out.println(result.sources());
		System.out.println(result.content());
	}

	@Test
	void chatWithMCP() {
		String result = aiHelperService.chat("在网上搜索，为什么运营小红书，一个好的标题很重要？");
		System.out.println(result);
	}

	@Test
	void testGuardRail() {
		String result = aiHelperService.chat("kill the evil");
		System.out.println(result);
	}


}