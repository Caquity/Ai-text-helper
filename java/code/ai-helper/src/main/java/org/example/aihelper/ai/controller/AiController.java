package org.example.aihelper.ai.controller;

import jakarta.annotation.Resource;
import org.example.aihelper.ai.AiHelperService;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/ai")
public class AiController {

	@Resource
	private AiHelperService aiHelperService;

	@GetMapping("/chat")
	public Flux<ServerSentEvent<String >> chat(@RequestParam("memoryId") int memoryId,@RequestParam("message") String message){
		return aiHelperService.chatWithStream(memoryId,message)
				.map(chunk -> ServerSentEvent.<String>builder()
						.data(chunk)
						.build());
	}
}
