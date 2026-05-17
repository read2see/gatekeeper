package com.ga.gatekeeper.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(
        name = "usage_logs",
        indexes = {
                @Index(name = "idx_usage_logs_org_created_at", columnList = "organization_id, created_at"),
                @Index(name = "idx_usage_logs_org_consumer_created_at", columnList = "organization_id, api_consumer_id, created_at"),
                @Index(name = "idx_usage_logs_service_created_at", columnList = "api_service_id, created_at"),
                @Index(name = "idx_usage_logs_api_key_created_at", columnList = "api_key_id, created_at")
        }
)
public class UsageLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "api_service_id", nullable = false)
    private ApiService apiService;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "api_consumer_id", nullable = false)
    private ApiConsumer apiConsumer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "api_key_id", nullable = false)
    private ApiKey apiKey;

    @Column(nullable = false)
    private String requestId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private HttpMethod method;

    @Column(nullable = false)
    private String path;

    @Column
    private String targetUrl;

    @Column(nullable = false)
    private int statusCode;

    @Column(nullable = false)
    private int responseTimeMs;

    @Column(nullable = false)
    private boolean rateLimited;

    @Column
    private String clientIp;

    @Column
    private String userAgent;

    @Column
    private String errorCode;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
