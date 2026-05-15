package com.ga.gatekeeper.model;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "rate_limit_counters")
public class RateLimitCounter {

    @EmbeddedId
    private RateLimitCounterId id;

    @Column(nullable = false)
    private int count;

    @Column
    private Instant expiresAt;
}
