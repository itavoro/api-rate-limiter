package com.gateway.filter;

import com.gateway.service.ApiKeyService;
import com.gateway.service.RateLimitService;
import com.gateway.service.RequestLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

@Slf4j
@Component
@RequiredArgsConstructor
public class RateLimitFilter implements WebFilter {
    
    private final ApiKeyService apiKeyService;
    private final RateLimitService rateLimitService;
    private final RequestLogService requestLogService;
    
    private static final String API_KEY_HEADER = "X-API-Key";
    
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        long startTime = System.currentTimeMillis();
        String path = exchange.getRequest().getPath().value();
        
        if (path.startsWith("/actuator") || path.startsWith("/api/admin")) {
            return chain.filter(exchange);
        }
        
        String apiKeyValue = exchange.getRequest().getHeaders().getFirst(API_KEY_HEADER);
        
        if (apiKeyValue == null || apiKeyValue.isEmpty()) {
            log.warn("Missing API key in request to {}", path);
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().writeWith(
                    Mono.just(exchange.getResponse()
                            .bufferFactory()
                            .wrap("{\"error\": \"Missing API key\"}".getBytes()))
            );
        }
        
        return apiKeyService.validateApiKey(apiKeyValue)
                .flatMap(apiKey -> {
                    if (!rateLimitService.isAllowed(apiKey)) {
                        exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
                        
                        String method = exchange.getRequest().getMethod().name();
                        String ipAddress = exchange.getRequest().getRemoteAddress() != null 
                                ? exchange.getRequest().getRemoteAddress().getAddress().getHostAddress() 
                                : "unknown";
                        
                        requestLogService.logRequest(
                                apiKeyValue,
                                path,
                                method,
                                429,
                                System.currentTimeMillis() - startTime,
                                true,
                                ipAddress
                        ).subscribe();
                        
                        return exchange.getResponse().writeWith(
                                Mono.just(exchange.getResponse()
                                        .bufferFactory()
                                        .wrap("{\"error\": \"Rate limit exceeded\"}".getBytes()))
                        );
                    }
                    
                    exchange.getAttributes().put("apiKey", apiKey);
                    
                    return chain.filter(exchange)
                            .then(Mono.fromRunnable(() -> {
                                String method = exchange.getRequest().getMethod().name();
                                int statusCode = exchange.getResponse().getStatusCode() != null 
                                        ? exchange.getResponse().getStatusCode().value() 
                                        : 200;
                                String ipAddress = exchange.getRequest().getRemoteAddress() != null 
                                        ? exchange.getRequest().getRemoteAddress().getAddress().getHostAddress() 
                                        : "unknown";
                                
                                requestLogService.logRequest(
                                        apiKeyValue,
                                        path,
                                        method,
                                        statusCode,
                                        System.currentTimeMillis() - startTime,
                                        false,
                                        ipAddress
                                ).subscribe();
                            }));
                })
                .switchIfEmpty(Mono.defer(() -> {
                    exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
                    return exchange.getResponse().writeWith(
                            Mono.just(exchange.getResponse()
                                    .bufferFactory()
                                    .wrap("{\"error\": \"Invalid API key\"}".getBytes()))
                    );
                }));
    }
}
