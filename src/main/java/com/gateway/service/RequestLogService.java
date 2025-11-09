package com.gateway.service;

import com.gateway.model.RequestLog;
import com.gateway.repository.RequestLogRepository;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class RequestLogService {
    
    private final RequestLogRepository requestLogRepository;
    private final MeterRegistry meterRegistry;
    
    public Mono<Void> logRequest(
            String apiKey,
            String endpoint,
            String method,
            int statusCode,
            long responseTimeMs,
            boolean rateLimited,
            String ipAddress) {
        
        return Mono.fromRunnable(() -> {
            RequestLog requestLog = RequestLog.builder()
                    .apiKey(apiKey)
                    .endpoint(endpoint)
                    .method(method)
                    .statusCode(statusCode)
                    .responseTimeMs(responseTimeMs)
                    .rateLimited(rateLimited)
                    .ipAddress(ipAddress)
                    .build();
            
            requestLogRepository.save(requestLog);
            
            Timer.builder("http_request_duration")
                    .tag("endpoint", endpoint)
                    .tag("method", method)
                    .tag("status", String.valueOf(statusCode))
                    .register(meterRegistry)
                    .record(responseTimeMs, java.util.concurrent.TimeUnit.MILLISECONDS);
            
            log.debug("Request logged: {} {} - {} ({}ms)", method, endpoint, statusCode, responseTimeMs);
        });
    }
    
    public Long getRequestCountSince(String apiKey, LocalDateTime since) {
        return requestLogRepository.countRequestsByApiKeySince(apiKey, since);
    }
    
    public Long getRateLimitedCountSince(LocalDateTime since) {
        return requestLogRepository.countRateLimitedRequestsSince(since);
    }
}
