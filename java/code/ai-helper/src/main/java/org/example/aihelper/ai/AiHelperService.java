package org.example.aihelper.ai;

import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.Result;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.guardrail.InputGuardrails;
import org.example.aihelper.ai.guardrail.SafeInputGuardRail;
import reactor.core.publisher.Flux;

import java.util.List;

@InputGuardrails(SafeInputGuardRail.class)
public interface AiHelperService {

	@SystemMessage(fromResource = "system-prompt.txt")
	String chat(String userMessage);

	// Structured Output
	record Report(String style, List<String> advice){};
	@SystemMessage(fromResource = "system-prompt.txt")
	Report generateReport(String userMessage);

	// Use RAG contain source
	@SystemMessage(fromResource = "system-prompt.txt")
	Result<String> chatWithRAG(String userMessage);

	@SystemMessage(fromResource = "system-prompt.txt")
	Flux<String> chatWithStream(@MemoryId int memoryId, @UserMessage String message);


}
