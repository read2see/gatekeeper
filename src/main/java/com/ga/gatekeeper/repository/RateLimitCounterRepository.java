package com.ga.gatekeeper.repository;

import com.ga.gatekeeper.model.RateLimitCounter;
import com.ga.gatekeeper.model.RateLimitCounterId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.UUID;

public interface RateLimitCounterRepository extends JpaRepository<RateLimitCounter, RateLimitCounterId> {

    @Query(
            value = """
                    INSERT INTO rate_limit_counters (api_key_id, window_start, count)
                    VALUES (:apiKeyId, :windowStart, 1)
                    ON CONFLICT (api_key_id, window_start)
                    DO UPDATE SET count = rate_limit_counters.count + 1
                    RETURNING count
                    """,
            nativeQuery = true
    )
    Integer incrementAndGet(@Param("apiKeyId") UUID apiKeyId, @Param("windowStart") Instant windowStart);

    @Modifying
    @Query("""
            DELETE FROM RateLimitCounter counter
            WHERE counter.id.apiKeyId IN (
                SELECT apiKey.id FROM ApiKey apiKey
                WHERE apiKey.organization.id = :organizationId
            )
            """)
    void deleteByOrganizationId(@Param("organizationId") UUID organizationId);
}
