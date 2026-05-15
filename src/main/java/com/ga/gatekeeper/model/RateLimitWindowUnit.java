package com.ga.gatekeeper.model;

import java.time.Duration;

public enum RateLimitWindowUnit {
    SECONDS,
    MINUTES,
    HOURS,
    DAYS;

    public Duration toDuration() {
        return switch (this) {
            case SECONDS -> Duration.ofSeconds(1);
            case MINUTES -> Duration.ofMinutes(1);
            case HOURS -> Duration.ofHours(1);
            case DAYS -> Duration.ofDays(1);
        };
    }
}
