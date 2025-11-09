package com.gateway.controller;

import com.gateway.service.ProxyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Slf4j
@RestController
@RequestMapping("/proxy")
@RequiredArgsConstructor
public class GatewayController {
    
    private final ProxyService proxyService;
    
    @Value("${backend.service-a-url}")
    private String serviceAUrl;
    
    @Value("${backend.service-b-url}")
    private String serviceBUrl;
    
    @RequestMapping(value = "/{serviceName}/**", method = {RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT, RequestMethod.DELETE})
    public Mono<String> proxyRequest(
            @PathVariable String serviceName,
            @RequestBody(required = false) String body,
            ServerWebExchange exchange) {
        
        HttpMethod method = exchange.getRequest().getMethod();
        
        String targetUrl;
        switch (serviceName) {
            case "service-a":
                targetUrl = serviceAUrl;
                break;
            case "service-b":
                targetUrl = serviceBUrl;
                break;
            default:
                log.error("Backend service not found: {}", serviceName);
                return Mono.just("{\"error\": \"Backend service not found: " + serviceName + "\"}");
        }
        
        String fullPath = exchange.getRequest().getPath().value();
        String pathAfterService = fullPath.substring(fullPath.indexOf(serviceName) + serviceName.length());
        
        String fullUrl = targetUrl + pathAfterService;
        
        return proxyService.forwardRequest(fullUrl, method.name(), body);
    }
}
