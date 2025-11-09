package org.example.aihelper.ai.config;



import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class CorsConfig implements WebMvcConfigurer {

	@Override
	public void addCorsMappings(CorsRegistry registry) {
		// Cover all requests
		registry.addMapping("/**")
				// Allowed sending Cookie
				.allowCredentials(true)
				// Release（ 'patterns'，or * will conflict with 'allowCredentials'）
				.allowedOriginPatterns("*")
				.allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
				.allowedHeaders("*")
				.exposedHeaders("*");
	}
}
