package com.ga.gatekeeper.model;

public enum AnalyticsTimeBucket {
    HOUR,
    DAY,
    MONTH;

    public String toPostgresDateTruncUnit() {
        return name().toLowerCase();
    }
}
