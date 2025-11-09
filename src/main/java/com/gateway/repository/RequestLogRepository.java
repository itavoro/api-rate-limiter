package com.gateway.repository;

import com.gateway.model.RequestLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface RequestLogRepository extends JpaRepository<RequestLog, Long> {
    
    List<RequestLog> findByApiKeyAndTimestampAfter(String apiKey, LocalDateTime after);
    
    @Query("SELECT COUNT(r) FROM RequestLog r WHERE r.apiKey = :apiKey AND r.timestamp > :after")
    Long countRequestsByApiKeySince(String apiKey, LocalDateTime after);
    
    @Query("SELECT COUNT(r) FROM RequestLog r WHERE r.rateLimited = true AND r.timestamp > :after")
    Long countRateLimitedRequestsSince(LocalDateTime after);
}
