package com.gateway.service;

import com.gateway.model.ApiKey;
import com.gateway.ratelimiter.RateLimiter;
import com.gateway.ratelimiter.TokenBucketRateLimiter;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class RateLimitService {
    
    private final RateLimiter rateLimiter;
    private final Counter rateLimitCounter;
    private final Counter allowedRequestCounter;
    
    public RateLimitService(
            TokenBucketRateLimiter tokenBucketRateLimiter,
            MeterRegistry meterRegistry) {
        this.rateLimiter = tokenBucketRateLimiter;
        
        this.rateLimitCounter = Counter.builder("rate_limit_exceeded")
                .description("Number of requests that exceeded rate limit")
                .register(meterRegistry);
        
        this.allowedRequestCounter = Counter.builder("requests_allowed")
                .description("Number of requests allowed")
                .register(meterRegistry);
    }
    
    public boolean isAllowed(ApiKey apiKey) {
        String key = apiKey.getKeyValue();
        
        int limit = apiKey.getRequestsPerMinute();
        boolean allowed = rateLimiter.allowRequest(key, limit);
        
        if (allowed) {
            allowedRequestCounter.increment();
            log.debug("Request allowed for API key: {}. Limit: {}/min", key, limit);
        } else {
            rateLimitCounter.increment();
            log.warn("Rate limit exceeded for API key: {}. Limit: {}/min", key, limit);
        }
        
        return allowed;
    }
    
    public void resetLimit(String apiKey) {
        rateLimiter.resetLimit(apiKey);
        log.info("Rate limit reset for API key: {}", apiKey);
    }
    
    public String getAlgorithmName() {
        return rateLimiter.getAlgorithmName();
    }
}
