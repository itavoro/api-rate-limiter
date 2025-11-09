package com.gateway.service;

import com.gateway.model.ApiKey;
import com.gateway.repository.ApiKeyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ApiKeyService {
    
    private final ApiKeyRepository apiKeyRepository;
    
    public Mono<ApiKey> validateApiKey(String keyValue) {
        return Mono.fromCallable(() -> {
            Optional<ApiKey> apiKey = apiKeyRepository.findByKeyValueAndActiveTrue(keyValue);
            
            if (apiKey.isEmpty()) {
                log.warn("Invalid or inactive API key: {}", keyValue);
                throw new IllegalArgumentException("Invalid API key");
            }
            
            ApiKey key = apiKey.get();
            
            if (key.getExpiresAt() != null && key.getExpiresAt().isBefore(LocalDateTime.now())) {
                log.warn("Expired API key: {}", keyValue);
                throw new IllegalArgumentException("Expired API key");
            }
            
            return key;
        }).onErrorResume(e -> Mono.empty());
    }
    
    public ApiKey createApiKey(String userId, String tier, Integer requestsPerMinute) {
        ApiKey apiKey = ApiKey.builder()
                .keyValue(generateApiKey())
                .userId(userId)
                .tier(tier)
                .requestsPerMinute(requestsPerMinute)
                .active(true)
                .build();
        
        return apiKeyRepository.save(apiKey);
    }
    
    public void revokeApiKey(String keyValue) {
        apiKeyRepository.findByKeyValue(keyValue).ifPresent(key -> {
            key.setActive(false);
            apiKeyRepository.save(key);
            log.info("API key revoked: {}", keyValue);
        });
    }
    
    private String generateApiKey() {
        return "gw_" + UUID.randomUUID().toString().replace("-", "");
    }
}
