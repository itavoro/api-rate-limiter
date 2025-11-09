package com.gateway.ratelimiter;

import com.hazelcast.core.HazelcastInstance;
import com.hazelcast.map.IMap;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class FixedWindowRateLimiter implements RateLimiter {
    
    private final HazelcastInstance hazelcastInstance;
    private final int windowSize;
    private final int maxRequests;
    
    public FixedWindowRateLimiter(
            HazelcastInstance hazelcastInstance,
            @Value("${rate-limiter.algorithms.fixed-window.window-size:60}") int windowSize,
            @Value("${rate-limiter.algorithms.fixed-window.max-requests:100}") int maxRequests) {
        this.hazelcastInstance = hazelcastInstance;
        this.windowSize = windowSize;
        this.maxRequests = maxRequests;
    }
    
    @Override
    public boolean allowRequest(String key) {
        IMap<String, WindowCounter> counters = hazelcastInstance.getMap("fixed-window-counters");
        
        long now = System.currentTimeMillis();
        long currentWindow = now / (windowSize * 1000L);
        
        WindowCounter counter = counters.get(key);
        
        if (counter == null || counter.windowId != currentWindow) {
            counter = new WindowCounter(currentWindow, 1);
            counters.put(key, counter);
            log.debug("Request allowed for key: {}. New window started", key);
            return true;
        }
        
        if (counter.count >= maxRequests) {
            log.warn("Request rate limited for key: {}. {} requests in current window", 
                    key, counter.count);
            return false;
        }
        
        counter.count++;
        counters.put(key, counter);
        
        log.debug("Request allowed for key: {}. {} requests in current window", 
                key, counter.count);
        return true;
    }
    
    @Override
    public boolean allowRequest(String key, int requestsPerMinute) {
        IMap<String, WindowCounter> counters = hazelcastInstance.getMap("fixed-window-counters");
        
        long now = System.currentTimeMillis();
        long currentWindow = now / 60000L;
        
        WindowCounter counter = counters.get(key);
        
        if (counter == null || counter.windowId != currentWindow) {
            counter = new WindowCounter(currentWindow, 1);
            counters.put(key, counter);
            log.debug("Request allowed for key: {}. New window started. 1/{}", key, requestsPerMinute);
            return true;
        }
        
        if (counter.count >= requestsPerMinute) {
            log.warn("Request rate limited for key: {}. {}/{} requests in current window", 
                    key, counter.count, requestsPerMinute);
            return false;
        }
        
        counter.count++;
        counters.put(key, counter);
        
        log.debug("Request allowed for key: {}. {}/{} requests in current window", 
                key, counter.count, requestsPerMinute);
        return true;
    }
    
    @Override
    public void resetLimit(String key) {
        IMap<String, WindowCounter> counters = hazelcastInstance.getMap("fixed-window-counters");
        counters.remove(key);
    }
    
    @Override
    public String getAlgorithmName() {
        return "FIXED_WINDOW";
    }
    
    public static class WindowCounter implements java.io.Serializable {
        private static final long serialVersionUID = 1L;
        
        public long windowId;
        public int count;
        
        public WindowCounter() {}
        
        public WindowCounter(long windowId, int count) {
            this.windowId = windowId;
            this.count = count;
        }
    }
}
