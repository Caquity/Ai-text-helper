package org.example.aihelper.ai;

import dev.langchain4j.community.model.dashscope.QwenChatModel;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.response.ChatResponse;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;


@Service
@Slf4j
public class AiHelper {
	@Resource
	private ChatModel qwenChatModel;

	private static final String SYSTEM_MESSAGE = """
        你是文案编写的小助手，帮助用户想要发表的内容编写文案，并给出这样写的理由。重点关注 4 个方向：
        1. 以小红书的图片+文字的风格为基础，目的是为用户的图片配上合适的标题，以小红书热门的贴为目标参考
        2. 一个主标题：反应内容核心思想，言简意赅，标题吸引眼球
        3. 根据图片分析的结果和用户输入的关键词，挑选小红书中相应的热门Tag来建议用户
        4. 适量的一道两句话来阐述主题，最好能根据用户的语言风格来撰写
        """;


//	Chat with AI
	public String chat(String message){
		SystemMessage systemMessage = SystemMessage.from(SYSTEM_MESSAGE);
		UserMessage us = UserMessage.from(message); //User message
		ChatResponse cr = qwenChatModel.chat(systemMessage,us); // AI Response = System Message + User Message
		AiMessage am = cr.aiMessage(); // AI Response Message
		log.info("AI input: " + am.toString());
		return am.text();
	}

// Multimodality
	public String chatWithMessage(UserMessage userMessage) {
		ChatResponse chatResponse = qwenChatModel.chat(userMessage);
		AiMessage aiMessage = chatResponse.aiMessage();
		log.info(aiMessage.toString());
		return aiMessage.text();
	}

}
