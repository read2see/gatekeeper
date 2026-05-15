package com.ga.gatekeeper.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class RateLimitCounterId implements Serializable {

    @Column(name = "api_key_id", nullable = false)
    private UUID apiKeyId;

    @Column(name = "window_start", nullable = false)
    private Instant windowStart;
}
