package org.example.aihelper.ai.guardrail;


import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.guardrail.InputGuardrail;
import dev.langchain4j.guardrail.InputGuardrailResult;

import java.util.Set;

public class SafeInputGuardRail implements InputGuardrail {

	private static final Set<String> sensitiveWords = Set.of("kill", "evil");   //Example


	@Override
	public InputGuardrailResult validate(UserMessage userMessage) {

		// Preprocessing case issues
		String inputText = userMessage.singleText().toLowerCase();
		// Split words
		String[] words = inputText.split("\\W+");
		// Checking words by looping
		for (String word : words) {
			if (sensitiveWords.contains(word)) {
				return fatal("Sensitive word detected: " + word);
			}
		}
		return success();
	}
}
