package com.gateway.service;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

@Slf4j
@Service
public class ProxyService {
    
    private final WebClient webClient;
    
    public ProxyService(WebClient.Builder webClientBuilder) {
        this.webClient = webClientBuilder.build();
    }
    
    @CircuitBreaker(name = "backendService", fallbackMethod = "fallback")
    public Mono<String> forwardRequest(
            String targetUrl,
            String method,
            String body) {
        
        log.debug("Forwarding {} request to {}", method, targetUrl);
        
        WebClient.RequestHeadersSpec<?> request = webClient
                .method(org.springframework.http.HttpMethod.valueOf(method))
                .uri(targetUrl);
        
        if (body != null && !body.isEmpty()) {
            request = ((WebClient.RequestBodySpec) request).bodyValue(body);
        }
        
        return request
                .retrieve()
                .bodyToMono(String.class)
                .doOnSuccess(response -> log.debug("Successfully proxied request to {}", targetUrl))
                .doOnError(error -> log.error("Error proxying request to {}: {}", targetUrl, error.getMessage()));
    }
    
    public Mono<String> fallback(String targetUrl, String method, String body, Exception ex) {
        log.error("Circuit breaker activated for {}. Error: {}", targetUrl, ex.getMessage());
        return Mono.just("{\"error\": \"Service temporarily unavailable\", \"message\": \"" + 
                ex.getMessage() + "\"}");
    }
}
