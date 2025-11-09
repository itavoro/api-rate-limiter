package com.gateway.controller;

import com.gateway.model.ApiKey;
import com.gateway.service.ApiKeyService;
import com.gateway.service.RateLimitService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {
    
    private final ApiKeyService apiKeyService;
    private final RateLimitService rateLimitService;
    
    @PostMapping("/api-keys")
    public Mono<ResponseEntity<ApiKey>> createApiKey(@RequestBody CreateApiKeyRequest request) {
        log.info("Creating API key for user: {}", request.userId());
        
        ApiKey apiKey = apiKeyService.createApiKey(
                request.userId(),
                request.tier(),
                request.requestsPerMinute()
        );
        
        return Mono.just(ResponseEntity.ok(apiKey));
    }
    
    @DeleteMapping("/api-keys/{keyValue}")
    public Mono<ResponseEntity<Map<String, String>>> revokeApiKey(@PathVariable String keyValue) {
        log.info("Revoking API key: {}", keyValue);
        apiKeyService.revokeApiKey(keyValue);
        return Mono.just(ResponseEntity.ok(Map.of("message", "API key revoked successfully")));
    }
    
    @PostMapping("/rate-limit/reset/{keyValue}")
    public Mono<ResponseEntity<Map<String, String>>> resetRateLimit(@PathVariable String keyValue) {
        log.info("Resetting rate limit for API key: {}", keyValue);
        rateLimitService.resetLimit(keyValue);
        return Mono.just(ResponseEntity.ok(Map.of("message", "Rate limit reset successfully")));
    }
    
    @GetMapping("/rate-limit/algorithm")
    public Mono<ResponseEntity<Map<String, String>>> getRateLimitAlgorithm() {
        String algorithm = rateLimitService.getAlgorithmName();
        return Mono.just(ResponseEntity.ok(Map.of("algorithm", algorithm)));
    }
    
    public record CreateApiKeyRequest(
            String userId,
            String tier,
            Integer requestsPerMinute
    ) {}
}
