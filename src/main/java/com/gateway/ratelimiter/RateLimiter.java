package com.gateway.ratelimiter;

public interface RateLimiter {
    boolean allowRequest(String key);
    boolean allowRequest(String key, int requestsPerMinute);
    void resetLimit(String key);
    String getAlgorithmName();
}
