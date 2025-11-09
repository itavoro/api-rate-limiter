package com.gateway.ratelimiter;

import com.hazelcast.core.HazelcastInstance;
import com.hazelcast.map.IMap;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.LinkedList;

@Slf4j
@Component
public class SlidingWindowRateLimiter implements RateLimiter {
    
    private final HazelcastInstance hazelcastInstance;
    private final int windowSize;
    private final int maxRequests;
    
    public SlidingWindowRateLimiter(
            HazelcastInstance hazelcastInstance,
            @Value("${rate-limiter.algorithms.sliding-window.window-size:60}") int windowSize,
            @Value("${rate-limiter.algorithms.sliding-window.max-requests:100}") int maxRequests) {
        this.hazelcastInstance = hazelcastInstance;
        this.windowSize = windowSize;
        this.maxRequests = maxRequests;
    }
    
    @Override
    public boolean allowRequest(String key) {
        IMap<String, RequestLog> logs = hazelcastInstance.getMap("sliding-window-logs");
        
        long now = System.currentTimeMillis();
        long windowStart = now - (windowSize * 1000L);
        
        RequestLog log = logs.get(key);
        if (log == null) {
            log = new RequestLog();
        }
        
        while (!log.timestamps.isEmpty() && log.timestamps.getFirst() < windowStart) {
            log.timestamps.removeFirst();
        }
        
        if (log.timestamps.size() >= maxRequests) {
            SlidingWindowRateLimiter.log.warn("Request rate limited for key: {}. {} requests in last {} seconds", 
                    key, log.timestamps.size(), windowSize);
            return false;
        }
        
        log.timestamps.add(now);
        logs.put(key, log);
        
        SlidingWindowRateLimiter.log.debug("Request allowed for key: {}. {} requests in window", 
                key, log.timestamps.size());
        return true;
    }
    
    @Override
    public boolean allowRequest(String key, int requestsPerMinute) {
        IMap<String, RequestLog> logs = hazelcastInstance.getMap("sliding-window-logs");
        
        long now = System.currentTimeMillis();
        long windowStart = now - 60000L;
        
        RequestLog log = logs.get(key);
        if (log == null) {
            log = new RequestLog();
        }
        
        while (!log.timestamps.isEmpty() && log.timestamps.getFirst() < windowStart) {
            log.timestamps.removeFirst();
        }
        
        if (log.timestamps.size() >= requestsPerMinute) {
            SlidingWindowRateLimiter.log.warn("Request rate limited for key: {}. {}/{} requests in last minute", 
                    key, log.timestamps.size(), requestsPerMinute);
            return false;
        }
        
        log.timestamps.add(now);
        logs.put(key, log);
        
        SlidingWindowRateLimiter.log.debug("Request allowed for key: {}. {}/{} requests in window", 
                key, log.timestamps.size(), requestsPerMinute);
        return true;
    }
    
    @Override
    public void resetLimit(String key) {
        IMap<String, RequestLog> logs = hazelcastInstance.getMap("sliding-window-logs");
        logs.remove(key);
    }
    
    @Override
    public String getAlgorithmName() {
        return "SLIDING_WINDOW";
    }
    
    public static class RequestLog implements java.io.Serializable {
        private static final long serialVersionUID = 1L;
        
        public LinkedList<Long> timestamps = new LinkedList<>();
        
        public RequestLog() {}
    }
}
