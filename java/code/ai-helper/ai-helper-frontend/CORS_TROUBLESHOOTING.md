# CORS 问题排查指南

## 问题描述
OPTIONS 预检请求失败，导致 CORS 错误。

## 前端已优化
- ✅ 移除了可能触发预检请求的 `Cache-Control` header
- ✅ 使用 `cache: 'no-cache'` 选项替代
- ✅ 只保留必要的 `Accept: text/event-stream` header

## 后端需要检查的配置

### 1. 确保 CORS 配置正确

您的 CORS 配置看起来是正确的，但请确认：

```java
@Configuration
public class CorsConfig implements WebMvcConfigurer {
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowCredentials(true)
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")  // ✅ 已包含 OPTIONS
                .allowedHeaders("*")
                .exposedHeaders("*");
    }
}
```

### 2. 检查 Spring Security 配置（如果使用了）

如果项目使用了 Spring Security，需要确保 Security 配置也允许 OPTIONS 请求：

```java
@Configuration
public class SecurityConfig {
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .cors().and()  // 启用 CORS
            .csrf().disable()  // 如果不需要 CSRF 保护
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()  // 允许所有 OPTIONS 请求
                .anyRequest().permitAll()  // 根据实际情况调整
            );
        return http.build();
    }
}
```

### 3. 添加 OPTIONS 请求处理器（可选）

如果上述配置仍不工作，可以在 Controller 中添加 OPTIONS 处理器：

```java
@RestController
@RequestMapping("/ai")
public class AiController {
    
    // 显式处理 OPTIONS 预检请求
    @RequestMapping(value = "/chat", method = RequestMethod.OPTIONS)
    public ResponseEntity<?> handleOptions() {
        return ResponseEntity.ok().build();
    }
    
    @GetMapping("/chat")
    public Flux<ServerSentEvent<String>> chat(
        @RequestParam("memoryId") int memoryId,
        @RequestParam("message") String message
    ) {
        return aiHelperService.chatWithStream(memoryId, message)
            .map(chunk -> ServerSentEvent.<String>builder()
                .data(chunk)
                .build());
    }
}
```

### 4. 检查响应头

确保后端返回的响应头包含：

```
Access-Control-Allow-Origin: *
Access-Control-Allow-Credentials: true
Access-Control-Allow-Methods: GET, POST, PUT, DELETE, OPTIONS
Access-Control-Allow-Headers: *
Access-Control-Expose-Headers: *
Content-Type: text/event-stream
```

## 测试步骤

1. **测试后端是否运行**
   ```bash
   curl -v http://localhost:8081/api/ai/chat?memoryId=1&message=test
   ```

2. **测试 OPTIONS 请求**
   ```bash
   curl -X OPTIONS -v http://localhost:8081/api/ai/chat \
     -H "Origin: http://localhost:3000" \
     -H "Access-Control-Request-Method: GET" \
     -H "Access-Control-Request-Headers: accept"
   ```

   应该返回 200 状态码和正确的 CORS 响应头。

3. **在浏览器中检查**
   - 打开开发者工具（F12）
   - 切换到 Network 标签页
   - 发送一条消息
   - 查看 OPTIONS 请求的响应：
     - 状态码应该是 200
     - 响应头应该包含所有 CORS 相关 headers

## 常见问题

### 问题 1: OPTIONS 请求返回 403/401
**解决方案**: 确保 Spring Security 配置允许 OPTIONS 请求

### 问题 2: OPTIONS 请求返回 404
**解决方案**: 确保 CORS 配置的路径匹配正确，或添加显式的 OPTIONS 处理器

### 问题 3: OPTIONS 请求成功但实际请求失败
**解决方案**: 检查 `allowedHeaders` 和 `exposedHeaders` 配置

## 推荐的完整后端配置

```java
@Configuration
public class CorsConfig implements WebMvcConfigurer {
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowCredentials(true)
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH")
                .allowedHeaders("*")
                .exposedHeaders("*")
                .maxAge(3600);  // 预检请求缓存时间（秒）
    }
}
```

如果使用 Spring Security，还需要：

```java
@Configuration
@EnableWebSecurity
public class SecurityConfig {
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .anyRequest().permitAll()  // 根据实际需求调整
            );
        return http.build();
    }
    
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowCredentials(true);
        configuration.addAllowedOriginPattern("*");
        configuration.addAllowedMethod("*");
        configuration.addAllowedHeader("*");
        configuration.setExposedHeaders(Arrays.asList("*"));
        configuration.setMaxAge(3600L);
        
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
```

