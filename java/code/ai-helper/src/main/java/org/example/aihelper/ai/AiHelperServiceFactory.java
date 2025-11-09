package org.example.aihelper.ai;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.mcp.McpToolProvider;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.service.MemoryId;
import jakarta.annotation.Resource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// Factory custom methods

@Configuration
public class AiHelperServiceFactory {

	@Resource
	private ChatModel rebuildQwenChatModel;
	@Resource
	private ContentRetriever contentRetriever;
	@Resource
	private McpToolProvider mcpToolProvider;
	@Resource
	private StreamingChatModel qWenStreamingChatModel;


	@Bean
	public AiHelperService aiHelperService() {
		//Add Chat Memory
		ChatMemory chatMemory = MessageWindowChatMemory.withMaxMessages(15);
		AiHelperService aiServices = AiServices.builder(AiHelperService.class)
				.chatModel(rebuildQwenChatModel)
				.streamingChatModel(qWenStreamingChatModel) //Streaming
				.chatMemory(chatMemory)
				.chatMemoryProvider(MemoryId -> MessageWindowChatMemory.withMaxMessages(10))
				.contentRetriever(contentRetriever)     // RAG
				.toolProvider(mcpToolProvider)          // MCP
				.build();
		return aiServices;
	}




}
