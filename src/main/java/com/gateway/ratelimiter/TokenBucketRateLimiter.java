package com.gateway.ratelimiter;

import com.hazelcast.core.HazelcastInstance;
import com.hazelcast.map.IMap;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class TokenBucketRateLimiter implements RateLimiter {
    
    private final HazelcastInstance hazelcastInstance;
    private final int capacity;
    private final double refillRate;
    
    public TokenBucketRateLimiter(
            HazelcastInstance hazelcastInstance,
            @Value("${rate-limiter.algorithms.token-bucket.capacity:100}") int capacity,
            @Value("${rate-limiter.algorithms.token-bucket.refill-rate:10}") double refillRate) {
        this.hazelcastInstance = hazelcastInstance;
        this.capacity = capacity;
        this.refillRate = refillRate;
    }
    
    @Override
    public boolean allowRequest(String key) {
        IMap<String, TokenBucket> buckets = hazelcastInstance.getMap("token-buckets");
        
        TokenBucket bucket = buckets.get(key);
        if (bucket == null) {
            bucket = new TokenBucket(capacity, capacity, System.currentTimeMillis());
            buckets.put(key, bucket);
            return true;
        }
        
        long now = System.currentTimeMillis();
        long timePassed = now - bucket.lastRefillTime;
        double tokensToAdd = (timePassed / 1000.0) * refillRate;
        
        bucket.tokens = Math.min(capacity, bucket.tokens + tokensToAdd);
        bucket.lastRefillTime = now;
        
        if (bucket.tokens >= 1) {
            bucket.tokens -= 1;
            buckets.put(key, bucket);
            log.debug("Request allowed for key: {}. Tokens remaining: {}", key, bucket.tokens);
            return true;
        }
        
        log.warn("Request rate limited for key: {}. No tokens available", key);
        return false;
    }
    
    @Override
    public boolean allowRequest(String key, int requestsPerMinute) {
        IMap<String, RequestWindow> windows = hazelcastInstance.getMap("request-windows");
        
        long now = System.currentTimeMillis();
        long currentMinute = now / 60000;
        
        RequestWindow window = windows.get(key);
        if (window == null || window.minute != currentMinute) {
            window = new RequestWindow(currentMinute, 1);
            windows.put(key, window);
            log.debug("Request allowed for key: {}. Count: 1/{}", key, requestsPerMinute);
            return true;
        }
        
        if (window.count < requestsPerMinute) {
            window.count++;
            windows.put(key, window);
            log.debug("Request allowed for key: {}. Count: {}/{}", key, window.count, requestsPerMinute);
            return true;
        }
        
        log.warn("Request rate limited for key: {}. Limit: {}/min exceeded", key, requestsPerMinute);
        return false;
    }
    
    @Override
    public void resetLimit(String key) {
        IMap<String, TokenBucket> buckets = hazelcastInstance.getMap("token-buckets");
        buckets.remove(key);
    }
    
    @Override
    public String getAlgorithmName() {
        return "TOKEN_BUCKET";
    }
    
    public static class TokenBucket implements java.io.Serializable {
        private static final long serialVersionUID = 1L;
        
        public int capacity;
        public double tokens;
        public long lastRefillTime;
        
        public TokenBucket() {}
        
        public TokenBucket(int capacity, double tokens, long lastRefillTime) {
            this.capacity = capacity;
            this.tokens = tokens;
            this.lastRefillTime = lastRefillTime;
        }
    }
    
    public static class RequestWindow implements java.io.Serializable {
        private static final long serialVersionUID = 1L;
        
        public long minute;
        public int count;
        
        public RequestWindow() {}
        
        public RequestWindow(long minute, int count) {
            this.minute = minute;
            this.count = count;
        }
    }
}
